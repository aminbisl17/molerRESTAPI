# Moler REST API

Backend service for **Moler**, a multi-tenant management platform for painting and renovation companies
(*moler* is Albanian for "painter").

Companies sign up as isolated tenants. Their **managers** run projects for **clients**, prepare price **offers**,
track material costs and pay workers. **Workers** check in their daily attendance, send requests to managers
and get in-app and push notifications. The main client is a mobile app built with Expo / React Native.

![Java](https://img.shields.io/badge/Java-25-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-6DB33F)
![SQL Server](https://img.shields.io/badge/SQL%20Server-Azure%20SQL-CC2927)
![Deploy](https://img.shields.io/badge/deploy-Azure%20Web%20App-0078D4)

---

## Table of contents

- [Features](#features)
- [Tech stack](#tech-stack)
- [Architecture](#architecture)
  - [Multi-tenancy](#multi-tenancy)
  - [Request pipeline](#request-pipeline)
  - [Authentication](#authentication)
- [Project structure](#project-structure)
- [Getting started](#getting-started)
- [Configuration](#configuration)
- [Database](#database)
- [API overview](#api-overview)
- [Domain glossary](#domain-glossary)
- [Testing](#testing)
- [Deployment](#deployment)
- [Known limitations](#known-limitations)

---

## Features

- **Self-service company onboarding.** One API call provisions a new tenant: its own SQL Server schema,
  database user and login, all tables, constraints and triggers.
- **Schema-per-tenant isolation.** Each company's data lives in its own schema. Hibernate switches schemas
  on each request and runs as a database user that only has rights on that schema.
- **Role-based access** for company accounts, managers and workers, using signed JWT access and refresh tokens.
- **Projects**: clients, assigned managers and workers, materials with the price locked when they are assigned,
  status lifecycle and priorities.
- **Attendance**: workers check in full or half days across one or more projects; managers verify,
  cancel or edit them. Daily pay is computed in the database.
- **Payroll and taxes**: VAT, employee and employer pension and progressive income tax (TAP), with legal
  rates kept in a central table and dated by validity period. Each company can turn these on or off.
- **Worker payments**: monthly salary payouts with a full history and a notification to the worker.
- **Price offers**: draft, sent, accepted, rejected and expired statuses, linked to clients and projects.
- **Public offer links**: clients without an account open a tokenized link to view an offer, download it
  as a **PDF**, and **accept or reject** it. The endpoint is rate-limited, sets strict security headers
  and is not indexed by search engines.
- **Reports and dashboards**: manager and worker dashboards, a monthly attendance and payroll report,
  and a financial report (revenue, VAT, labor and material costs) for completed projects.
- **Requests**: workers send requests to a manager, who approves or declines them.
- **Notifications**: stored in-app notifications plus **Expo push notifications**, sent asynchronously
  only after the transaction commits.
- **WhatsApp Cloud API webhook** (verification endpoint plus event intake; groundwork only).

## Tech stack

| Area | Technology |
|---|---|
| Language / runtime | Java 25 |
| Framework | Spring Boot 4.2.0 (Web MVC, Data JPA, Security, Validation, Actuator) |
| Persistence | Hibernate (schema-based multi-tenancy), Microsoft SQL Server / Azure SQL (`mssql-jdbc`) |
| Auth | Spring Security, JJWT 0.11.5 (HS256), BCrypt |
| PDF | OpenHTMLtoPDF 1.2.4 (PDFBox 3) with embedded DejaVu Sans fonts |
| Push | Expo Push API |
| Build | Maven (wrapper included), Lombok |
| CI/CD | GitHub Actions → Azure Web App |

## Architecture

### Multi-tenancy

```
                     ┌──────────────── dbo (shared) ────────────────┐
                     │ tenants · companyauth · companyauth_codes    │
                     │ tatimet (tax rates) · oferta_linket          │
                     └──────────────────────────────────────────────┘
   X-Tenant-ID ─►  tenant lookup ─► schema name
                     ┌──────────────┐  ┌──────────────┐  ┌──────────────┐
                     │ company_a_x7 │  │ company_b_k2 │  │     ...      │
                     │ projekti     │  │ projekti     │  │              │
                     │ puntori ...  │  │ puntori ...  │  │              │
                     └──────────────┘  └──────────────┘  └──────────────┘
```

- Every company is a row in `dbo.tenants` and owns a separate schema with the full set of business tables.
- The tenant is resolved on every request from the `X-Tenant-ID` header (or from the `Origin` domain).
  For public offer links the tenant comes from the link token instead.
- Hibernate's `TenantIdentifierResolver` returns the schema, and `SchemaMultiTenantConnectionProvider`
  runs `EXECUTE AS USER = '<schema>_user'` on each connection, so queries without a schema prefix go to
  that tenant's tables. Each tenant user only has rights on its own schema.
- New tenants are provisioned from SQL scripts in `src/main/resources/db/`:
  `TenantProvision.sql` (schema, user, grants), then `TenantTemplate.sql` (tables, generated),
  then `TenantPatches.sql` (idempotent changes made after the last template export).

### Request pipeline

```
PublicRateLimitFilter ─► TenantFilter ─► JwtAuthFilter ─► Spring Security ─► Controller ─► Service ─► Repository
 (public offer paths)    (resolve schema)  (validate JWT,     (URL/role rules)
                                            match tenant)
```

Services hold the business rules. Errors go through `GlobalExceptionHandler`, which turns validation errors,
not-found and conflict exceptions, and SQL Server constraint violations (codes 2627/2601/547) into
consistent JSON responses with messages in Albanian:

```json
{ "status": 400, "message": "..." }
```

### Authentication

| Token | Role | Lifetime | Used for |
|---|---|---|---|
| Access | `ROLE_MENAXHER` / `ROLE_PUNTOR` | 24 h | `Authorization: Bearer` on API calls |
| Refresh | same | 30 days | `POST /auth/refresh` |
| Company access | `ROLE_COMPANY` | 24 h | Company account endpoints, creating managers |
| Company refresh | `ROLE_COMPANY` | 30 days | `POST /auth/company/refresh` |

Every token carries a `tenantId`. If it does not match the tenant resolved for the request, the API returns `403`.

**Onboarding flow**

1. `POST /auth/company/register`: creates the company **and a new tenant**, and returns its `tenantKey`.
2. `POST /auth/company/login`: returns company tokens and the `tenantKey`.
3. `POST /menaxheri/register` (company token + `X-Tenant-ID`): creates the first managers.
4. Managers create workers. Managers log in with `POST /auth/menaxheri/login`, workers with `POST /puntori/login`.
5. Optional device enrollment: `POST /auth/company/enrollment/code`, then `/enrollment/verify` (6-digit code, valid 5 minutes).

## Project structure

```
molerRESTAPI/
├── .github/workflows/main_moleri.yml   # build + deploy to Azure on push to main
├── pom.xml
├── sql/
│   ├── export/DBTemplate.sql           # SSMS export of the tenant tables (input for the template tool)
│   ├── migrations/                     # hand-run, re-runnable migrations (YYYY-MM-DD_name.sql)
│   └── tools/
│       ├── make_tenant_template.py     # turns the SSMS export into db/TenantTemplate.sql
│       └── delete_tenant.sql           # removes one tenant by hand (SSMS)
└── src/
    ├── main/java/com/example/moler/
    │   ├── authentication/   # TenantFilter, JwtAuthFilter, JwtUtil
    │   ├── configuration/    # SecurityConfig, multi-tenancy wiring, async config
    │   ├── controller/       # REST controllers
    │   ├── service/          # business logic, tax calculation, PDF, push sender
    │   ├── repository/       # Spring Data JPA repositories
    │   ├── model/            # JPA entities
    │   ├── dto/              # request/response records, grouped by feature
    │   ├── exception/        # global error handling and custom exceptions
    │   └── publik/           # public offer link: paths, pages, rate limit, formatting
    ├── main/resources/
    │   ├── application.properties
    │   ├── db/               # TenantProvision / TenantTemplate / TenantPatches
    │   ├── fonts/            # DejaVu Sans (PDF)
    │   └── public-oferta/    # static HTML pages for public offer links
    └── test/java/...         # unit tests + Spring context test (no DB needed)
```

## Getting started

### Prerequisites

- **JDK 25**
- **SQL Server** or **Azure SQL Database**. The app's database login must be able to create logins in `master`
  (server admin, or a member of `loginmanager`) for tenant provisioning to work.
- Maven is optional: the project ships with the Maven wrapper.

### Database setup

The schema is managed **by hand**: Hibernate does not create or change tables (`ddl-auto=none`).

1. Create the shared `dbo` tables: `tenants`, `companyauth`, `companyauth_codes`, `tatimet`, `oferta_linket`.
2. Run the migrations in `sql/migrations/` in date order. They load the tax rates and set up the offer link
   registry and the indexes.
3. Tenant schemas are created by the API when a company registers (`POST /auth/company/register`).

### Run locally

```bash
# Linux / macOS
export SPRING_DATASOURCE_URL="jdbc:sqlserver://localhost:1433;databaseName=moler;encrypt=true;trustServerCertificate=true"
export SPRING_DATASOURCE_USERNAME="..."
export SPRING_DATASOURCE_PASSWORD="..."
./mvnw spring-boot:run
```

```powershell
# Windows (PowerShell)
$env:SPRING_DATASOURCE_URL = "jdbc:sqlserver://localhost:1433;databaseName=moler;encrypt=true;trustServerCertificate=true"
$env:SPRING_DATASOURCE_USERNAME = "..."
$env:SPRING_DATASOURCE_PASSWORD = "..."
.\mvnw.cmd spring-boot:run
```

The API listens on **http://localhost:8080**. Health check: `GET /actuator/health`.

### Build

```bash
./mvnw clean package        # produces target/moler-*.jar
java -jar target/moler-0.0.1-SNAPSHOT.jar
```

## Configuration

| Variable | Required | Purpose |
|---|---|---|
| `SPRING_DATASOURCE_URL` | yes | SQL Server JDBC URL |
| `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` | yes | Database credentials |
| `SECRET_KEY` | yes | HMAC key used to sign JWTs (HS256). Keep it secret and long. |
| `PUBLIC_BASE_URL` | no | Base URL for public offer links (`<base>/oferta/<token>`). Defaults to the host of the request. |
| `EXPO_ACCESS_TOKEN` | no | Needed only when Expo "Enhanced push security" is enabled |
| `WHATSAPP_VERIFY_TOKEN` | no | Verify token for the Meta WhatsApp webhook |

> Never commit real credentials. In production, set them as App Service application settings.

## Database

Each tenant schema contains:

| Table | Description |
|---|---|
| `menaxheri` | Managers |
| `puntori` | Workers (position, daily wage, active/inactive status) |
| `klienti` | Clients |
| `projekti`, `projekti_detajet` | Projects and their 1:1 details (area, price, dates, cancellation) |
| project ↔ manager / worker join tables | Who is assigned to each project |
| `materiali`, `projekti_materiali` | Material catalog and material use per project (price locked) |
| `Prezenca_Puntoreve`, `prezenca_puntoreve_detajet` | Daily attendance (one per worker per day) and the projects worked |
| `pagesat_puntoreve` | Monthly worker payments |
| `borxhet` | Worker debts |
| `ofertat` | Price offers (status, expiry, public link token) |
| `kerkesat` | Worker requests to managers |
| `njoftimet` | In-app notifications |
| `push_tokens` | Expo device tokens |

Shared tables in `dbo`: `tenants`, `companyauth`, `companyauth_codes`, `tatimet` (tax rates), `oferta_linket`.

Some columns are filled by the database (defaults, computed columns and triggers), for example creation
dates, `pagesa_sot` (daily pay), and offer and request decision dates. Java never writes these columns.

**Changing the tenant schema:** apply the change in the database. Then either re-export the template
(`py sql/tools/make_tenant_template.py sql/export/DBTemplate.sql`) or add an idempotent patch to
`db/TenantPatches.sql`. Also add a re-runnable migration in `sql/migrations/` for existing tenants.

## API overview

All endpoints except authentication and public links need `X-Tenant-ID` and a Bearer token.
**C** = company account, **M** = manager, **P** = worker.

| Area | Base path | Access | Highlights |
|---|---|---|---|
| Auth | `/auth` | public | Manager login, token refresh, company register/login/refresh/enrollment |
| Company | `/company` | C | Profile, VAT and payroll on/off, password change, current legal tax rates |
| Managers | `/menaxheri` | C / M | Register managers (C), profile, dashboard, financial report, manage workers |
| Workers | `/puntori` | P | Login, dashboard (days worked, gross and net pay this month), profile |
| Clients | `/klienti` | M | CRUD, client's projects |
| Projects | `/projekti` | M | Create (optionally from an accepted offer), list, details incl. VAT, update, form data |
| Attendance | `/prezenca` | P / M | Check in, verify, cancel, edit, delete, monthly and per-worker reports |
| Payments | `/pagesat` | M | Record, list, update, delete monthly worker payments |
| Debts | `/borxhet` | M | Record, list, update, delete worker debts |
| Offers | `/ofertat` | M | CRUD, status changes, PDF, generate public link |
| Public offers | `/oferta/{token}`, `/public/oferta/{token}` | public | View page, JSON, PDF, accept and reject |
| Requests | `/kerkesat` | P / M | Create, edit, cancel (P); approve and decline (M) |
| Notifications | `/njoftimet`, `/notifications/send` | P / M | Paged inbox, unread count, mark read, delete; manual push send (M) |
| Push tokens | `/push-token` | P / M | Register or remove an Expo device token |
| WhatsApp | `/webhooks/whatsapp` | public | Meta webhook verification and event intake |
| Health | `/actuator/health` | public | Liveness |

Status codes used: `200/201/202/204` success, `400` validation or constraint error, `403` wrong role or
tenant, `404` not found, `409` conflict (for example an offer already accepted), `429` rate limit
(public links), `500` server error. Each endpoint's request and response fields are described in
[`CLAUDE.md`](CLAUDE.md#5-api-endpoints).

### Example

```http
POST /auth/menaxheri/login
X-Tenant-ID: t1a2b3c4d5e6f7g8
Content-Type: application/json

{ "username": "manager1", "password": "********" }
```

```json
{ "accessToken": "eyJhbGciOi...", "refreshToken": "eyJhbGciOi..." }
```

## Domain glossary

The code, database columns and API fields use **Albanian** names.

| Albanian | English | Albanian | English |
|---|---|---|---|
| menaxheri | manager | puntori | worker |
| projekti | project | klienti | client |
| prezenca | attendance | kerkesa | request |
| njoftim | notification | materiali | material |
| oferta | offer / quote | pagesa | payment |
| rroga_ditore | daily wage | statusi | status |
| tatimet / TVSH / TAP | taxes / VAT / income tax | pozita | position |
| aprovo / refuzo | approve / decline | prano | accept |

**Status codes**

| Field | Values |
|---|---|
| Project `statusi` | `w` waiting · `e` in progress · `cm` completed · `c` cancelled |
| Attendance `statusi` | `nv` not verified · `v` verified · `c` cancelled |
| Attendance `lloji_orarit` | `f` full day · `h` half day |
| Offer `statusi` | `d` draft · `s` sent · `a` accepted · `r` rejected · `e` expired |
| Request `statusi` | `w` waiting · `a` approved · `d` declined |
| Worker `pozita` | `p` worker · `nm` assistant master · `m` master painter |
| Worker `statusi` | `a` active · `ja` inactive |

## Testing

```bash
./mvnw test
```

The tests need **no database**. They include unit tests for the services (tax calculation, offers, public
offers, payments, financial report, PDF generation), the filters (tenant resolution, JWT for company tokens,
rate limiting) and the public link path matching. `MolerApplicationTests` starts the full Spring context
with a fake datasource, so wiring errors are caught before a deploy.

> CI builds with `-DskipTests`, so run the tests locally before pushing.

## Deployment

Every push to `main` triggers `.github/workflows/main_moleri.yml`, which:

1. builds the JAR with Maven on JDK 25 (Microsoft build), and
2. deploys it to the **Azure Web App `moleri`** (Production) using OIDC login to Azure.

**Pushing to `main` deploys to production.** Database migrations are not run automatically: run any new
script in `sql/migrations/` against every tenant schema before you deploy code that depends on it.

Versioning: each release commit is tagged in the message as `vX.Y.Z` (for example `v0.2.41`). The full
history is in the changelog in [`CLAUDE.md`](CLAUDE.md#changelog).

## Known limitations

- `POST /auth/company/register` is public and creates a database schema and a server login on each call.
  There is no rate limit or invite check yet.
- The enrollment code is returned in the API response (development behavior). In production it should be
  sent by email or SMS.
- The rate limit on public offer links is kept in memory per instance, so scaling out multiplies it.
- The WhatsApp webhook does not verify `X-Hub-Signature-256` yet. Its payloads are only logged.
- Offers do not expire in the background. An offer becomes expired when its public link is opened after the
  expiry date.
- Trigger-set timestamps use the database server's time (UTC on Azure SQL), while the Java expiry checks use
  `Europe/Skopje`.

---

*Developer and AI-assistant notes (architecture details, business rules, gotchas and the changelog) are in
[`CLAUDE.md`](CLAUDE.md).*
