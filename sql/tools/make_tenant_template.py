"""
Turns an SSMS "Generate Scripts" export into the tenant template that
TenantService runs for every new tenant (company).

Usage (from the project root):
    py sql/tools/make_tenant_template.py sql/export/DBTemplate.sql

    --schema   schema the export was taken from (default: dbo)
    --out      default: src/main/resources/db/TenantTemplate.sql

What it does with each GO-separated batch of the export:
  * objects of --schema        -> template, schema replaced by {{SCHEMA}}
  * central tables (tenants, companyauth, companyauth_codes, tatimet)
                               -> left out: they exist only in dbo
  * objects of other schemas   -> left out (e.g. other tenants)
  * USE, ALTER DATABASE, CREATE SCHEMA, users, logins, roles,
    GRANT/DENY/REVOKE          -> left out (TenantProvision.sql does those)
  * table names that triggers, procedures, views and functions use without
    a schema get [{{SCHEMA}}]. in front, so they can never hit dbo tables.
Exit code 1 when there are warnings: read them before committing.

Only the Python standard library is used.
"""

import argparse
import re
import sys
from collections import Counter
from datetime import date
from pathlib import Path

CENTRAL_TABLES = {"tenants", "companyauth", "companyauth_codes", "tatimet"}

GO_LINE = re.compile(r"(?im)^[ \t]*GO[ \t]*\r?$")

# Leading comments / session options that do not tell what a batch targets
LEADING_NOISE = re.compile(
    r"\A(?:\s+|--[^\n]*(?:\n|\Z)|/\*.*?\*/|"
    r"SET\s+(?:ANSI_NULLS|QUOTED_IDENTIFIER|ANSI_PADDING|ANSI_WARNINGS|"
    r"ARITHABORT|CONCAT_NULL_YIELDS_NULL|NUMERIC_ROUNDABORT|NOCOUNT)\s+(?:ON|OFF)\s*;?)*",
    re.IGNORECASE | re.DOTALL,
)

DROPPED_STATEMENTS = re.compile(
    r"\A(?:USE\b|ALTER\s+DATABASE\b|CREATE\s+SCHEMA\b|ALTER\s+SCHEMA\b|"
    r"CREATE\s+(?:USER|LOGIN|ROLE)\b|ALTER\s+(?:USER|LOGIN|ROLE)\b|"
    r"GRANT\b|DENY\b|REVOKE\b|ALTER\s+AUTHORIZATION\b|"
    r"EXEC(?:UTE)?\s+(?:sys\.|dbo\.)?sp_addrolemember\b)",
    re.IGNORECASE,
)

MODULE = re.compile(
    r"\A(?:CREATE|ALTER)\s+(?:OR\s+ALTER\s+)?(?:TRIGGER|PROC|PROCEDURE|FUNCTION|VIEW)\b",
    re.IGNORECASE,
)

IDENT = r"(?:\[(?:[^\]]|\]\])+\]|[A-Za-z_][A-Za-z0-9_@#$]*)"
QUALIFIED = re.compile(rf"({IDENT})\s*\.\s*({IDENT})")
CREATE_TABLE = re.compile(rf"CREATE\s+TABLE\s+{IDENT}\s*\.\s*({IDENT})", re.IGNORECASE)
EXT_PROP_SCHEMA = re.compile(r"(@level0name\s*=\s*N?')([^']*)(')", re.IGNORECASE)


def unquote(identifier):
    if identifier.startswith("["):
        return identifier[1:-1].replace("]]", "]")
    return identifier


def read_export(path):
    raw = path.read_bytes()
    if raw.startswith(b"\xff\xfe"):
        return raw[2:].decode("utf-16-le")  # SSMS default "Unicode" encoding
    if raw.startswith(b"\xfe\xff"):
        return raw[2:].decode("utf-16-be")
    if raw.startswith(b"\xef\xbb\xbf"):
        return raw[3:].decode("utf-8")
    try:
        return raw.decode("utf-8")
    except UnicodeDecodeError:
        return raw.decode("cp1252")


def target(body):
    """(schema, object) a batch creates/alters/fills, or (None, None)."""
    if re.match(r"EXEC", body, re.IGNORECASE) and "sp_addextendedproperty" in body.lower():
        ext = EXT_PROP_SCHEMA.search(body)
        lvl1 = re.search(r"@level1name\s*=\s*N?'([^']*)'", body, re.IGNORECASE)
        return (ext.group(2) if ext else None), (lvl1.group(1) if lvl1 else None)
    # ALTER TABLE x ... / CREATE INDEX i ON x / CREATE TRIGGER t ON x: the table decides
    on_table = re.search(rf"\bON\s+({IDENT})\s*\.\s*({IDENT})", body, re.IGNORECASE)
    if re.match(r"CREATE\s+(?:UNIQUE\s+)?(?:(?:NON)?CLUSTERED\s+)?(?:COLUMNSTORE\s+)?INDEX\b",
                body, re.IGNORECASE) and on_table:
        return unquote(on_table.group(1)), unquote(on_table.group(2))
    for match in QUALIFIED.finditer(body):
        schema = unquote(match.group(1))
        if schema.lower() == "sys":  # sys.sp_xxx, sys.objects, ...
            continue
        return schema, unquote(match.group(2))
    return None, None


def first_line(body):
    return body.strip().splitlines()[0][:100]


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[1])
    parser.add_argument("export", type=Path)
    parser.add_argument("--schema", default="dbo", help="schema the export came from")
    parser.add_argument("--out", type=Path, default=Path("src/main/resources/db/TenantTemplate.sql"))
    args = parser.parse_args()

    source = args.schema.lower()
    text = read_export(args.export).replace("\r\n", "\n")
    batches = [b.strip() for b in GO_LINE.split(text) if b.strip()]

    tables = {unquote(m.group(1)).lower() for m in CREATE_TABLE.finditer(text)} - CENTRAL_TABLES

    tenant = []
    pending_options = []  # SET-only batches, attached to the next kept batch
    skipped = Counter()
    warnings = []

    for batch in batches:
        body = batch[LEADING_NOISE.match(batch).end():].strip()

        if not body:
            pending_options.append(batch)
            continue

        schema, obj = target(body)
        reason = None
        if DROPPED_STATEMENTS.match(body):
            reason = " ".join(body.split()[:2]).upper()
        elif schema is not None and schema.lower() != source:
            reason = f"schema {schema}"
        elif obj is not None and obj.lower() in CENTRAL_TABLES:
            reason = f"central dbo.{obj}"

        if reason:
            skipped[reason] += 1
            pending_options.clear()
            continue

        tenant.extend(pending_options)
        pending_options.clear()
        tenant.append(batch)

    if not tenant:
        sys.exit(f"No objects of schema '{args.schema}' found in {args.export}. Wrong --schema?")

    def to_placeholder(batch):
        # source.object -> [{{SCHEMA}}].object (central tables keep dbo)
        def qualified(m):
            if unquote(m.group(1)).lower() != source:
                return m.group(0)
            if unquote(m.group(2)).lower() in CENTRAL_TABLES:
                return "[dbo]." + m.group(2)
            return "[{{SCHEMA}}]." + m.group(2)

        batch = QUALIFIED.sub(qualified, batch)
        batch = EXT_PROP_SCHEMA.sub(
            lambda m: m.group(1) + ("{{SCHEMA}}" if m.group(2).lower() == source else m.group(2)) + m.group(3),
            batch)

        # unqualified table names inside module bodies
        body = batch[LEADING_NOISE.match(batch).end():]
        if MODULE.match(body.strip()) and tables:
            names = "|".join(sorted((re.escape(t) for t in tables), key=len, reverse=True))
            batch = re.sub(
                rf"(?i)(\b(?:FROM|JOIN|INTO|UPDATE|MERGE)\s+)(?<![.\]])(\[?)({names})(\]?)(?![\w.\]])",
                lambda m: m.group(1) + "[{{SCHEMA}}].[" + m.group(3) + "]",
                batch)
        return batch

    tenant = [to_placeholder(b) for b in tenant]

    for b in tenant:
        for m in re.finditer(rf"\[dbo\]\s*\.\s*({IDENT})", b, re.IGNORECASE):
            if unquote(m.group(1)).lower() not in {"tatimet"}:
                warnings.append(f"references dbo.{unquote(m.group(1))}: '{first_line(b)}'")
        if re.search(r"\bFULLTEXT\b", b, re.IGNORECASE):
            warnings.append(f"FULLTEXT cannot run inside a transaction: '{first_line(b)}'")
        if re.search(r"\bINSERT\b", b, re.IGNORECASE) and not MODULE.match(
                b[LEADING_NOISE.match(b).end():].strip()):
            warnings.append(f"data INSERT will be copied into every new tenant: '{first_line(b)}'")
        if re.search(r"\{\{PASSWORD\}\}", b):
            warnings.append(f"template must not contain {{{{PASSWORD}}}}: '{first_line(b)}'")

    header = (
        f"-- Generated by sql/tools/make_tenant_template.py on {date.today()}\n"
        f"-- from {args.export.as_posix()} (schema '{args.schema}'). Do not edit by hand:\n"
        f"-- change the database, export again and re-run the tool.\n"
        f"-- {{{{SCHEMA}}}} is replaced by TenantService with the new tenant's schema.\n\n"
    )
    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_text(header + "".join(b + "\nGO\n\n" for b in tenant),
                        encoding="utf-8", newline="\n")

    print(f"Wrote {args.out} ({len(tenant)} batches, {len(tables)} tables)")
    if skipped:
        print("Left out: " + ", ".join(f"{k} x{v}" for k, v in sorted(skipped.items())))
    for w in warnings:
        print("WARNING:", w)
    return 1 if warnings else 0


if __name__ == "__main__":
    sys.exit(main())
