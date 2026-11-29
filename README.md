![OLGAX Invoice Banner](https://capsule-render.vercel.app/api?type=venom&color=0:0F172A,50:2563EB,100:06B6D4&height=220&section=header&text=OLGAX%20INVOICE&fontSize=55&fontColor=FFFFFF&animation=fadeIn&fontAlignY=40&desc=Intelligent%20Invoicing%20%7C%20Billing%20%7C%20Payments&descSize=17&descAlignY=60)

<div align="center">

# OLGAX Invoice

### Smart Invoicing. Secure Payments. Intelligent Finance.

[![Project](https://img.shields.io/badge/Project-Level%202-2563EB?style=for-the-badge)](https://github.com/OLGAX-com/olgax-invoice)
[![Team](https://img.shields.io/badge/Team-LogiCore-06B6D4?style=for-the-badge)](https://github.com/OLGAX-com)
[![University](https://img.shields.io/badge/University-Moratuwa-7C3AED?style=for-the-badge)](https://uom.lk/)
[![Status](https://img.shields.io/badge/Status-Development-orange?style=for-the-badge)](https://github.com/OLGAX-com/olgax-invoice)

<br/>

<img src="https://readme-typing-svg.demolab.com?font=Fira+Code&weight=600&size=20&duration=3000&pause=1000&color=06B6D4&center=true&vCenter=true&width=700&lines=Smart+Invoice+Management;Risk-Based+Authentication;AI-Powered+Financial+Insights;Intelligent+Payments+%26+Expenses" alt="Typing SVG" />

<br/>

**An Open-Source, Self-Hostable Financial Management Platform for SMEs and Freelancers.**

[Features](#-key-features) • [Architecture](#-system-architecture) • [Modules](#-project-modules) • [Installation](#-getting-started) • [Team](#-team-logicore)

</div>

---

## 🌟 About the Project

**OLGAX Invoice** is a full-stack invoicing, billing, and intelligent payments management platform developed as part of the Level 2 undergraduate project at the **Faculty of Information Technology, University of Moratuwa, Sri Lanka**.

Assigned by **OLGAX – Open Launchpad for Growth and Execution**, the project aims to provide small and medium-sized businesses (SMEs), freelancers, and independent entrepreneurs with an affordable, secure, and intelligent financial management solution.

Unlike conventional invoicing systems that rely heavily on manual data entry and static financial reports, OLGAX Invoice integrates:

- 🔐 Risk-based and biometric-backed authentication
- 🧾 Smart quotation and invoice management
- 💰 Intelligent pricing and discount recommendations
- 📸 OCR-based receipt and expense capture
- 💳 Intelligent payment matching and anomaly detection
- 🤖 AI-assisted financial insights and forecasting
- 📊 Interactive financial reporting and analytics
- 🌐 Secure client portal and notifications

Our goal is to reduce manual bookkeeping, strengthen financial data security, and help business owners make better financial decisions.

## 🎯 Project Vision

> Building an intelligent, secure, and self-hostable financial management ecosystem that makes professional invoicing and financial intelligence accessible to every growing business.

## ✨ Key Features

<table>
<tr>
<td width="50%">

### 🔐 Adaptive Security
- JWT authentication
- Facial recognition verification
- Risk-based login assessment
- Step-up authentication
- Role-based access control
- Security audit dashboard

</td>
<td width="50%">

### 🧾 Smart Invoicing
- Client management
- Quotation and invoice generation
- Multi-mode discount engine
- Duplicate invoice detection
- Smart invoice validation
- Professional PDF generation

</td>
</tr>
<tr>
<td width="50%">

### 💳 Intelligent Payments
- Payment tracking
- Partial payments and refunds
- OCR receipt processing
- Smart expense categorization
- Automatic payment matching
- Payment anomaly detection

</td>
<td width="50%">

### 🤖 AI Financial Intelligence
- AI-generated financial insights
- Cash-flow forecasting
- Business anomaly detection
- Revenue and expense analytics
- Smart payment reminders
- AI-assisted client portal

</td>
</tr>
</table>

---

## 🏗️ System Architecture

OLGAX Invoice follows a three-layer architecture that separates the presentation layer, business logic, and data persistence.

```mermaid
flowchart TD
    A["👤 Business Owner / Client"] --> B["⚛️ React + TypeScript Frontend"]
    B --> C["🔗 REST API"]
    C --> D["☕ Spring Boot Backend"]
    D --> E[("🗄️ MySQL Database")]
    D --> F["🔐 Authentication & Risk Engine"]
    D --> G["🧾 Invoice & Pricing Engine"]
    D --> H["💳 Payment & Expense Engine"]
    D --> I["🤖 AI Financial Intelligence"]
    F --> E
    G --> E
    H --> E
    I --> E
    style A fill:#172554,color:#fff,stroke:#3B82F6
    style B fill:#1D4ED8,color:#fff,stroke:#60A5FA
    style C fill:#0E7490,color:#fff,stroke:#22D3EE
    style D fill:#166534,color:#fff,stroke:#4ADE80
    style E fill:#7C2D12,color:#fff,stroke:#FB923C
```

### Technology Stack

<div align="center">

| Layer | Technologies |
|---|---|
| Frontend | React.js, TypeScript, Vite |
| UI & Styling | Tailwind CSS, shadcn/ui |
| Backend | Java, Spring Boot |
| API | REST API, Swagger / OpenAPI |
| Database | MySQL |
| ORM | Spring Data JPA / Hibernate |
| Authentication | JWT, Facial Recognition |
| Document Processing | OCR / Tesseract |
| AI & Analytics | Statistical / ML Forecasting |
| Deployment | Docker |
| Version Control | Git & GitHub |

</div>

---

## 🚀 Project Modules

The project is divided into four major modules, each addressing a specific financial management challenge.

### 01. 🔐 Security & Organization Management

**Responsible Member:** Ismath H

**Core Question:** Is this user or action trustworthy?

This module provides secure authentication, organization management, adaptive risk assessment, and security monitoring.

**Key Capabilities:**
- Secure registration and login using JWT.
- Risk-based authentication using device, location, and time signals.
- Facial-recognition-backed verification for suspicious login attempts.
- Step-up verification for sensitive financial operations.
- Role-based access control and organization isolation.
- Security audit logs and administrator dashboard.
- Email alerts for suspicious login activity.

### 02. 🧾 Smart Client, Quotation, Invoice & Pricing Management

**Responsible Member:** Dilshan WGA

**Core Question:** Is this invoice or price valid and sensible?

This module simplifies customer management, quotations, invoice creation, and intelligent pricing.

**Key Capabilities:**
- Smart client management.
- Quotation and invoice creation.
- Multi-mode discount engine.
- Rule-based pricing recommendations.
- Duplicate invoice detection.
- Automatic invoice validation.
- Professional PDF invoice generation.
- QR codes and payment links.

### 03. 💳 Intelligent Payment & Expense Management

**Responsible Member:** Jahan NS

**Core Question:** Is this expense or payment correctly captured and matched?

This module improves payment processing and expense management through OCR and intelligent transaction analysis.

**Key Capabilities:**
- Payment tracking and history.
- Partial payments and refunds.
- Stripe and PayPal sandbox integration.
- OCR-based receipt and bill capture.
- Smart expense categorization.
- OCR confidence scoring.
- Automatic payment matching.
- Payment anomaly detection.

### 04. 🤖 AI Financial Intelligence, Reporting & Smart Client Portal

**Responsible Member:** Shifka MF

**Core Question:** What is happening in the business, and what may happen next?

This module transforms financial records into meaningful business insights.

**Key Capabilities:**
- AI-generated financial insights.
- Cash-flow forecasting.
- Revenue and expense analytics.
- Business anomaly detection.
- Behaviour-aware payment reminders.
- Financial, tax-summary, and aging reports.
- CSV report exports.
- Secure smart client portal.
- AI-assisted client query assistant.
- Notification centre.

---

## 📂 Repository Structure

```text
olgax-invoice/
│
├── module01-backend/
│   └── Security & Organization Backend
│
├── module01-frontend/
│   └── Security & Organization Frontend
│
├── module02-backend/
│   └── Invoice & Pricing Backend
│
├── module02-frontend/
│   └── Invoice & Pricing Frontend
│
├── module03-backend/
│   └── Payment & Expense Backend
│
├── module03-frontend/
│   └── Payment & Expense Frontend
│
├── module04-backend/
│   └── Financial Intelligence Backend
│
├── module04-frontend/
│   └── Financial Intelligence Frontend
│
├── README.md
└── LICENSE
```

*Note: The folder structure above represents the planned modular organization. Adjust it to match the actual repository as development progresses.*

---

## ⚙️ Getting Started

Follow these instructions to set up the development environment.

### Prerequisites

Make sure you have installed:

- Node.js and npm
- Java 17 or later
- MySQL
- Git
- Docker (optional)

### 1. Clone the Repository

```bash
git clone https://github.com/OLGAX-com/olgax-invoice.git
cd olgax-invoice
```

### 2. Configure the Database

Start MySQL and create the project database.

```sql
CREATE DATABASE olgax_invoice;
```

Configure the database connection in the backend environment variables or application configuration.

### 3. Configure Environment Variables

Create the required environment configuration for each backend module.

Example:

```env
DB_URL=jdbc:mysql://localhost:3306/olgax_invoice
DB_USERNAME=your_username
DB_PASSWORD=your_password

JWT_SECRET=your_secure_jwt_secret
```

For email, face verification, and other integrations, configure the corresponding credentials securely.

**Never commit real secrets, passwords, API keys, or private credentials to GitHub.**

### 4. Run the Frontend

Navigate to the frontend module you want to run.

```bash
cd module01-frontend
npm install
npm run dev
```

### 5. Run the Backend

Navigate to the backend module.

```bash
cd module01-backend
```

For Windows:

```powershell
.\gradlew.bat bootRun
```

For Linux / macOS:

```bash
./gradlew bootRun
```

Repeat the setup for other modules when their implementations are available.

---

## 🧪 Testing & Quality Assurance

The project uses module-based testing to evaluate functionality, security, and performance.

| Testing Area | Purpose |
|---|---|
| Unit Testing | Validate individual components and services |
| API Testing | Verify REST API endpoints |
| Integration Testing | Verify communication between modules |
| Security Testing | Evaluate authentication and authorization |
| Database Testing | Validate data consistency |
| UI Testing | Evaluate usability and interface behaviour |

---

## 🔒 Security

Security is a fundamental part of OLGAX Invoice.

The proposed security approach includes:

- Risk-aware authentication.
- JWT-based session management.
- Facial verification for high-risk actions.
- Organization-level data isolation.
- Role-based permissions.
- Secure handling of financial records.
- Audit logging and suspicious activity alerts.
- Environment-based secret management.

---

## 👥 Team LogiCore

**Group 18 – Information Technology**

Faculty of Information Technology  
University of Moratuwa, Sri Lanka

<table>
<tr>
<th>Member</th>
<th>Name</th>
<th>Responsibility</th>
</tr>
<tr>
<td>01</td>
<td><b>Ismath H</b></td>
<td>Security & Organization Management</td>
</tr>
<tr>
<td>02</td>
<td><b>Dilshan WGA</b></td>
<td>Invoice & Pricing Management</td>
</tr>
<tr>
<td>03</td>
<td><b>Jahan NS</b></td>
<td>Payment & Expense Management</td>
</tr>
<tr>
<td>04</td>
<td><b>Shifka MF</b></td>
<td>AI Financial Intelligence & Client Portal</td>
</tr>
</table>

**Project Supervisor:** Ms. M N Chandimali

---

## 🗺️ Development Roadmap

```mermaid
flowchart LR
    A["📋 Requirements"] --> B["🎨 System Design"]
    B --> C["🔐 Module 01"]
    B --> D["🧾 Module 02"]
    B --> E["💳 Module 03"]
    B --> F["🤖 Module 04"]
    C --> G["🔗 Integration"]
    D --> G
    E --> G
    F --> G
    G --> H["🧪 Testing"]
    H --> I["🚀 Final Release"]
```

| Phase | Activity |
|---|---|
| 01 | Domain study and requirements gathering |
| 02 | Research on security, OCR, and forecasting |
| 03 | System architecture and database design |
| 04 | Development of four project modules |
| 05 | Integration testing |
| 06 | Evaluation and bug fixing |
| 07 | Final documentation and presentation |

---

## 🤝 Contributing

We welcome contributions, suggestions, and improvements that help make OLGAX Invoice better.

1. Fork the repository or obtain the required organization access.
2. Create a feature branch.
3. Implement your changes.
4. Test your implementation.
5. Submit a Pull Request for review.

Please follow the team's branch naming conventions and code quality standards.

---

## 📜 License

See the [LICENSE](LICENSE) file for the project's licensing terms.

---

<div align="center">

### 🌐 Built for Smarter Business Management

**OLGAX Invoice – Where Security Meets Financial Intelligence.**

<br/>

<img src="https://capsule-render.vercel.app/api?type=waving&color=0:0F172A,50:2563EB,100:06B6D4&height=120&section=footer" width="100%" />

<sub>Developed with ❤️ by Team LogiCore | University of Moratuwa | 2026</sub>

</div>

