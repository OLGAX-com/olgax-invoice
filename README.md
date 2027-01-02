<h1 align="center">🧾 Olgax Invoice</h1>

<p align="center">
  Manage invoices, track payments and organize expenses across Admin and Client portals.
</p>

<p align="center">
  <img alt="Java 17+" src="https://img.shields.io/badge/Java-17%2B-E76F00?style=flat-square">
  <img alt="Spring Boot 3" src="https://img.shields.io/badge/Spring_Boot-3-387C2B?style=flat-square&amp;logo=springboot&amp;logoColor=white">
  <img alt="React" src="https://img.shields.io/badge/React-172B40?style=flat-square&amp;logo=react">
  <img alt="TypeScript" src="https://img.shields.io/badge/TypeScript-3178C6?style=flat-square&amp;logo=typescript&amp;logoColor=white">
  <img alt="MySQL 8" src="https://img.shields.io/badge/MySQL-8.0-00618A?style=flat-square&amp;logo=mysql&amp;logoColor=white">
  <img alt="Docker Compose" src="https://img.shields.io/badge/Docker_Compose-1769AA?style=flat-square&amp;logo=docker&amp;logoColor=white">
</p>

<p align="center">
  <a href="#quick-start">Quick start</a> ·
  <a href="#demo-accounts">Demo accounts</a> ·
  <a href="#local-development">Local development</a> ·
  <a href="#configuration">Configuration</a> ·
  <a href="#troubleshooting">Troubleshooting</a>
</p>

## Overview

Olgax Invoice helps organizations follow an invoice from billing through payment. Teams can review receipts, record expenses and use financial intelligence features alongside their day-to-day records.

| Area | What you can do |
| --- | --- |
| Billing | Manage invoices, payments and receipts for each organization. |
| Expenses | Track spending and keep uploaded receipts with your records. |
| Access | Use separate Admin and Client portals with role-based access. |
| Onboarding | Verify email addresses through Gmail SMTP and invite staff or clients. |
| Notifications | Keep track of billing activity with automated notifications. |

Registering an organization creates linked Admin and Client portal accounts. Invitations expire after **48 hours** and work once. Verification codes are delivered by email and stay out of API responses.

## Quick start

Choose **Docker Compose** to try the full application or **[local development](#local-development)** to run the frontend and backend independently. Run the PowerShell commands from the repository root unless a step specifies another directory.

### Run with Docker Compose

1. Start Docker Desktop with Docker Compose available.
2. Create a root `.env` file using the [configuration example](#configuration). Replace the placeholders with local values. For a demo, leave `DEMO_SEED_ENABLED=true`.
3. Build and start the stack.

```powershell
docker compose up --build
```

Open [http://localhost:3000](http://localhost:3000) and select a [demo account](#demo-accounts). Nginx serves the React application and forwards requests under `/api` to Spring Boot.

| Service | Docker Compose | Local development |
| --- | --- | --- |
| Web application | [localhost:3000](http://localhost:3000) | [localhost:5173](http://localhost:5173) |
| API base | [localhost:3000/api](http://localhost:3000/api) via Nginx | [localhost:8080/api](http://localhost:8080/api) |
| Backend host | [localhost:8080](http://localhost:8080) | [localhost:8080](http://localhost:8080) |

To stop the stack while keeping database and receipt volumes, open another terminal at the repository root and run the following command.

```powershell
docker compose down
```

<details>
<summary>Delete local Compose volumes and start fresh</summary>

**Data loss warning.** This removes the project's Compose-managed volumes, including the database and uploaded receipts stored there. Back up anything you need before continuing.

```powershell
docker compose down --volumes
```

</details>

## Demo accounts

On first startup, Flyway creates the schema. With `DEMO_SEED_ENABLED=true` and no existing organization, the application adds a demo organization, sample invoices, payments, expenses and notifications. Use the quick-fill buttons on the login screen or enter the credentials below.

| Portal | Email | Password |
| --- | --- | --- |
| Admin | `admin@olgax.com` | `Admin@123` |
| Client | `client@acme.com` | `Client@123` |

**Try both portals.** Sign in as Admin and open a sample invoice. Sign out, then sign in as Client to see which records are visible to that account.

> [!WARNING]
> Use these accounts only in local development. Before production, disable demo seeding, remove any existing demo accounts and set strong, unique values for `JWT_SECRET` and database passwords. Disabling seeding alone leaves existing records in place.

## Local development

Install Java 17 or later (tested with Java 21), Maven 3.8+, Node.js 20+, npm and MySQL 8.0. You can also run MySQL in Docker.

### 1. Prepare MySQL

If you already have a stopped container named `olgax-mysql`, start it first.

```powershell
docker start olgax-mysql
```

Connect to the target MySQL server and run this statement in a SQL client.

```sql
CREATE DATABASE IF NOT EXISTS olgax_invoice_db;
```

For a database previously managed by Hibernate, follow the [upgrade procedure](#upgrade-a-legacy-database) before starting the backend.

### 2. Start Spring Boot

Create the [root environment file](#configuration). In the first PowerShell terminal, load its values into the current process and start the API.

```powershell
Get-Content -LiteralPath .env -ErrorAction Stop | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=(.*)$') {
        [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2].Trim(), 'Process')
    }
}

Set-Location backend
mvn spring-boot:run
```

The loader accepts simple, unquoted `KEY=value` lines. Keep comments on separate lines. To override a value, set it after loading the file and before running Maven.

### 3. Start React and Vite

Open a second PowerShell terminal at the repository root.

```powershell
Set-Location frontend
$env:VITE_API_BASE_URL = "http://localhost:8080/api"
npm install
npm run dev
```

Open [http://localhost:5173](http://localhost:5173). Keep both terminals running while you work.

## Configuration

Create `.env` beside the `backend/` and `frontend/` directories. Keep it out of Git. This example uses the MySQL root account for local development. For an existing database, enter its current password.

```dotenv
SPRING_DATASOURCE_USERNAME=root
SPRING_DATASOURCE_PASSWORD=replace-with-local-db-password
MYSQL_ROOT_PASSWORD=replace-with-local-db-password

SPRING_MAIL_USERNAME=your-email@gmail.com
SPRING_MAIL_PASSWORD=replace-with-google-app-password
JWT_SECRET=replace-with-a-strong-random-secret

DEMO_SEED_ENABLED=true
PAYMENT_DEMO_CHECKOUT_ENABLED=false
DB_BASELINE_ON_MIGRATE=false
```

Keep the local JDBC URL out of a shared Compose configuration. Inside the backend container, MySQL must be reachable by its Compose service name.

| Variable | Default or example | Purpose |
| --- | --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://localhost:3306/olgax_invoice_db` | JDBC URL for local MySQL |
| `SPRING_DATASOURCE_USERNAME` | `root` | Application database user |
| `SPRING_DATASOURCE_PASSWORD` | Empty | Password for that database user |
| `MYSQL_ROOT_PASSWORD` | Set for Docker | Root password when initializing MySQL |
| `SPRING_MAIL_USERNAME` | Required for email | Gmail sender address |
| `SPRING_MAIL_PASSWORD` | Required for email | Google App Password for SMTP |
| `JWT_SECRET` | Development default | Signs authentication tokens |
| `AI_API_KEY` | Supply when needed | Enables financial intelligence features |
| `DEMO_SEED_ENABLED` | `true` | Adds sample records when no organization exists |
| `PAYMENT_DEMO_CHECKOUT_ENABLED` | `false` | Previews checkout without changing balances |
| `DB_BASELINE_ON_MIGRATE` | `false` | Baselines a reviewed legacy database on first migration |
| `VITE_API_BASE_URL` | `http://localhost:8080/api` | API base for the local Vite frontend |

Only put public settings in `VITE_*` variables. Keep mail credentials, API keys and signing secrets on the server.

## Architecture

```mermaid
flowchart TD
    A[Admin portal] --> UI[React and TypeScript]
    C[Client portal] --> UI
    UI -->|Docker| N[Nginx]
    N -->|/api| B[Spring Boot API]
    UI -->|Local development| B
    B -->|Spring Data JPA| DB[(MySQL 8)]
    B -->|Verification codes| M[Gmail SMTP]
    F[Flyway migrations] --> DB
```

| Layer | Technologies |
| --- | --- |
| Frontend | React, TypeScript, Vite |
| Backend | Java 17+, Spring Boot 3, Spring Security, JWT |
| Persistence | Spring Data JPA, MySQL 8.0, Flyway |
| Deployment | Docker, Docker Compose, Nginx |

## Upgrade a legacy database

Use this procedure for an existing Hibernate schema that predates Flyway.

1. Back up MySQL and rehearse the upgrade on a restored copy.
2. Confirm the schema matches the version 1 baseline and the migration user has schema and trigger privileges.
3. Check that legacy roles map to `ADMIN`, `MANAGER` and `CLIENT`.
4. Set `DB_BASELINE_ON_MIGRATE=true` for the first startup only. Flyway records version 1 as the baseline and applies later migrations.
5. Restore `DB_BASELINE_ON_MIGRATE=false` after migration succeeds. Compare organization counts, invoice numbers and balances with the backup.

## Troubleshooting

| Symptom | First check |
| --- | --- |
| Web page does not load | Use port 3000 for Compose or 5173 for Vite. Run `docker compose ps` to check containers. |
| API requests fail | Check the backend logs and API base URL. Restart Vite after changing its environment. |
| MySQL rejects the connection | Check the database name, host, user and password against the running MySQL instance. |
| Verification email does not arrive | Confirm the Gmail address and App Password, then check SMTP errors in the backend logs. |
| Demo login fails | Check whether an organization already existed when the application started. |

### Flyway checksum mismatch

If startup reports `Migration checksum mismatch for migration version 1`, compare the migration file with the version originally applied. If someone edited an applied migration, restore the original file and put new changes in a new migration.

<details>
<summary>Repair migration history after verifying the schema</summary>

Back up the database first. Use repair only when the existing schema already matches the intended migration and the checksum change is understood. Repair updates Flyway history without applying missing SQL changes.

With the Flyway Maven plugin configured and database credentials loaded in PowerShell, run from the repository root.

```powershell
Set-Location backend
$env:FLYWAY_URL = "jdbc:mysql://localhost:3306/olgax_invoice_db"
$env:FLYWAY_USER = $env:SPRING_DATASOURCE_USERNAME
$env:FLYWAY_PASSWORD = $env:SPRING_DATASOURCE_PASSWORD
mvn flyway:repair
```

Restart the backend and confirm validation succeeds.

</details>

<details>
<summary>Reset a disposable local database</summary>

**This permanently deletes all records in olgax_invoice_db.** Stop the backend and confirm that `olgax-mysql` is the intended local test container. Enter the MySQL root password when prompted.

```powershell
docker exec -it olgax-mysql mysql -u root -p -e "DROP DATABASE IF EXISTS olgax_invoice_db; CREATE DATABASE olgax_invoice_db;"
```

Restart Spring Boot to recreate the schema and optionally seed sample data.

</details>

---

[Back to quick start](#quick-start)
