# Moler REST API — project guide

Read this file first. It describes the whole project so you don't have to scan every source file.
Open a specific file only when you need its exact code.

---

## ⚠️ STANDING INSTRUCTION FOR CLAUDE — keep this file up to date

**Every time the user asks you to push to GitHub (or to commit for a push), first update this file.**

1. Look at what changed since the last push: `git diff origin/main` (plus the uncommitted working tree) and `git log origin/main..HEAD`.
2. Update every section below that the changes affect: endpoints, security rules, entities/tables, status codes, business rules, config/env vars, known issues.
3. Add an entry at the top of the **Changelog** at the bottom (version, date, short bullets).
4. Commit the `CLAUDE.md` changes **in the same commit / push** as the code changes, not in a separate one afterwards.
5. If nothing in the docs needs to change, still add the Changelog line.

Keep this file accurate and short: describe behavior and rules, not line-by-line code.

---

## 1. What it is

Backend for **Moler**, a multi-tenant app for painting / renovation companies (Albanian: *moler* = painter).
Managers (**menaxheri**) run projects (**projekti**) for clients (**klienti**); workers (**puntori**) log daily
attendance (**prezenca**) on projects, send requests (**kerkesat**) to managers, and receive notifications
(**njoftimet**) and Expo push notifications. The client app is a mobile app (Expo / React Native).

Code, DB columns and API fields are in **Albanian**. Glossary:

| Albanian | English | Albanian | English |
|---|---|---|---|
| menaxheri / menaxher | manager | puntori / puntor | worker |
| projekti / projektet | project(s) | klienti | client |
| prezenca | attendance | kerkesa / kerkesat | request(s) |
| njoftim / njoftimet | notification(s) | materiali | material |
| emri / mbiemri | first / last name | numri_telefonit | phone number |
| statusi | status | pozita | position |
| rroga_ditore | daily wage | pagesa | payment |
| dita | day | lloji_orarit | shift type |
| aprovo / refuzo | approve / decline | anulo / fshi | cancel / delete |
| perditeso | update | krijo / apliko | create / apply |
| data_krijimit | created at | pershkrimi | description |
| marresi / marresit | recipient(s) | titulli / mesazhi | title / message |

## 2. Stack, build, deploy

- **Java 25**, **Spring Boot 4.2.0** (webmvc, data-jpa, security, validation, actuator), Lombok, **JJWT 0.11.5**, **OpenHTMLtoPDF 1.2.4** (`io.github.openhtmltopdf:openhtmltopdf-pdfbox`, PDFBox 3) for the offer PDF; font DejaVu Sans in `src/main/resources/fonts/` (license `DejaVu-LICENSE.txt`).
- **SQL Server** (`mssql-jdbc`). `spring.jpa.hibernate.ddl-auto=none`: the schema is managed by hand in the DB, **not** by Hibernate. Triggers and defaults in the DB set several columns (see §6).
- Build: `./mvnw clean package` (Windows: `mvnw.cmd`). Run: `./mvnw spring-boot:run` (port 8080).
- Tests: `./mvnw test` runs without a DB (unit tests + `MolerApplicationTests`, which starts the whole Spring context with a fake datasource and test `SECRET_KEY`, so wiring errors show up locally). **Run it before pushing**: CI builds with `-DskipTests`.
- **CI/CD**: `.github/workflows/main_moleri.yml` — every push to `main` builds the JAR and **deploys to Azure Web App `moleri` (Production)**. Pushing to main = deploying to production.
- `.github/workflows/tests.yml` runs `./mvnw test` (ubuntu, JDK 25) on every PR to `main`. `.github/workflows/claude.yml` = Claude Code GitHub agent: triggered by `@claude` in issues / PR comments / reviews (OWNER/MEMBER/COLLABORATOR only), works on a branch and opens a PR, never pushes to `main`. Needs the Claude GitHub App and secret `ANTHROPIC_API_KEY` or `CLAUDE_CODE_OAUTH_TOKEN`. **When running as that agent: do not push to `main` or merge; run `./mvnw test`; never touch a real DB.**
- Commit / version convention: commit messages are just the version, e.g. `v0.1.28` (increment the last number).

### Config / environment variables (`src/main/resources/application.properties`)

| Variable | Purpose |
|---|---|
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | SQL Server connection |
| `SECRET_KEY` | HMAC key for JWT signing (HS256) — set in application.properties; don't print or commit new secrets |
| `EXPO_ACCESS_TOKEN` (optional) | Only needed if Expo "Enhanced push security" is on |
| `PUBLIC_BASE_URL` (optional) → `app.public-base-url` | Base of public offer links (`<base>/oferta/<token>`). Empty = host of the current request |
| `KUJTESA_PREZENCAVE_CRON` (optional) → `app.kujtesa-prezencave.cron` | Time of the manager attendance reminder, Spring cron in Europe/Skopje time. Default `0 0 20 * * *` (20:00 every day); `-` turns it off |
| `WHATSAPP_VERIFY_TOKEN` → `app.whatsapp.verify-token` | Verify token for the Meta WhatsApp webhook (same string as in Meta's "Verify token" field). Empty = verification always fails |
| `SENT_DM_API_KEY` → `app.sent.api-key` | Sent.dm API key for OTP codes. Empty = the app starts, but every code request → 503 |
| `OTP_TEMPLATE_SLUG` (optional) → `app.otp.template-slug` | Sent.dm template with an `otp` parameter. Default `kodi_i_verifikimit_whatsapp` |
| `OTP_KANALI` (optional) → `app.otp.kanali` | Sent.dm channel. Default `sent`; empty = not sent in the request |
| `OTP_PREFIKSI_SHTETIT` (optional) → `app.otp.prefiksi-i-shtetit` | Country code added to local numbers (`045…` → `+38345…`). Default `383` |

## 3. Package layout (`src/main/java/com/example/moler/`)

| Package | Contents |
|---|---|
| `authentication/` | `TenantFilter` (resolves tenant), `JwtAuthFilter` (validates JWT, sets Spring Security auth), `JwtUtil` (create/parse tokens) |
| `configuration/` | `SecurityConfig` (URL rules, auth managers, BCrypt), multi-tenancy (`TenantContext`, `TenantIdentifierResolver`, `SchemaMultiTenantConnectionProvider`, `HibernateTenantConfig`), `AsyncConfig` (@EnableAsync), `SchedulingConfig` (@EnableScheduling) |
| `controller/` | REST controllers (see §5) |
| `service/` | Business logic. Big ones: `ProjektiService`, `PrezencaService`, `KerkesaService`, `NotificationService`, `TenantService`; `CompanyService` (company account, JDBC on `dbo.companyauth`) |
| `repository/` | Spring Data JPA repositories (derived queries + some `@Query`/`@EntityGraph`) |
| `model/` | JPA entities (several class names are lowercase, e.g. `puntori`, `menaxheri`, `projekti`) |
| `dto/` | Java `record` request/response types, grouped by feature folder |
| `exception/` | `GlobalExceptionHandler`, `ResourceNotFoundException`, `KonfliktException` (→409) |
| `otp/` | `OtpDerguesi` (sends a code) + `SentDmOtpDerguesi` (Sent.dm SDK `dm.sent:sent-java` 0.53.0, client created on first use), `TelefoniFormat` (phone → E.164) |
| `publik/` | public offer link: `PublicOfertaPaths` (path/token matching), `PublicOfertaPages` (HTML pages + headers), `PublicRateLimitFilter`, `OfertaLinkuRegjistri` (`dbo.oferta_linket`, token generation), `OfertaFormat` (Albanian money/date/m² formats, filename slug, XHTML escaping), `PdfLogger` (OpenHTMLtoPDF logging → SLF4J) |

Style used across the code: controllers often read the user id/role directly from the `Authorization` header via `JwtUtil` (not from `SecurityContext`); services throw `IllegalArgumentException` (→400), `ResourceNotFoundException` (→404), `AccessDeniedException` (→403). Error messages to users are in Albanian. Responses for errors look like `{"status": 400, "message": "..."}` or `{"message": "..."}`.

## 4. Multi-tenancy and authentication (most important part)

### Tenant resolution — every request
- Each company (tenant) has its **own SQL Server schema**. Central table: `dbo.tenants` (`id, tenant_key, schema_name, name, is_active, domain, created_at`).
- `TenantFilter` reads header **`X-Tenant-ID`** (= `tenant_key`); if absent, uses the host of the `Origin` header and looks up `tenants.domain`. Missing/unknown → 400, inactive → 403.
  Skipped for `/actuator/**`, `/auth/company/register`, `/auth/company/login`, `/auth/company/enrollment/verify`, `/webhooks/whatsapp`, and `OPTIONS`.
  **Public offer link** (`/oferta/{token}`, `/public/oferta/{token}/**`): the tenant comes from the token via `dbo.oferta_linket` (`TenantService.findByOfertaLinkToken`), `X-Tenant-ID` is ignored; unknown token / inactive tenant → 404 written by the filter (HTML page or JSON).
- The lookup (`TenantService.findByKey` / `findByDomain`) is `dbo.tenants LEFT JOIN dbo.companyauth ON TenantId` and also reads the company tax flags `tvsh_enabled` and `payroll_enabled` (missing company row = both false). **This query runs on every request: a wrong column name here breaks the whole API.**
- It stores schema name, tenant id, key, name (`getTenantName`) and the two tax flags in `TenantContext` (ThreadLocal; `TenantContext.isTvshEnabled()` / `isPayrollEnabled()`), cleared after the request.
- Hibernate is schema-multi-tenant: `TenantIdentifierResolver` returns the schema (default `dbo`), and `SchemaMultiTenantConnectionProvider` runs `EXECUTE AS USER = '<schema>_user'` on each connection (and `REVERT` on release). Schema names must match `^[a-z][a-z0-9_]{0,127}$`. So unqualified table names resolve to the tenant's schema.
- Async/background work (Expo push) must restore the tenant manually (`ExpoPushSender.Tenant.aktual()`).

### Filter order
`PublicRateLimitFilter` (public offer paths only) → `TenantFilter` → `JwtAuthFilter` → Spring Security. All three are registered **only** in the security chain (their servlet `FilterRegistrationBean`s are disabled).

### JWT (`JwtUtil`, HS256, `SECRET_KEY`)
| Token | Claims | Lifetime | Used for |
|---|---|---|---|
| Access | `sub`=username, `id`, `role` (`ROLE_MENAXHER`/`ROLE_PUNTOR`), `tenantId`, no `type` | 24 h | `Authorization: Bearer` on API calls |
| Refresh | same + `type=REFRESH` | 30 days | `POST /auth/refresh` |
| Company | `sub`=username, `id` (companyauth.Id), `role=ROLE_COMPANY`, `tenantId`, `type=COMPANY_ACCESS` | 24 h | `/auth/company/enrollment/code`, `/menaxheri/register` |
| Company refresh | same + `type=COMPANY_REFRESH` | 30 days | `POST /auth/company/refresh` only |

`JwtAuthFilter`: skips `/auth/company/**` (AuthController checks company tokens there itself), `/webhooks/whatsapp` and the public offer paths. A **company token** (`validateCompanyToken`: type `COMPANY_ACCESS` + role `ROLE_COMPANY`) is authenticated as `ROLE_COMPANY` (principal = username, details = company id) only if its `tenantId` equals the current tenant **and** `TenantService.companyOwnsTenant` confirms it in `dbo.companyauth` (one DB query per request), else 403. For user tokens `validateToken` accepts only tokens **without** `type`; token `tenantId` must equal the current tenant (else 403 "Tenant mismatch"); loads the user with `MenaxheriDetailsService` or `PuntoriDetailsService` depending on role.

### Company onboarding flow (tables in `dbo`: `companyauth`, `companyauth_codes`)
1. `POST /auth/company/register` `{company_name, username, password}`, **no tenant header** → `{tenantKey, companyName, username}` (201). This **creates a whole new tenant** via `TenantService.registerCompany` (see "Tenant provisioning" below); one company account per tenant.
2. `POST /auth/company/login` (no tenant header needed; the account is found by username across all tenants) → `{companyToken, companyRefreshToken, tenantKey, companyName}`. **The client must store `tenantKey` and send it as `X-Tenant-ID`** on every company-token request, or `JwtAuthFilter` returns 403 "Tenant mismatch". Renew with `POST /auth/company/refresh` `{companyRefreshToken}` (+ `X-Tenant-ID`; token tenant must match, company account must still exist with the same username) → same shape.
3. `POST /auth/company/enrollment/code` (Bearer companyToken) → 6-digit code, BCrypt-hashed in DB, valid 5 min. **Dev behavior: the code is returned in the response.**
4. `POST /auth/company/enrollment/verify` `{username, code}` (no tenant header needed) → `{tenantKey, companyName}`. The app then sends `X-Tenant-ID: tenantKey` on all requests.
5. `POST /menaxheri/register` with the companyToken + `X-Tenant-ID` → creates managers (a new tenant has none). Managers then create workers.

### Tenant provisioning (`TenantService.registerCompany`)
- Generates `tenant_key` (`"t"` + 15 random `[a-z0-9]`) and schema name (slug of the company name, max 30 chars, + `_` + 4 random chars, e.g. `moleri_endrit_x7q2`).
- Step 1: `CREATE LOGIN [<schema>_user]` with a random password, on a **separate connection to `master`** (Azure SQL only allows it there, outside a transaction). URL = `spring.datasource.url` with `database=master`, same credentials, so the app's DB login must be the **server admin or in the `loginmanager` role in master**. The password is not stored or returned (the app only uses `EXECUTE AS USER`).
- Step 2, one transaction on the app DB: `db/TenantProvision.sql` (schema, `CREATE USER ... FOR LOGIN`, `GRANT SELECT/INSERT/UPDATE/DELETE/EXECUTE ON SCHEMA`, `GRANT SELECT ON dbo.tatimet`) → `db/TenantTemplate.sql` (all tables, constraints, indexes, triggers) → `db/TenantPatches.sql` (hand-written, idempotent: schema changes newer than the last template export) → `dbo.tenants` row → `dbo.companyauth` row. On failure: rollback + `DROP LOGIN`.
- Scripts are in `src/main/resources/db/`, batches split on `GO` lines, placeholder `{{SCHEMA}}`.
- **`TenantTemplate.sql` is generated, do not edit it.** To change the tenant schema: change the DB, in SSMS *Generate Scripts* for the tenant tables (any schema, default `dbo`), save as `sql/export/DBTemplate.sql`, run `py sql/tools/make_tenant_template.py sql/export/DBTemplate.sql` (`--schema x` if exported from another schema). The tool moves objects to `{{SCHEMA}}`, leaves out `tenants`/`companyauth`/`companyauth_codes`/`tatimet`, other schemas, `USE`/users/logins/grants, and qualifies table names used inside triggers; exit code 1 = warnings to read. Existing tenants still need hand-written migrations in `sql/migrations/`. **Every tenant-schema migration must also be added to `db/TenantPatches.sql`** (with `{{SCHEMA}}` and existence checks) until the template is re-exported, or new companies get the old schema (v0.2.35: new tenants failed with `Invalid column name 'id_projektit'`).

### User login
- Manager: `POST /auth/menaxheri/login` `{username, password}` → `{accessToken, refreshToken}`.
- Worker: `POST /puntori/login` → `{accessToken, refreshToken}` + `PuntoriRefreshToken` cookie. Worker must have `statusi = "a"`.
- Refresh: `POST /auth/refresh` `{refreshToken}` → new pair (checks user exists, worker active, tenant matches).
- Passwords: BCrypt. Min length 8 (where checked).

## 5. API endpoints

Access rules come from `SecurityConfig` **plus** extra role checks inside controllers. M = manager, P = worker, C = company account (`ROLE_COMPANY`).

### Auth — `AuthController` `/auth/**` (public)
| Method | Path | Notes |
|---|---|---|
| POST | `/auth/refresh` | see §4 |
| POST | `/auth/menaxheri/login` | |
| POST | `/auth/menaxheri/logout` | only clears a `refreshToken` cookie (204) |
| POST | `/auth/company/register` | **creates a new tenant** (schema + SQL login + tables); no `X-Tenant-ID` |
| POST | `/auth/company/login`, `/refresh`, `/enrollment/code`, `/enrollment/verify` | see §4 |

### OTP codes — `OtpController` (`OtpService`, table `verifikimi_otp`)
Codes: 6 digits, BCrypt hash, valid 5 min, 5 attempts (counted atomically; a correct try counts too), a new code replaces the user's older open one. Sending: max 1 per minute and 5 per hour per number (+ 5 per hour per user for a phone change). Numbers are normalized to E.164 (`TelefoniFormat`) for sending and comparing, because saved numbers come in any form. Sent.dm failure / no key → 503, too many → 429 (`DergimiDeshtoiException`, `TeShumeKerkesaException`).
| Method | Path | Access | Notes |
|---|---|---|---|
| POST | `/auth/fjalekalimi/kodi` | public (+ `X-Tenant-ID`) | `{lloji: "menaxher"/"puntor", username}` (lloji = the app's login button) → the code goes to the phone **saved on that account** (normalized to E.164). Always 200 `{message, skadonPasMinutave}`: unknown username, a username of the other type, inactive worker, no valid phone saved or too many codes send nothing (usernames can't be probed) |
| POST | `/auth/fjalekalimi/verifiko` | public | `{lloji, username, kodi}` → `{resetToken, skadonPasMinutave: 10}`; wrong / expired / no attempts left → 400. The code stays open until the password is changed |
| POST | `/auth/fjalekalimi/ndrysho` | public | `{resetToken, fjalekalimiRi}` (min 8) → 204. Marks the code used (token works once); token tenant must match. Existing JWTs stay valid |
| POST | `/llogaria/telefoni/kodi` | P/M | `{numriTelefonit}` = the **new** number, the code goes there. Current number or used by another user of the same type → 400 |
| PUT | `/llogaria/telefoni` | P/M | `{numriTelefonit, kodi}` → `{numriTelefonit}`, saved like the other numbers: `0XXXXXXXX` for +383 (`app.otp.prefiksi-i-shtetit`), a foreign number in E.164 form. The number is checked before the code, so a taken number doesn't use the code up |

Reset token (`JwtUtil.generatePasswordResetToken`): `type=PASSWORD_RESET`, `id`, `role`, `tenantId`, `otpId`, 10 min; no other validator accepts it. The old direct phone changes (`PUT /puntori/data`, `PUT /menaxheri/update`) still work without a code until the app uses the new flow.

### Company account — `CompanyController` `/company` (C only: company token + `X-Tenant-ID`)
| Method | Path | Notes |
|---|---|---|
| GET | `/company/me` | `{id, companyName, username, createdAt, tvshEnabled, payrollEnabled, tatimet}` from `dbo.companyauth` (id = token's company id). `tatimet` = legal rates from `dbo.tatimet` valid today, **read-only**: `tvsh`, `pensioniPuntori`, `pensioniPunedhenesi` (percent, null if not set) and `tap` brackets `[{kufiriPoshtem, kufiriSiperm, perqindja}]`. Read with JDBC (app login), so it doesn't need the tenant's grant on `dbo.tatimet` |
| PATCH | `/company/me` | `{tvshEnabled?, payrollEnabled?}`: only sent fields change, none → 400. Companies **cannot** change tax rates. Returns the updated company. Takes effect on the next request |
| PUT | `/company/password` | `{currentPassword, newPassword}` (min 8; wrong current → 400) → 204. Existing tokens stay valid until they expire |

### Manager — `MenaxheriController` `/menaxheri`
| Method | Path | Access | Notes |
|---|---|---|---|
| POST | `/menaxheri/register` | **C** (`hasRole("COMPANY")`: company token + `X-Tenant-ID`) | how a new tenant gets its managers; manager/worker tokens → 403 |
| GET | `/menaxheri/data` | M | own profile |
| PUT | `/menaxheri/update` | M (SecurityConfig + controller role check) | partial update of own profile |
| GET | `/menaxheri/dashboard` | M | `MenaxheriDashboardResponse` `pasqyra` = sum of `e_paguar` (amount paid, not the price) of projects completed this month (+ `pasqyraTvsh`: VAT on `pasqyra`) |
| GET | `/menaxheri/raporti-financiar` | M | `{projektet: [...]}` of all completed projects (`statusi = 'cm'`), newest completion first, every manager sees all. Optional `?nga=&deri=` (YYYY-MM-DD, completion day, inclusive; `nga` > `deri` → 400). Per project only: `pagesa` (= `e_paguar`, the amount paid, **not** the project price; name kept for installed apps), `dataPerfundimit` (date), `tvshAktiv`, `tvshPerqindja` (rate on completion date, 0 when VAT off), `kostoPuntoreve` (verified `pagesa_sot`; a day on several projects split evenly), `kostoMaterialeve` (`sasia × cmimi_ne_momentin_e_perdorimit`). No project/client details, VAT amount, totals or profit: the app calculates them (`RaportiFinanciarService`) |
| GET | `/menaxheri/puntori` | M | all workers |
| POST | `/menaxheri/puntori/register` | M | create worker (pozita `p`/`nm`/`m`, rrogaDitore ≥ 0, statusi defaults `a`) |
| PUT | `/menaxheri/puntori/{id}` | M | partial update incl. `statusi` `a`/`ja`; notifies the worker (`puntori_perditesuar`): new daily wage, new position (names in `EMRAT_E_POZITAVE`), or "Te dhenat tuaja u perditesuan nga menaxheri" for other changes; nothing if nothing changed |
| DELETE | `/menaxheri/puntori/{id}` | M | |

### Worker — `PuntoriController` `/puntori` (role P, except login)
| Method | Path | Notes |
|---|---|---|
| POST | `/puntori/login` | public |
| GET | `/puntori/dashboard` | `PuntoriDashboardResponse`: this month's verified days, `rrogaEAkumuluar` = sum of `pagesa_sot` of those days (not the current `rroga_ditore`, so it matches the manager reports), `paga` = that after pension/TAP (neto = bruto when payroll is off). Payments (`pagesat_puntoreve`) don't reduce these two; what is still owed: `ePaguar` (gross paid for this month), `mbetur` (= `rrogaEAkumuluar` − `ePaguar`, negative = paid in advance), `mbeturNeto` (net of the earned pay − net of the paid gross, calculated with this month's rates, not from the TAP / pension saved on the payments) |
| GET / PUT | `/puntori/data` | own profile; PUT may change only phone, username, password |
| GET | `/puntori/raportet` | own month report (`RaportiPuntoritService`), worker id from the JWT. `?muaji=&viti=` optional (missing = current month, Europe/Skopje; `muaji` 1–12, `viti` 2000–2100, else 400) → `{muaji, viti, ditetEPunes (verified, half = 0.5), pagaEAkumuluar (sum `pagesa_sot`), pagesat[{idPageses, pagesaBruto, kaTap, tap, kaPension, kontributiPensionit, dataLeshimit, idMenaxherit, emriMenaxherit, mbiemriMenaxherit, pershkrimi}], borxhet[{idBorxhit, shumaEKerkuar, ePaguar, idMenaxherit, emriMenaxherit, mbiemriMenaxherit, dataEKerkeses, dataEAprovimit, dataEPageses, dataEPlanifikuarEKthimit, lloji, statusi}], ePaguar, mbetur}`. `pagesat` = rows of that month; `ePaguar` = their gross total, `mbetur` = `pagaEAkumuluar` − `ePaguar`; `borxhet` = debts whose `data_e_aprovimit` is in that month, cancelled left out; `kaTap` / `kaPension` = amount > 0; `dataEKerkeses` = linked request's `data_krijimit`, else `dataEAprovimit`; `dataEPageses` = `data_e_perfundimit` |

### Clients — `KlientiController` `/klienti` (M)
`POST /klienti`, `GET /klienti`, `GET /klienti/{id}`, `GET /klienti/{id}/projektet`, `PUT /klienti/{id}`, `DELETE /klienti/{id}` (fails if client has projects).
**Client debts** (`KlientiBorxhiService`, calculated, not stored): `GET /klienti/borxhet` (only clients who owe, largest debt first) and `GET /klienti/{id}/borxhet` (404 if the client is missing; total 0.00 and empty list if nothing is owed) → `{idKlientit, emri, mbiemri, numriITelefonit, borxhiTotal, projektet: [{idProjektit, emriProjektit, lokacioni, dataPerfundimit, pagesa, ePaguar, borxhi}]}`. `borxhi` = `pagesa` − `e_paguar`, only `cm` projects where it is > 0, without VAT. Projects nobody filled `e_paguar` in for show the full price as debt. Not related to `/borxhet` (worker debts).
Uniqueness: phone number unique; `UQ_klienti_unique_details (emri, mbiemri, lokacioni, numri_i_telefonit)` — checked in service and mapped in `GlobalExceptionHandler`.

### Offers — `OfertaController` `/ofertat` (M, any manager sees/edits any offer)
| Method | Path | Notes |
|---|---|---|
| POST | `/ofertat` | `{idKlientit, lokacioni, siperfaqja, ambienti?, pershkrimi?, pagesa, tvsh?, idProjektit?, dataSkadimit?, statusi?}`; `statusi` only `d` (default) or `s`; creator manager from JWT → 201 |
| GET | `/ofertat/klienti/{idKlientit}` | client's offers, newest first (404 if client missing) |
| GET | `/ofertat/projekti/{idProjektit}` | offers linked to a project, newest first (404 if project missing) |
| GET | `/ofertat/{id}` | one offer |
| PUT | `/ofertat/{id}` | partial: `numriITelefonit` (changes the **client's** phone, same rules as `PUT /klienti/{id}`, empty string removes), `lokacioni`, `siperfaqja`, `ambienti`, `pershkrimi`, `pagesa`, `tvsh`, `idProjektit` (`hiqProjektin: true` removes the link), `dataSkadimit` (`hiqDataSkadimit: true` removes it). Null = unchanged; `""` clears `ambienti` / `pershkrimi`. Status is not changed here |
| PATCH | `/ofertat/{id}/statusi` | `{statusi, pershkrimiAnulimit?}`: any of `d`/`s`/`a`/`r`/`e` (also back to draft). Reason kept only for `r`, cleared otherwise |
| GET | `/ofertat/{id}/pdf` | same PDF as the public link (see below), for managers |
| POST | `/ofertat/{id}/link` | optional `{rigjenero: true}` → `{url, token, oferta}`. Same token every call (idempotent); `rigjenero` makes a new one and the old link stops working. `d` → `s`; `a`/`r`/`e` unchanged |
| DELETE | `/ofertat/{id}` | → 204; 404 if the offer doesn't exist. The client is not touched |

`OfertaResponse`: `id`, manager `emri/mbiemri`, `idKlientit`, client `emri/mbiemri/numriITelefonit`, `idProjektit`, `emriProjektit`, `lokacioni`, `siperfaqja`, `ambienti`, `pershkrimi`, `pagesa`, `tvsh`, `statusi`, `dataSkadimit`, `dataPranimit`, `dataAnulimit`, `pershkrimiAnulimit`, `dataKrijimit`, `linkUrl` (null until a link exists), `dataShikimit` (first time the client opened the link). A linked project must belong to the offer's client (else 400); many offers can share a project. `siperfaqja`/`pagesa` ≥ 0, max 2 decimals; `tvsh` ≥ 0 (meaning — percent or amount — not decided).

### Public offer link — `PublicOfertaController` (no auth: client without an account)
`permitAll` in SecurityConfig; tenant from the token (§4); per-IP limit 30 GET / 10 PDF / 5 POST per minute (separate buckets, in memory, per instance → 429). Responses carry `Referrer-Policy: no-referrer`, `Cache-Control: no-store`, `X-Robots-Tag: noindex`, a strict CSP.
| Method | Path | Notes |
|---|---|---|
| GET | `/oferta/{token}` | HTML page (`src/main/resources/public-oferta/oferta.html`, static, inline CSS/JS, renders with `textContent`; one screen tall with a fixed bottom bar PDF · Refuzoj · Pranoj), loads the JSON below. Unknown → `oferta-404.html` with 404 |
| GET | `/public/oferta/{token}` | `PublicOfertaResponse`: `id, lokacioni, siperfaqja, ambienti, pershkrimi, pagesa, tvsh, tvshShuma, totali, statusi, dataKrijimit, dataSkadimit, dataPranimit, dataAnulimit, pershkrimiAnulimit, klienti{emri,mbiemri}, kompania{emri}, menaxheri{emri,mbiemri,numriITelefonit}` — nothing else. Sets `data_shikimit` once; marks an expired `d`/`s` offer `e` |
| GET | `/public/oferta/{token}/pdf` | A4 PDF (`OfertaPdfService`, HTML → OpenHTMLtoPDF, tables only, DejaVu Sans embedded). `Content-Disposition: attachment; filename="Oferta-<id>-<Emri-Mbiemri slug>-<YYYY-MM-DD of dataKrijimit>.pdf"; filename*=UTF-8''…`, `Cache-Control: no-store`, `X-Robots-Tag`, `Referrer-Policy: no-referrer`. Built from `PublicOfertaResponse` with **no phone numbers**. Read-only: doesn't set `data_shikimit` or change status; a `d`/`s` offer past `data_skadimit` is *shown* as SKADUAR. Status box for `a`/`r` (+ reason)/`e`. Public page has a "Shkarko PDF" link (every status) |
| POST | `/public/oferta/{token}/prano` | only `d`/`s` and not expired; conditional UPDATE (double tap → 409). → public JSON |
| POST | `/public/oferta/{token}/refuzo` | `{pershkrimiAnulimit?}` (trim, ≤255, empty → null), same rules |

409 messages: `Kjo ofertë është pranuar tashmë.` / `...refuzuar tashmë.` / `Kjo ofertë ka skaduar.` (expired d/s is marked `e` first, committed). 404: `Oferta nuk u gjet ose linku nuk është më i vlefshëm.` After accept/reject **all managers** get `oferta_pranuar` / `oferta_refuzuar` (data `idOfertes`, `idKlientit`, `url: /klientet/{idKlientit}`); a notification failure is only logged. There is **no background expiry job**: offers become `e` only when the public link is used after `data_skadimit` (or by hand). "Now" = Europe/Skopje.

### WhatsApp webhook — `WhatsappWebhookController` `/webhooks/whatsapp` (public, no tenant, no JWT)
| Method | Path | Notes |
|---|---|---|
| GET | `/webhooks/whatsapp` | Meta verification: `hub.mode=subscribe` + `hub.verify_token` equal to `WHATSAPP_VERIFY_TOKEN` → `hub.challenge` as text/plain 200; else 403 |
| POST | `/webhooks/whatsapp` | incoming events: only logged, always 200. **No `X-Hub-Signature-256` check yet** and no tenant mapping |

### Projects — `ProjektiController` `/projekti` (M)
| Method | Path | Notes |
|---|---|---|
| POST | `/projekti/create` | creator manager always assigned; client required; optional managers, workers, materials; defaults `statusi=w`, `statusi_projektit=a`, `prioriteti=s`, `ambienti=m`; optional `idOferta` = accepted offer of the same client to link in the same transaction (missing → 404, other client / not `a` → 400, already linked → 409 via conditional UPDATE; failure rolls the project back); optional `detajet.ePaguar` (amount paid, default 0) |
| GET | `/projekti` | all projects |
| GET | `/projekti/{id}` | details; `detajet.tvsh` = VAT on `pagesa` (rate on completion date, else today; VAT off → 0); `detajet.ePaguar` = amount paid; `oferta` = accepted offer (`statusi = 'a'`) linked to the project as `OfertaResponse` (latest `dataPranimit` if several), null if none |
| GET | `/projekti/form-data` | all managers, workers, materials, clients for the create form |
| PUT | `/projekti/{id}` | partial update; client cannot be changed; managers/workers/materials lists replace the whole set when sent; material price is locked at assignment time; `detajet.ePaguar` null = unchanged |

### Attendance — `PrezencaController` `/prezenca`
| Method | Path | Access | Notes |
|---|---|---|---|
| POST | `/prezenca/apliko` | P | `{llojiOrarit: "f"/"h", idProjektet: [...]}` — once per day (UQ `id_puntorit, dita`); notifies the projects' managers |
| GET | `/prezenca/form-data` | P | worker's projects for the form (only in-progress, `statusi = 'e'`), today's status, last day's projects |
| DELETE | `/prezenca` | P or M | P: deletes own **today's** attendance if still `nv`. M: body `{idPrezencave}`, any status, only on own projects |
| GET | `/prezenca/puntori/{idPuntorit}` | P (self only) or M (only own projects) | statuses `nv` + `v`; each entry has `pagesaSot` (gross day pay from `pagesa_sot`), `tap` (true = payroll on; the app calculates progressive TAP itself) and `pensioniPuntori` (employee pension % valid on `dita`, null when payroll off) |
| GET | `/prezenca` | M | all attendance on manager's projects (same `PrezencaResponse`, incl. `pagesaSot`, `tap`, `pensioniPuntori`) |
| GET | `/prezenca/nv` | M | unverified on manager's projects |
| GET | `/prezenca/raporti-mujor` | M | current-month report for all workers: verified days (half = 0.5), sum of `pagesa_sot` (gross) and `paga` (pension/TAP/net/employer cost via `TatimService`; no deductions when payroll is off); `ePaguar` (gross paid for this month) and `mbetur` (`shumaEKalkuluar` − `ePaguar`) |
| GET | `/prezenca/raporti-puntoreve` | M | current month, verified days only, all workers: `{muaji, nrPuntoreve, pagatEAkumuluara (sum pagesa_sot), ditetGjithsej (half = 0.5), tap (payroll on), pensioniPuntori (% on the 1st, null when payroll off), puntoret[]}`; each worker `{idPuntorit, emri, mbiemri, pozita, ditetEPunes, pagesaTotale, ditet[{idPrezences, dita, llojiOrarit, pagesaSot, projektet[{idProjektit, emriProjektit}]}], pagesat[{idPageses, muaji, dataLeshimit, pagesaBruto, tap, kontributiPensionit}], ePaguar, mbetur}` (`pagesat` = all rows from `pagesat_puntoreve`, newest first; `ePaguar` = gross paid for the current month only, `mbetur` = `pagesaTotale` − `ePaguar`). Only workers with a verified day this month appear in `puntoret`. `muajtPaPaguar[{idPuntorit, emri, mbiemri, pozita, muaji, ditetEPunes, pagesaTotale, ePaguar, mbetur}]` = earlier months (newest first, no lower limit, any worker, also without days this month) where verified pay is more than the payments registered for that month; `mbetur` is always > 0 |
| PATCH | `/prezenca/v` | M | verify `{idPrezencave}` (must be `nv`, on manager's projects) |
| PATCH | `/prezenca/c` | M | cancel `{idPrezencave, arsyejaAnulimit}` (must be `nv`) |
| PATCH | `/prezenca/{id}` | M | edit `statusi`, `llojiOrarit`, `idProjektet`, reason; notifies worker |

### Worker payments — `PagesaPuntoritController` `/pagesat` (M, any manager, any worker)
| Method | Path | Notes |
|---|---|---|
| POST | `/pagesat` | `{idPuntorit, idMenaxherit?, pershkrimi?, muaji, pagesaBruto, tap?, kontributiPensionit?}` → 201. `idMenaxherit` missing = manager from the JWT (unknown → 404); `pershkrimi` trimmed, ≤ 500, empty → null. `muaji` stored as the 1st of the month; amounts ≥ 0, max 2 decimals; several payments per worker and month are allowed, also more than was earned; same worker + month + gross within 60 s (DB clock, worker row locked) → 409 (double tap). Notifies the worker after commit (`pagesa_leshuar`: "Paga juaj per muajin <muaj viti> eshte leshuar me date …", gross total, TAP / pension only when set; data `idPageses`, `muaji`) |
| GET | `/pagesat/puntori/{idPuntorit}` | worker's payments, newest month first, then newest payment (404 if worker missing) |
| PUT | `/pagesat/{id}` | partial: only `pagesaBruto`, `tap`, `kontributiPensionit`, `pershkrimi` (null = unchanged, none → 400; `pershkrimi` trimmed, ≤ 500, `""` removes it); worker, month, manager can't change. No notification |
| DELETE | `/pagesat/{id}` | → 204 |

Response: `{id, idPuntorit, emri, mbiemri, idMenaxherit, emriMenaxherit, mbiemriMenaxherit, pershkrimi, muaji, pagesaBruto, tap, kontributiPensionit, dataLeshimit}` (manager fields / `pershkrimi` null when not set). The `pagesat` list in `/prezenca/raporti-puntoreve` doesn't include manager / description.

### Worker debts — `BorxhiController` `/borxhet` (M, any manager, any worker)
| Method | Path | Notes |
|---|---|---|
| POST | `/borxhet` | `{idPuntorit, shuma, metodaEPageses, dataEPlanifikuarEKthimit?, pershkrimi?, idKerkeses?}` → 201; starts with `paguar` 0, `statusi` `w`. `idKerkeses` = worker request behind the debt: must be approved and of the same worker (400), exist (404), not linked to another debt that isn't cancelled (409). Manager always from the JWT; `shuma` required, ≥ 0, max 2 decimals; `metodaEPageses` `k` / `t`; worker required here although the column is nullable (missing worker → 404). No notification |
| GET | `/borxhet` | all debts, newest approval first |
| GET | `/borxhet/puntori/{idPuntorit}` | one worker's debts, newest first (404 if worker missing) |
| GET | `/borxhet/{id}` | one debt |
| PUT | `/borxhet/{id}` | partial: `shuma`, `metodaEPageses`, `dataEPlanifikuarEKthimit` (`hiqDatenEKthimit: true` removes it; both → 400), `paguar` (0 to `shuma`, checked on the final values), `statusi`, `pershkrimi`, `dataEShtyrjes` (any time; `hiqDatenEShtyrjes: true` removes it), `pershkrimiIShtyrjes`, `pershkrimiIAnulimit` (only while `c`, else 400), `idKerkeses` (same rules as POST; `hiqKerkesen: true` removes it); `""` clears a description; none → 400. `dataEPerfundimit` is set when `statusi` becomes `p`, `dataEAnulimit` when it becomes `c` (Europe/Skopje); they and the cancel description are cleared when the status changes again. Reopening a cancelled debt whose request already has another debt → 409. Worker, manager, approval date can't change |
| DELETE | `/borxhet/{id}` | → 204 |

Response: `{id, idPuntorit, emri, mbiemri, idMenaxherit, emriMenaxherit, mbiemriMenaxherit, shuma, metodaEPageses, dataEAprovimit, dataEPlanifikuarEKthimit, paguar, statusi, pershkrimi, dataEPerfundimit, dataEShtyrjes, pershkrimiIShtyrjes, dataEAnulimit, pershkrimiIAnulimit, idKerkeses, titulliKerkeses}`. Debts are only recorded: they don't change pay, reports or dashboards. `paguar` and `statusi` are independent (neither changes the other).

### Requests — `KerkesaController` `/kerkesat` (P and M)
| Method | Path | Access | Notes |
|---|---|---|---|
| POST | `/kerkesat` | P | `{idMenaxherit, titulli, pershkrimi?}` → sent to that manager (notified) |
| GET | `/kerkesat/menaxheret` | P | managers to choose from |
| GET | `/kerkesat?statusi=w` | P/M | P: own; M: sent to them |
| GET | `/kerkesat/{id}` | P/M | someone else's request → 404 (not 403) |
| PUT | `/kerkesat/{id}` | P | own, only while `w`; may change manager |
| DELETE | `/kerkesat/{id}` | P | own, only while `w` |
| PATCH | `/kerkesat/{id}/aprovo` | M | optional `{pershkrimiAprovimit}`; notifies worker |
| PATCH | `/kerkesat/{id}/refuzo` | M | optional `{pershkrimiAnulimit}`; notifies worker |

### Notifications
- `NjoftimController` `/njoftimet` (P/M, always own only): `GET ?page=0&size=20`, `GET /te-palexuara/numri` (unread count), `PATCH /{id}/lexuar`, `PATCH /lexuar` (all), `DELETE /{id}`, `DELETE` (all).
- `NotificationController` `POST /notifications/send` (M): `{marresit: [{roli: "puntor"|"menaxher", id}], titulli, mesazhi}` → 202, push sent in background.
- `PushTokenController` `/push-token` (P/M): `POST {token, platform: "a"|"i"}` after login/app start (moves token to current user if it existed); `DELETE {token}` on logout.

## 6. Data model (tenant schema unless noted)

| Entity (class) | Table | Key fields / notes |
|---|---|---|
| — (JDBC only) | `dbo.tenants` | central tenant registry (read/written by `TenantService` with `JdbcTemplate`, no entity) |
| — (JDBC only) | `dbo.oferta_linket` | public offer link lookup: `token` (PK) → `tenant_id`, `oferta_id`. Read/written only with the app login through `OfertaLinkuRegjistri` (wrapped DataSource, so never on a tenant `EXECUTE AS` connection). No FK; `deleteTenant` deletes its rows. Stale rows are harmless (the offer is looked up by the same token inside the tenant → 404) |
| — (JDBC only) | `dbo.companyauth`, `dbo.companyauth_codes` | company accounts and enrollment codes. `companyauth` also holds `tvsh_enabled` (charges VAT on services) and `payroll_enabled` (withholds pension + TAP), BIT (DB defaults: `tvsh_enabled` 0, `payroll_enabled` **1**); changed by `PATCH /company/me`; `UQ_companyauth_tenant` = one row per tenant. |
| `Tatim` | `dbo.tatimet` | tax rates shared by all tenants: `lloji` (`tvsh`, `pensioni_puntori`, `pensioni_punedhenesi`, `tap`), `perqindja`, TAP bracket `kufiri_poshtem`/`kufiri_siperm` (null for flat rates), validity `data_fillimit`/`data_mbarimit` (null = still valid). `TatimRepository.findValideNeDate(lloji, date)`. Tenant DB users need `GRANT SELECT ON dbo.tatimet` |
| `menaxheri` | `menaxheri` | emri, mbiemri, numri_telefonit (unique), email, username (unique), password |
| `puntori` | `puntori` | + pozita, rroga_ditore, statusi, data_e_deaktivizimit (DB-managed) |
| `klienti` | `klienti` | emri, mbiemri, numri_i_telefonit, lokacioni |
| `projekti` | `projekti` | emri, lokacioni, kerkesa, statusi, prioriteti, statusi_projektit, ambienti, planned dates, FK id_klientit |
| `projektidetajet` | `projekti_detajet` | 1:1 with project: m2, pagesa, `e_paguar` DECIMAL(12,2) NOT NULL default 0.0 (amount paid, CK > -1, so small negatives like -0.50 pass; not compared with `pagesa`; **not in the template yet**, new tenants get it from `db/TenantPatches.sql`), pershkrimi, dita_fillimit / dita_perfundimit / dita_anulimit, pershkrimi_anulimit |
| `ProjektiPrezencaMenaxheret` | (join) | project ↔ manager assignment |
| `ProjektiPrezencaPuntoret` | (join) | project ↔ worker assignment |
| `materiali` | `materiali` | emri, cmimi, kategoria |
| `ProjektiMateriali` | `projekti_materiali` | sasia, cmimi_ne_momentin_e_perdorimit (locked price) |
| `prezencapuntoreve` | `Prezenca_Puntoreve` | one row per worker per day: dita, lloji_orarit, statusi (char(2), trimmed), arsyeja_anulimit, data_anulimit, **pagesa_sot (computed by DB, read-only)** |
| `PrezencaPuntoreveDetajet` | `prezenca_puntoreve_detajet` | projects worked that day (cascade with attendance; project may be null) |
| `Kerkesa` | `kerkesat` | puntori (not updatable), menaxheri, titulli, pershkrimi, statusi, pershkrimi_aprovimit, pershkrimi_anulimit; **decision dates set by DB trigger** |
| `Njoftim` | `njoftimet` | exactly one of id_puntorit / id_menaxherit; tipi, titulli (≤100), mesazhi (≤500), data_json, eshte_lexuar, data_leximit |
| `Oferta` | `ofertat` | price quote: FK `id_menaxherit`, `id_klientit` (both nullable, DB `ON DELETE CASCADE`), lokacioni, siperfaqja DECIMAL(10,2), ambienti, pershkrimi NVARCHAR(MAX) (optional, no length limit), pagesa DECIMAL(18,2), `TVSH` INT, data_krijimit (DB default, read back via `@Generated`), `id_projektit` (nullable FK → `projekti`, `ON DELETE SET NULL`), `statusi` CHAR(1) default `d` (CK: `d`/`s`/`a`/`r`/`e`), `data_skadimit`, `data_pranimit` / `data_anulimit` (**set by trigger `TR_ofertat_statusi_dates`** when statusi becomes `a` / `r`, cleared when it leaves; read back via `@Generated` on insert+update), `pershkrimi_anulimit` NVARCHAR(MAX), `link_token` VARCHAR(64) (unique filtered index), `data_krijimit_linkut`, `data_shikimit`. Base table in `TenantTemplate.sql`; existing tenants: `sql/migrations/2026-12-04_ofertat.sql`, then `2026-12-06_ofertat_statusi_projekti.sql` and `2026-12-06_ofertat_linku.sql` (**not in the template yet: re-export it**) |
| `PagesaPuntorit` | `pagesat_puntoreve` | worker payment for a month (several per month allowed): FK `id_puntorit` → `puntori` (**no cascade**: a worker with payments can't be deleted → 400), optional `id_menaxherit` BIGINT (FK `FK_pagesat_puntoreve_menaxheri` → `menaxheri`, no cascade: a manager linked to payments can't be deleted; index `IX_pagesat_puntoreve_id_menaxherit`), `pershkrimi` NVARCHAR(500) null, `muaji` DATE (always the 1st), `pagesa_bruto` DECIMAL(18,2), `TAP` DECIMAL(18,2) null, `kontributi_pensionit` **INT** null, `data_leshimit` (DB default `SYSDATETIME()`, read back via `@Generated`). Index `IX_pagesat_puntoreve_puntori_muaji` (`id_puntorit, muaji`), not unique since 2026-12-16. Existing tenants: `sql/migrations/2026-12-09_pagesat_puntoreve.sql`, `2026-12-09_pagesat_puntoreve_menaxheri.sql`, `2026-12-16_pagesat_puntoreve_shume_pagesa.sql`; new tenants: `db/TenantPatches.sql` (**not in the template yet: re-export it**) |
| `Borxhi` | `borxhet` | worker debt: `id_puntorit` / `id_menaxherit` BIGINT null (FKs `FK_borxhet_puntori` / `FK_borxhet_menaxheri`, **no cascade**: a worker or manager with debts can't be deleted), `shuma` DECIMAL(18,2) default 0.0, `metoda_e_pageses` NVARCHAR(1) (CK `k`/`t`), `data_e_aprovimit` DATETIME2 (DB default `SYSDATETIME()`, read back via `@Generated`), `data_e_planifikuar_e_kthimit` DATE null, `paguar` DECIMAL(18,2) default 0.0 (CK 0 ≤ `paguar` ≤ `shuma`), `statusi` NVARCHAR(1) default `w` (CK), `data_e_perfundimit` DATETIME2 (CK: set exactly when `p`), `data_e_anulimit` DATETIME2 (CK: set exactly when `c`), `data_e_shtyrjes` DATE, `pershkrimi` / `pershkrimi_i_shtyrjes` / `pershkrimi_i_anulimit` NVARCHAR(500) null, `id_kerkeses` BIGINT null (FK `FK_borxhet_kerkesat`, no cascade; filtered unique index `UX_borxhet_id_kerkeses` = one debt that isn't cancelled per request). Dates are filled by `BorxhiService`, not a trigger: by hand in SQL set status and date together. Existing tenants: `sql/migrations/2026-12-12_borxhet.sql`, then `2026-12-12_borxhet_statusi.sql` and `2026-12-12_borxhet_kerkesa.sql`; new tenants: `db/TenantPatches.sql` (**not in the template yet: re-export it**) |
| `VerifikimiOtp` | `verifikimi_otp` | OTP codes: `numri_telefonit` NVARCHAR(20) (E.164, where the code went), `qellimi` CHAR(2), `lloji_perdoruesit` CHAR(2), `id_perdoruesit` BIGINT (no FK), `kodi_hash` NVARCHAR(255), `tentativat` INT default 0, `data_krijimit` / `data_skadimit` / `data_perdorimit` DATETIME2, **all set by `OtpService` (Europe/Skopje), no DB default**; `data_perdorimit` set = used or replaced. Index `IX_verifikimi_otp_telefoni` (`numri_telefonit, qellimi, data_krijimit`). Rows older than 1 day are deleted when a new code is sent. Existing tenants: `sql/migrations/2026-12-18_verifikimi_otp.sql` (run 2026-12-18); new tenants: `db/TenantPatches.sql` (**not in the template yet**) |
| `PushToken` | `push_tokens` | expo_token (unique), platform, owner = one worker or one manager |

Columns marked `insertable=false, updatable=false` (e.g. all `data_krijimit`) are filled by the DB — never set them from Java. Schema changes must be done in SQL Server by hand (and in every tenant schema). Migration scripts are kept in `sql/migrations/` (named `YYYY-MM-DD_<name>.sql`, re-runnable, not run automatically).

**Tax design (in progress):** rates live in `dbo.tatimet`; calculations will be done in Spring Boot (`BigDecimal`), and the calculated amounts saved on the record (VAT columns on `projekti_detajet`, monthly pay in a future `pagat_mujore` table). Payroll order: employee pension from gross → TAP on (gross − employee pension) by progressive brackets (`kufiri_poshtem < x <= kufiri_siperm`) → net; employer pension is an extra cost. `TatimService` does it: `kalkulatorIPages(date)` returns a `PagaKalkulator` (rates read once; with `payroll_enabled` off no rates are read and net = gross), `llogaritTvsh(amount, date)` (VAT off → 0). Flag on but no valid rate in `dbo.tatimet` → `TatimetMungojneException` → 500. Used by `/prezenca/raporti-mujor` and `/puntori/dashboard` (pay), `GET /projekti/{id}`, `/menaxheri/dashboard` and `/menaxheri/raporti-financiar` (VAT). `projekti_detajet.pagesa` is the price **without** VAT; VAT is calculated on read, not stored. Kosovo rates: `sql/migrations/2026-11-30_tatimet_kosovo_rates.sql` (verify with an accountant). Not implemented yet: storing VAT on projects, the `pagat_mujore` table.

### Status / code values
| Field | Values |
|---|---|
| `projekti.statusi` | `w` waiting (default on create), `e` in progress, `cm` completed, `c` cancelled. Changing status stamps `dita_fillimit` (e) / `dita_perfundimit` (cm) / `dita_anulimit` (c) and clears the others |
| `projekti.prioriteti` default `s`; `ambienti` default `m`; `statusi_projektit` default `a` | other values not validated in Java |
| `puntori.pozita` | `p` Puntor, `nm` Ndihmes Mjeshter, `m` Mjeshter |
| `puntori.statusi` | `a` active, `ja` inactive (inactive cannot log in / refresh) |
| `prezenca.statusi` | `nv` not verified, `v` verified, `c` cancelled |
| `prezenca.lloji_orarit` | `f` full day (1 day, full wage), `h` half day (0.5 day, half wage) |
| `kerkesa.statusi` | `w` waiting, `a` approved, `d` declined |
| `ofertat.statusi` | `d` draft (default), `s` sent, `a` accepted, `r` rejected, `e` expired |
| `borxhet.metoda_e_pageses` | `k` kompensim i rroges (taken from pay), `t` tjeter (other) |
| `borxhet.statusi` | `w` ne pritje (default), `p` paguar, `d` shtyre, `c` anuluar |
| `push_tokens.platform` | `a` android, `i` ios |
| `verifikimi_otp.qellimi` | `NT` ndrysho telefonin, `HF` harruar fjalekalimin |
| `verifikimi_otp.lloji_perdoruesit` | `MN` menaxheri, `PU` puntori |
| `njoftim.tipi` | `prezenca_e_re`, `prezenca_kujtese`, `prezenca_verifikuar`, `prezenca_anuluar`, `prezenca_fshire`, `kerkesa_e_re`, `kerkesa_e_aprovuar`, `kerkesa_e_refuzuar`, `puntori_perditesuar`, `oferta_pranuar`, `oferta_refuzuar`, `pagesa_leshuar`; `null` = manual message |

## 7. Cross-cutting behavior

- **Attendance reminder** (`KujtesaPrezencaveService`, `@Scheduled`, 20:00 Europe/Skopje, see `app.kujtesa-prezencave.cron`): for every active tenant (`TenantService.findActive`) it sets `TenantContext` by hand, finds the managers with at least one `nv` attendance on one of their projects (`PrezencaPuntoreveRepository.findMenaxheriIdsMePaVerifikuara`) and sends them "Keni pjesëmarrje të paverifikuara të punëtorëve, verifiko tani." (tipi `prezenca_kujtese`, data `url=/pjesemarrjet`). One failing tenant is logged and skipped. Runs on every app instance: if the Web App is ever scaled out, managers get one reminder per instance.
- **Notifications** (`NotificationService`): saves one `njoftimet` row per recipient, then pushes to all their devices via `ExpoPushSender` (`@Async`, batches of 100 to `https://exp.host/--/api/v2/push/send`, deletes tokens reported `DeviceNotRegistered`). When called inside a transaction, it runs **after commit** in its own transaction, so a notification failure never rolls back the business action.
- **Dashboards** (`DashboardService`): manager — active workers, `nv` attendance on own projects, active projects (`e`+`w`), sum of `e_paguar` of projects completed this month, client count. Worker — verified days this month, earned pay this month (sum of `pagesa_sot`), own waiting requests.
- **Errors** (`GlobalExceptionHandler`): SQL Server codes 2627/2601 (unique) and 547 (FK/check) are turned into 400 with Albanian messages.
- **Bean validation**: `@Valid` is used only on the `/projekti` create/update bodies (for `detajet.ePaguar`: > -1, max 10 digits + 2 decimals); `MethodArgumentNotValidException` → 400 with the field's message. Everything else is validated by hand in services.
- Services flush early (`saveAndFlush`) so DB constraint errors (e.g. double taps) surface inside the call and get mapped to 400.

## 8. Known issues / gotchas (verify before relying on them)

- `GET /projekti`, `/projekti/form-data`, `PUT /projekti/{id}` rely only on `SecurityConfig` (no controller checks); `PUT` doesn't verify the manager is assigned to the project.
- `dbo.tenants.domain` is NULL for tenants created by `POST /auth/company/register`. Its uniqueness must be a **filtered** unique index (`UQ_tenants_domain ... WHERE domain IS NOT NULL`): a plain UNIQUE constraint allows only one NULL and made every registration after the first fail (fix: `sql/migrations/2026-12-08_tenants_domain_unique_nullable.sql`).
- `POST /auth/company/register` is public and creates a schema + server login per call: there is no rate limit or invite check yet.
- `dbo.tenants`, `dbo.companyauth`, `dbo.companyauth_codes`, `dbo.tatimet`, `dbo.oferta_linket` must exist **only in `dbo`**, never in tenant schemas (the template tool leaves them out). `dbo` itself still holds a copy of the tenant tables (the original single tenant): never write `dbo.` in front of a tenant table in a query, or it reads that copy instead of the tenant's.
- `TenantService.deleteTenant(tenantKey, confirmSchemaName)` permanently deletes a tenant in one transaction: drops every object in its schema (FKs → temporal versioning off → views/procs → tables → functions → synonyms/sequences → types), the schema, the `<schema>_user` DB user, and its rows in `dbo.companyauth_codes`, `dbo.companyauth`, `dbo.tenants`; after commit drops the `<schema>_user` login in master (`loginDropped=false` if that failed). Refuses unregistered/protected schemas, a wrong confirmation, or FKs from other schemas into it. Not exposed by any endpoint; to delete a tenant by hand use `sql/tools/delete_tenant.sql` in SSMS (same steps, one transaction), then `DROP LOGIN [<schema>_user]` on a **master** connection (the Azure Portal query editor can't open master: use SSMS/Azure Data Studio or Cloud Shell `sqlcmd -d master`). Deleting `dbo.companyauth` directly fails on `FK_companyauth_codes_companyauth`: delete `companyauth_codes` first.
- `/error` is `permitAll` in `SecurityConfig`: an unhandled exception is forwarded there without JWT auth, so without it every 500 showed up as 403.
- `GET /company/me` reads the legal rates from `dbo.tatimet` with JDBC (app login), not through the tenant connection, so it works even if a tenant user lacks `GRANT SELECT ON dbo.tatimet`. Tax **calculations** still read through the tenant connection and need that grant.
- If `sql/migrations/2026-12-03_companyauth_normat.sql` (v0.2.13, removed in v0.2.15) was run, `dbo.companyauth` has unused columns `tvsh_perqindja`, `pensioni_puntori_perqindja`, `pensioni_punedhenesi_perqindja`; they can be dropped.
- The enrollment code is returned in the API response (dev mode); production should send it via email/SMS (`OtpDerguesi` could be reused).
- The phone-change uniqueness check loads all managers / workers of the tenant to compare normalized numbers (fine for small companies).
- `ofertat` FKs must reference `menaxheri` / `klienti` (not `menaxheret` / `klientet`). An earlier ad-hoc script used the wrong names and silently skipped the FKs; `sql/migrations/2026-12-04_ofertat.sql` creates the table where missing, adds `pershkrimi` where missing, and adds the FKs.
- `.vscode/` is gitignored.
- A Spring bean with more than one constructor (e.g. an extra one for tests with a `Clock`) **must mark the real one `@Autowired`**, or the app fails at startup ("No default constructor found"; v0.2.22 went down this way). CI skips tests, so `BeanKonstruktoretTest` / `MolerApplicationTests` only help when tests are run locally.
- `data_pranimit` / `data_anulimit` (offers, kerkesat) come from `SYSDATETIME()` in triggers = DB server time (UTC on Azure SQL), while Java uses Europe/Skopje for expiry checks.
- The public-link rate limit is per app instance (in memory); scale-out multiplies it.
- `POST /webhooks/whatsapp` is public and does not verify Meta's `X-Hub-Signature-256` yet (needs the App Secret): don't act on its payload until that is added.

---

## Changelog

Newest first. Add an entry on every push (see the standing instruction at the top).

- **v0.2.54** (2026-12-18) — **API change (not used by any app yet):** the forgotten password works by username: `POST /auth/fjalekalimi/kodi` and `/verifiko` take `username` instead of `numriTelefonit`; the code goes to the phone saved on that manager / worker account (type from `lloji`). `PUT /llogaria/telefoni` saves the new number as `0XXXXXXXX` (like the app and the other endpoints) instead of `+383…`, and returns that form. No DB change. Tests: `OtpServiceTest`.

- **v0.2.53** (2026-12-18) — OTP codes through Sent.dm (new Maven dependency `dm.sent:sent-java` 0.53.0). New table `verifikimi_otp` (already added by hand in every tenant schema; record `sql/migrations/2026-12-18_verifikimi_otp.sql`; new tenants via `db/TenantPatches.sql`). New `OtpController` / `OtpService`: forgotten password `POST /auth/fjalekalimi/kodi`, `/verifiko` (→ reset token), `/ndrysho`; phone change `POST /llogaria/telefoni/kodi`, `PUT /llogaria/telefoni` (P/M in `SecurityConfig`). New reset token type `PASSWORD_RESET` in `JwtUtil`, 429 / 503 handlers. Existing endpoints unchanged. **Set `SENT_DM_API_KEY` in Azure** (optional `OTP_TEMPLATE_SLUG`, `OTP_KANALI`, `OTP_PREFIKSI_SHTETIT`). Tests: `OtpServiceTest`, `TelefoniFormatTest`, `SentDmOtpDerguesiTest`.

- **v0.2.52** (2026-12-17) — Evening attendance reminder for managers: new `KujtesaPrezencaveService` (`@Scheduled` 20:00 Europe/Skopje, new `SchedulingConfig` with `@EnableScheduling`) goes through every active tenant (new `TenantService.findActive`), finds managers with `nv` attendance on their projects (new `PrezencaPuntoreveRepository.findMenaxheriIdsMePaVerifikuara`) and notifies them ("Keni pjesëmarrje të paverifikuara të punëtorëve, verifiko tani.", new tipi `prezenca_kujtese`, data `url=/pjesemarrjet`). Time set by new optional env var `KUJTESA_PREZENCAVE_CRON` (`-` = off). No DB or API change. Added `KujtesaPrezencaveServiceTest`.
- **v0.2.51** (2026-12-16) — `GET /prezenca/raporti-puntoreve` has a new list `muajtPaPaguar` (additive): earlier months not paid or only partly paid, also for workers without days this month. Months worked before payments were registered in the app show as unpaid until a payment is added. New queries `PrezencaPuntoreveRepository.findPagatMujorePara`, `PagesaPuntoritRepository.sumBrutoPerMuajPara`. No DB change. Test: `PrezencaServiceRaportiTest`.

- **v0.2.50** (2026-12-16) — Several payments per worker per month, and the amount still owed.
  - DB: `UQ_pagesat_puntoreve_puntori_muaji` replaced by a normal index (`sql/migrations/2026-12-16_pagesat_puntoreve_shume_pagesa.sql`, run on 2026-12-16 in all 3 schemas; new tenants via `db/TenantPatches.sql`). **Companies registered between that run and this deploy still get the old rule: run it again after deploying.**
  - `POST /pagesat`: the same month again is accepted; 409 only for the same worker + month + gross within 60 seconds.
  - New fields `ePaguar`, `mbetur` in `GET /puntori/dashboard` (+ `mbeturNeto`), `/puntori/raportet`, `/prezenca/raporti-mujor` and per worker in `/prezenca/raporti-puntoreve` (additive; existing fields unchanged).
  - Tests: `PagesaPuntoritServiceTest`, `DashboardServiceTest`, `RaportiPuntoritServiceTest`.

- **v0.2.49** (2026-12-14) — New `GET /puntori/raportet?muaji=&viti=` (P, worker from the JWT): the worker's month — verified days and gross pay, that month's payments (manager, release date, TAP / pension and whether they were withheld) and debts recorded that month (amount, repaid, manager, request / approval / paid dates, `k`/`t`). New `RaportiPuntoritService`, `dto/Raporti/PuntoriRaportiResponse`, queries `PagesaPuntoritRepository.findByPuntori_IdAndMuajiOrderByIdDesc` and `BorxhiRepository.findTeMuajitPaTeAnuluara`. No DB or `SecurityConfig` change (`/puntori/**` is already P). Tests: `RaportiPuntoritServiceTest`.

- **v0.2.48** (2026-12-13) — Public offer page (`public-oferta/oferta.html`) redesigned; HTML/CSS/JS only, no API, DB or Java change.
  - One screen tall (`100dvh`): navy header (company, status pill, `Oferta #id`, dates), total card (subtotal / VAT on the side), colored tiles Për / Sipërfaqja / Ambienti / Lokacioni, description clamped to 3 lines ("Shiko më shumë"), rejection reason, manager contact with a call button. Only the middle scrolls.
  - Bottom bar always visible: PDF · Refuzoj · Pranoj ofertën; after an answer it shows the result next to PDF. Same calls, confirm window, PDF download and 409 handling as before; still `textContent` only, inline CSS/JS within the existing CSP.

- **v0.2.47** (2026-12-12) — **Run `sql/migrations/2026-12-12_borxhet_statusi.sql`, then `2026-12-12_borxhet_kerkesa.sql` before deploying** (otherwise every `/borxhet` request fails; new tenants via `db/TenantPatches.sql`).
  - Worker debts: repaid amount `paguar`, `statusi` (`w`/`p`/`d`/`c`) with paid / cancelled dates, postponement date, descriptions, optional link to the approved worker request (`idKerkeses`). New optional fields in `POST` / `PUT /borxhet` and in the response.
  - Client debts: new `GET /klienti/borxhet` and `GET /klienti/{id}/borxhet` (`pagesa` − `e_paguar` of completed projects). No DB change.
  - Tests: `KlientiBorxhetTest`, more cases in `BorxhiControllerTest`.

- **v0.2.46** (2026-12-12) — Worker debts: new table `borxhet` (already added by hand in every tenant schema; record `sql/migrations/2026-12-12_borxhet.sql`; new tenants via `db/TenantPatches.sql`). New `Borxhi` entity, repository, `BorxhiService`, `BorxhiController`: `POST /borxhet`, `GET /borxhet`, `GET /borxhet/puntori/{id}`, `GET` / `PUT` / `DELETE /borxhet/{id}` (M; `SecurityConfig`: `/borxhet/**` → MENAXHER). Debts are only recorded: pay and reports don't change, no notification. Tests: `BorxhiControllerTest`, `BorxhetAksesiTest` (real security chain).

- **v0.2.45** (2026-12-12) — Manager revenue now uses the amount paid (`e_paguar`) instead of the project price: `pasqyra` in `GET /menaxheri/dashboard` and `pagesa` in `GET /menaxheri/raporti-financiar` (field names unchanged, **values change**; completed projects only, as before). VAT is still added on top of that amount. Completed projects without `e_paguar` filled in count as 0 revenue. Docs: fixed the approve / decline request fields (`pershkrimiAprovimit` / `pershkrimiAnulimit`). Tests: `DashboardServiceTest`, `RaportiFinanciarServiceTest`. No DB change.

- **v0.2.44** (2026-12-12) — Amount paid on projects: `projekti_detajet.e_paguar` (already added by hand in every tenant schema; record `sql/migrations/2026-12-12_projekti_detajet_e_paguar.sql`; new tenants via `db/TenantPatches.sql`). `POST /projekti/create` and `PUT /projekti/{id}` accept optional `detajet.ePaguar` (default 0 / unchanged; invalid → 400), `GET /projekti/{id}` returns it (additive). First use of `@Valid`, with a 400 handler in `GlobalExceptionHandler`. Tests: `ProjektiEPaguarTest`.

- **v0.2.43** (2026-12-10) — CI only: new `.github/workflows/claude.yml` (Claude Code GitHub agent via `@claude`, needs the Claude GitHub App + `ANTHROPIC_API_KEY` or `CLAUDE_CODE_OAUTH_TOKEN` secret) and `.github/workflows/tests.yml` (`./mvnw test` on PRs to `main`). `mvnw` marked executable in git. No code, API or DB change.

- **v0.2.42** (2026-12-10) — Docs only: new `README.md` (overview, architecture, setup, configuration, API overview, glossary, testing, deployment, known limitations). No code, API or DB change.

- **v0.2.41** (2026-12-10) — `PUT /pagesat/{id}` also accepts `pershkrimi` (additive): null = unchanged, trimmed, ≤ 500, `""` removes it; a body with only `pershkrimi` is valid. Test `perditeso_pershkrimi_setTrimClear`. No DB change.

- **v0.2.40** (2026-12-10) — Fix: `GET /puntori/dashboard` `rrogaEAkumuluar` (and `paga`) now sums each verified day's stored `pagesa_sot` instead of the worker's current `rroga_ditore` × days, so a mid-month wage change no longer reprices old days and the worker sees the same amount as `/prezenca/raporti-mujor` / `raporti-puntoreve`. Response shape unchanged. No DB change.

- **v0.2.39** (2026-12-09) — WhatsApp Cloud API webhook: new public `WhatsappWebhookController` `GET /webhooks/whatsapp` (Meta verification against new env var `WHATSAPP_VERIFY_TOKEN` → `app.whatsapp.verify-token`) and `POST /webhooks/whatsapp` (logs events, 200). `SecurityConfig` permits the path; `TenantFilter` and `JwtAuthFilter` skip it. No DB change. **Set `WHATSAPP_VERIFY_TOKEN` in Azure.**

- **v0.2.38** (2026-12-09) — Payments get a manager and a description: `pagesat_puntoreve.id_menaxherit` (BIGINT null, FK → `menaxheri`, index) and `pershkrimi` NVARCHAR(500) null (already added by hand; record `sql/migrations/2026-12-09_pagesat_puntoreve_menaxheri.sql`; new tenants via `db/TenantPatches.sql`). `POST /pagesat` accepts `idMenaxherit?` (default: JWT manager) and `pershkrimi?`; payment responses add `idMenaxherit`, `emriMenaxherit`, `mbiemriMenaxherit`, `pershkrimi` (additive). Registering a payment notifies the worker (`pagesa_leshuar`). New `OfertaFormat.muajiViti`. Tests extended in `PagesaPuntoritServiceTest`.

- **v0.2.37** (2026-12-09) — Worker payments: new table `pagesat_puntoreve` (already added by hand in every tenant schema; record `sql/migrations/2026-12-09_pagesat_puntoreve.sql`; new tenants get it from `db/TenantPatches.sql`). New `PagesaPuntorit` entity, repository, `PagesaPuntoritService`, `PagesaPuntoritController`: `POST /pagesat`, `GET /pagesat/puntori/{id}`, `PUT /pagesat/{id}`, `DELETE /pagesat/{id}` (M). New `GET /prezenca/raporti-puntoreve` (M): current-month totals + each worker's verified days, projects, shift, `pagesaSot` and payment history; `tap` / `pensioniPuntori` on the body. `SecurityConfig`: `/pagesat/**` and the new report path → MENAXHER. Tests: `PagesaPuntoritServiceTest`.

- **v0.2.36** (2026-12-08) — New SSMS script `sql/tools/delete_tenant.sql`: deletes one tenant by hand (schema objects, schema, DB user, `dbo` rows in FK order) with a schema-name confirmation; the login is dropped separately on master. No app/API change.

- **v0.2.35** (2026-12-08) — Fix: companies created after v0.2.20 got an old `ofertat` table (template not re-exported) → offers failed with `Invalid column name 'id_projektit'` / `'data_krijimit_linkut'`. New `db/TenantPatches.sql` (idempotent, run after the template on `registerCompany`) adds the v0.2.20 / v0.2.21 offer columns, FK, check, indexes and trigger. **Existing broken tenants: re-run `sql/migrations/2026-12-06_ofertat_statusi_projekti.sql` then `2026-12-06_ofertat_linku.sql`** (they loop over all schemas). No API change.

- **v0.2.34** (2026-12-08) — Fix: after logging in as a different company the web page got 403 on `/company/me` (login gave no tenant info, so the page kept sending the old `X-Tenant-ID` → "Tenant mismatch"). `POST /auth/company/login` and `/auth/company/refresh` now also return `tenantKey` and `companyName` (additive); `TenantFilter` skips `/auth/company/login` (no `X-Tenant-ID` needed). No DB change.

- **v0.2.33** (2026-12-08) — Fix: `POST /auth/company/register` failed after the first tenant without a domain (`UQ_tenants_domain` was a plain UNIQUE constraint on nullable `dbo.tenants.domain`, only one NULL allowed). **Run `sql/migrations/2026-12-08_tenants_domain_unique_nullable.sql`** (replaces it with a filtered unique index `WHERE domain IS NOT NULL`). No code/API change.

- **v0.2.32** (2026-12-08) — **API change:** `GET /menaxheri/raporti-financiar` rows now hold only `pagesa`, `dataPerfundimit`, `tvshAktiv`, `tvshPerqindja`, `kostoPuntoreve`, `kostoMaterialeve`. Removed `idProjektit`, `emriProjektit`, `lokacioni`, `idKlientit`, `emriKlientit`, `mbiemriKlientit`, `oraPerfundimit`, `tvsh`, `totali`, `fitimi` (the app calculates VAT, total and profit). No DB change.

- **v0.2.31** (2026-12-08) — New `GET /menaxheri/raporti-financiar` (M): completed projects with project/client info, completion date + time, price, VAT, labor cost (verified `pagesa_sot`, shared days split evenly), material cost and profit; optional `nga`/`deri` filter; no totals in the response. New `RaportiFinanciarService`, `dto/Raporti/RaportiFinanciarResponse`, report queries in the ProjektiDetajet, ProjektiMateriali and Prezenca repositories; `SecurityConfig` adds the path to the MENAXHER matcher. Tests: `RaportiFinanciarServiceTest`. No DB change.

- **v0.2.30** (2026-12-07) — Cleanup, no API change. Removed the unused `spring-boot-starter-websocket` and `spring-boot-starter-security-oauth2-resource-server` dependencies (+ their test starters) and the dead `/ws` skip in `JwtAuthFilter` (no WebSocket endpoint existed). `MolerApplicationTests` now starts the full context without a DB (fake datasource, dialect set, test `SECRET_KEY`), so `./mvnw test` passes locally (55/55) and catches startup wiring errors.

- **v0.2.29** (2026-12-07) — `POST /projekti/create` accepts optional `idOferta` (additive): the accepted offer of the same client is linked to the new project (`id_projektit`) in the same transaction. 404 `Oferta nuk u gjet.`, 400 other client / not accepted, 409 already linked. Offer status and dates untouched. `PUT /ofertat/{id}` `{idProjektit}` still works. No DB change.

- **v0.2.28** (2026-12-07) — `PrezencaResponse` adds `tap` (boolean, payroll on) and `pensioniPuntori` (employee pension % valid on `dita`, null when payroll off), so `GET /prezenca/puntori/{idPuntorit}` and `GET /prezenca` return them (additive). TAP brackets are not sent; the app calculates TAP. New `TatimService.pensioniPuntoriNeDate`. Payroll on without a valid rate → 500. No DB change.

- **v0.2.27** (2026-12-07) — `GET /projekti/{id}` adds `oferta` (additive): the accepted offer (`statusi = 'a'`) linked to the project, same shape as `OfertaResponse`, most recently accepted if several, null if none. `ProjektiService` now depends on `OfertaService`. No DB change.

- **v0.2.26** (2026-12-07) — Fix of v0.2.25: `GET /prezenca/form-data` now lists only the worker's projects with `statusi = 'e'` (in progress); the `statusi_projektit` filter is gone (every project has the default `a`, so it filtered nothing). `projektetEFundit` unchanged. No DB change.

- **v0.2.25** (2026-12-07) — `GET /prezenca/form-data` lists only the worker's projects with `statusi_projektit = 'a'` (still excluding cancelled `statusi = 'c'`). No DB change.

- **v0.2.24** (2026-12-06) — OpenHTMLtoPDF logged INFO lines through java.util.logging to stderr, which Azure shows as "Error". New `PdfLogger` sends them to SLF4J; `logging.level.com.openhtmltopdf=WARN` in `application.properties`. No API change.

- **v0.2.23** (2026-12-06) — Fix: v0.2.22 failed at startup (`OfertaPdfService`: two constructors, none `@Autowired` → "No default constructor found"). Added `@Autowired` and `BeanKonstruktoretTest` (creates the multi-constructor beans through Spring).

- **v0.2.22** (2026-12-06) — Offer PDF. New `GET /public/oferta/{token}/pdf` (public, 10/min per IP) and `GET /ofertat/{id}/pdf` (M). `OfertaPdfService` renders XHTML → PDF with OpenHTMLtoPDF 1.2.4 (new Maven dependency, PDFBox 3) and embedded DejaVu Sans (`resources/fonts/`). "Shkarko PDF" button on the public page. New `OfertaFormat` helpers. No DB change. Tests: `OfertaPdfServiceTest` (PDF text via PDFBox, status variants, multi-page), `OfertaFormatTest`, path/rate-limit/tenant-filter cases.

- **v0.2.21** (2026-12-06) — Public offer link for clients without an account. **Run `sql/migrations/2026-12-06_ofertat_linku.sql` before deploying** (`dbo.oferta_linket` + `link_token`, `data_krijimit_linkut`, `data_shikimit` on every `ofertat`). New: `POST /ofertat/{id}/link` (M), public `GET /oferta/{token}` (HTML), `GET /public/oferta/{token}`, `POST /public/oferta/{token}/prano`, `/refuzo`. `TenantFilter` resolves the tenant from the token; `PublicRateLimitFilter` (30 GET / 5 POST per IP per minute); 409 via new `KonfliktException`. Notifications `oferta_pranuar` / `oferta_refuzuar` to all managers. `OfertaResponse` adds `linkUrl`, `dataShikimit` (additive). New config `app.public-base-url` (`PUBLIC_BASE_URL`). `deleteTenant` also deletes `dbo.oferta_linket` rows. Tests: `PublicOfertaServiceTest`, `TenantFilterPublicTest`, `PublicOfertaPathsTest`, `PublicRateLimitFilterTest`, link tests in `OfertaServiceTest`.

- **v0.2.20** (2026-12-06) — Offers get a project link, status and dates. **Run `sql/migrations/2026-12-06_ofertat_statusi_projekti.sql` (all schemas) before deploying**: adds `id_projektit` (nullable FK → `projekti`, `ON DELETE SET NULL`, not unique), `statusi` CHAR(1) default `d` (CK `d`/`s`/`a`/`r`/`e`), `data_skadimit`, `data_pranimit`, `data_anulimit`, `pershkrimi_anulimit`, and trigger `TR_ofertat_statusi_dates` (fills `data_pranimit` on `a`, `data_anulimit` on `r`). `Oferta` entity updated (trigger dates read back via `@Generated`). `POST /ofertat` accepts `idProjektit`, `dataSkadimit`, `statusi` (`d`/`s`); `PUT /ofertat/{id}` accepts `idProjektit`/`hiqProjektin`, `dataSkadimit`/`hiqDataSkadimit`. New: `GET /ofertat/{id}`, `GET /ofertat/projekti/{idProjektit}`, `PATCH /ofertat/{id}/statusi`. `OfertaResponse` adds project, status and date fields (additive). Linked project must belong to the offer's client. Template not re-exported yet.

- **v0.2.19** (2026-12-04) — Offers get `pershkrimi` (NVARCHAR(MAX), optional): `Oferta` entity, `POST /ofertat` and `PUT /ofertat/{id}` accept it (PUT: null = unchanged, `""` clears), `OfertaResponse` returns it (additive). `ofertat` (with `pershkrimi` and FKs to `menaxheri` / `klienti`) added to `db/TenantTemplate.sql` via the SSMS export, so new tenants get it. New migration `sql/migrations/2026-12-04_ofertat.sql` for existing tenants (table, `pershkrimi`, missing FKs). Added `OfertaServiceTest`.

- **v0.2.18** (2026-12-04) — Offers: new `Oferta` entity (`ofertat` table, must exist in each tenant schema), `OfertaRepository`, `OfertaService`, `OfertaController`. New endpoints (M): `POST /ofertat`, `GET /ofertat/klienti/{idKlientit}`, `PUT /ofertat/{id}` (can also change the client's phone). `SecurityConfig`: `/ofertat/**` → MENAXHER.

- **v0.2.17** (2026-12-03) — Cleanup, no API change. Removed unused code: the tenant token (`JwtUtil.generateTenantToken` / `validateTenantToken`) and the `extractTenantKey` / `extractType` / `extractCode` extractors, `TenantService.getSchemaName`, unused derived queries in the Menaxheri, Puntori, Projekti, Prezenca, ProjektiDetajet, ProjektiMateriali and project-join repositories, and unused imports.

- **v0.2.16** (2026-12-03) — `PrezencaResponse` adds `pagesaSot` (gross pay for the day, DB-computed `pagesa_sot`), so `GET /prezenca/puntori/{idPuntorit}` and `GET /prezenca` return it (additive).

- **v0.2.15** (2026-12-03) — Companies can no longer change tax rates: `PATCH /company/me` takes only `{tvshEnabled?, payrollEnabled?}` again. Removed the per-company rates (`NormatEKompaniseRepository`, migration `2026-12-03_companyauth_normat.sql`); calculations use only `dbo.tatimet`. **API change:** `GET /company/me` `tatimet` is now plain numbers `{tvsh, pensioniPuntori, pensioniPunedhenesi, tap: [...]}` (legal rates valid today, read-only).

- **v0.2.14** (2026-12-03) — Fix: `GET /company/me` returned 403. Unhandled exceptions were forwarded to `/error` without auth → 403; `/error` is now `permitAll`, so errors show as 500 with the real message. `/company/me` reads legal rates from `dbo.tatimet` via JDBC (app login) instead of the tenant connection, so it no longer needs the tenant's `GRANT SELECT ON dbo.tatimet`.

- **v0.2.13** (2026-12-03) — Per-company tax rates: new nullable `dbo.companyauth` columns `tvsh_perqindja`, `pensioni_puntori_perqindja`, `pensioni_punedhenesi_perqindja` (NULL = legal rate from `dbo.tatimet`); **run `sql/migrations/2026-12-03_companyauth_normat.sql` before deploying**. `GET /company/me` adds `tatimet` (rates used, legal rates, TAP brackets). `PATCH /company/me` accepts `tvshPerqindja`, `pensioniPuntoriPerqindja`, `pensioniPunedhenesiPerqindja` (0–100) and `rivendosNormat`. `TatimService` uses the company's own rate when set (new `NormatEKompaniseRepository`); TAP brackets stay legal-only.

- **v0.2.12** (2026-12-02) — New `CompanyController` (`/company/**`, `hasRole("COMPANY")`): `GET /company/me` (company profile), `PATCH /company/me` (update `tvshEnabled` and/or `payrollEnabled`), `PUT /company/password`. Docs: `payroll_enabled` DB default is 1, not 0.

- **v0.2.11** (2026-12-02) — Company refresh token (`type=COMPANY_REFRESH`, 30 days). `POST /auth/company/login` now also returns `companyRefreshToken` (additive). New `POST /auth/company/refresh` `{companyRefreshToken}` → `{companyToken, companyRefreshToken}`.

- **v0.2.10** (2026-12-02) — `POST /projekti/create` now sets `statusi=w` (waiting) by default instead of `e`; `dita_fillimit` is stamped when the project is later moved to `e`. (The DB column default is still `'e'`, unused by the app.)

- **v0.2.7** (2026-11-30) — Fix: `/puntori/dashboard` (and every tax lookup) failed with `Invalid column name 'data_krijimit'` where `dbo.tatimet` lacks that column. Removed the unused `data_krijimit` field from the `Tatim` entity.
- **v0.2.6** (2026-11-30) — `paga` (pay after pension/TAP) added to `/puntori/dashboard`.
- **v0.2.5** (2026-11-30) — Tax calculation: `TatimService` + `PagaKalkulator`, both respect `tvsh_enabled` / `payroll_enabled` (flag off = no rates read, no deductions / no VAT). New fields (additive): `paga` on `/prezenca/raporti-mujor`, `detajet.tvsh` on `GET /projekti/{id}`, `pasqyraTvsh` on `/menaxheri/dashboard`. Flag on without rates → `TatimetMungojneException` (500). Migration `sql/migrations/2026-11-30_tatimet_kosovo_rates.sql` (run before enabling a flag). Added `TatimServiceTest`.
- **v0.2.1 – v0.2.4** (2026-11-29) — `PUT /menaxheri/update` is now manager-only (added to the MENAXHER matcher and a role check in the controller; previously a worker token could update the manager with the same id). Removed the non-existent `/puntori/refresh` and `/puntori/logout` from the public matchers. Added `CLAUDE.md`. Tax groundwork: `tvsh_enabled` / `payroll_enabled` on `dbo.companyauth` (read into `TenantInfo` / `TenantContext`), new `dbo.tatimet` table with `Tatim` entity and `TatimRepository`, migration `sql/migrations/2026-11-29_tatimet.sql`. Added `TenantService.deleteTenant` (drops a whole tenant schema + its dbo rows). `registerTenant` now generates a unique random `tenant_key`. **API change:** `POST /auth/company/register` now creates a new tenant (no `X-Tenant-ID`, no `tenantKey` in the body) and returns the new `tenantKey`: SQL login in master + schema/user/grants (`db/TenantProvision.sql`) + tables (`db/TenantTemplate.sql`, generated from the SSMS export `sql/export/DBTemplate.sql` by `sql/tools/make_tenant_template.py`). `registerTenant` replaced by `registerCompany`; `deleteTenant` also drops the login. **API change:** `POST /menaxheri/register` now requires `ROLE_COMPANY` (was: open, only for `moler_test`): company tokens carry `tenantId`, `JwtAuthFilter` authenticates them as `ROLE_COMPANY` for their own tenant, `SecurityConfig` has `hasRole("COMPANY")`. Company tokens issued before this have no `tenantId`: log in again. Added `JwtAuthFilterCompanyTest`. Removed unused `TenantDetailsDTO`, the `tenants` JPA entity and the unused `ProjektiRepository.findProjektiWithDetailsById` (it read `dbo.` tables).

- **v0.1.28** (2026-11-28) — baseline for this document. Latest feature: `GET /prezenca/raporti-mujor` (monthly report) and `pagesa_sot` on attendance.
- **v0.1.25 – v0.1.27** (2026-11-28) — Requests (`/kerkesat`) feature added and reworked (worker sends to chosen manager); attendance detail fixes.
