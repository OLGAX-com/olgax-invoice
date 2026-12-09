# Olgax Invoice

Olgax Invoice is a full-stack invoicing, billing, payments, and financial intelligence application. The backend is Spring Boot 3 / Java 17 with MySQL; the frontend is React, TypeScript, and Vite.

## Run locally

Prerequisites: Java 17, Maven, Node.js 20+, npm, and a running MySQL 8 instance.

1. Create a database named `olgax_invoice_db` in MySQL.
2. Start the backend:

   ```powershell
   cd backend
   mvn spring-boot:run
   ```

   Configure `SPRING_MAIL_USERNAME` with a Gmail address and `SPRING_MAIL_PASSWORD` with its Google app password before starting the backend. Verification codes are sent through Gmail SMTP and are never returned by the API; registration and resend require valid SMTP credentials. The default local database connection is `jdbc:mysql://localhost:3306/olgax_invoice_db`, user `root`, with an empty password. Override it using `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` if needed.
3. In a second terminal, start the frontend:

   ```powershell
   cd frontend
   npm install
   npm run dev
   ```

   Open the Vite URL printed in the terminal (normally `http://localhost:5173`). The frontend sends API requests to `http://localhost:8080/api` by default. To use a different API origin, set `VITE_API_BASE_URL` before starting/building the frontend.

On an empty database, the backend seeds a demo organization and sample billing, payment, expense, notification, and portal records. Set `DEMO_SEED_ENABLED=false` to disable the seeder. Demo credentials are listed below.

## Run with Docker Compose

Install Docker Desktop or Docker Engine with the Compose plugin, then run from the repository root:

```powershell
docker compose up --build
```

Open [http://localhost:3000](http://localhost:3000). Nginx serves the single-page frontend and proxies `/api` requests to the backend. The backend is available at [http://localhost:8080](http://localhost:8080). MySQL data and uploaded receipt images persist in named Docker volumes.

Compose starts MySQL 8 and waits for its health check before starting the backend. Local demo defaults are provided for convenience. Set `SPRING_MAIL_USERNAME` and `SPRING_MAIL_PASSWORD` in the environment or a root `.env` file to enable email verification, and override `MYSQL_ROOT_PASSWORD`, `MYSQL_DATABASE`, `JWT_SECRET`, `PAYMENT_WEBHOOK_SECRET`, `AI_API_KEY`, and `DEMO_SEED_ENABLED` as appropriate.

To stop the stack:

```powershell
docker compose down
```

The named volumes are preserved. Removing them with `docker compose down --volumes` permanently deletes the local database and uploaded receipts.

## Demo accounts

The login screen has buttons to fill in these credentials:

| Role | Email | Password |
| --- | --- | --- |
| Admin | `admin@olgax.com` | `Admin@123` |
| Staff | `staff@olgax.com` | `Staff@123` |
| Client portal | `client@acme.com` | `Client@123` |

These are demo-only credentials and are seeded only when the database contains no organization. Never expose a demo instance publicly or reuse these credentials or development secrets in production. Disable demo seeding and configure strong secrets before any production deployment.

Choose the matching role on the sign-in screen. Accounts with the same email address are selected and authenticated independently by role, with separate passwords and profile details.