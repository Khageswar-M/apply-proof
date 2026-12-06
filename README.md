<div align="center">

<img src="https://github.com/Khageswar-M/apply-proof/blob/main/assets/images/ApplyProof-logo-compressed.png?raw=true" alt="ApplyProof logo" width="140"/>

# ApplyProof

### Track every application. Learn from every outcome.

A full-stack job application tracker that remembers **where** you applied, **when** you applied, and **which resume** you used, so you are never caught off guard when a recruiter calls.

<br/>

![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-61DAFB?style=for-the-badge&logo=react&logoColor=black)
![Kafka](https://img.shields.io/badge/Apache_Kafka-231F20?style=for-the-badge&logo=apachekafka&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white)
![GitHub Actions](https://img.shields.io/badge/CI%2FCD-GitHub_Actions-2088FF?style=for-the-badge&logo=githubactions&logoColor=white)

<br/>

[Why](#why-applyproof) |
[Features](#features) |
[Screenshots](#screenshots) |
[Architecture](#architecture) |
[Database](#database-design) |
[CI/CD](#cicd-pipeline) |
[Deployment](#deployment) |
[Roadmap](#roadmap)

</div>

---

## Why ApplyProof

You apply to dozens of companies across different job portals. Weeks later, a recruiter calls and asks, *"Thanks for applying, which role was that again?"*

You cannot remember the exact role, the date, the job board, or **which version of your resume** you sent.

A spreadsheet can store this, but maintaining rows and columns by hand gets tedious, and it will not tell you how consistent your job search has been. **ApplyProof** gives you one place to:

- **Record** every application (company, role, job board, resume name, date and time, notes)
- **Track** each application's status as it progresses
- **Search and filter** your history instantly
- **See** daily activity and trends in your job search
- **Compare** which resume version was linked to which outcome

---

## Features

| Feature | What it does |
|---|---|
| **Email OTP login** | Time-limited OTPs (5 minutes) stored in Redis and delivered through Brevo SMTP |
| **JWT-protected APIs** | Every user-specific operation is authenticated and authorized |
| **Application management** | Create, view, update, search and filter application records |
| **Status tracking** | Follow each application through its supported statuses |
| **Dashboard** | A quick snapshot of your job-search activity |
| **Daily analytics** | Per-day application counts and historical activity |
| **Event-driven stats** | Analytics update asynchronously through Kafka, so adding an application stays fast |
| **Rate limiting** | Redis-backed limits at the gateway protect sensitive and expensive endpoints |
| **Automated releases** | GitHub Actions, Docker Hub and AWS EC2 |

**Current limitation:** the web application is designed for desktop browsers and is not yet responsive on tablet or mobile screens. Responsive support is the first item on the [Roadmap](#roadmap).

**Out of scope (for now):** automatic job-application submission, resume parsing or scoring, and any claim that analytics can determine *why* a recruiter selected or rejected a candidate.

---

## Screenshots

The application has five main tabs.

<table>
  <tr>
    <td align="center" width="33%">
      <b>Dashboard</b><br/><br/>
      <img src="https://github.com/Khageswar-M/apply-proof/blob/main/assets/images/Screenshot%202026-12-06%20161648.png?raw=true" alt="ApplyProof Dashboard" width="100%"/><br/>
      <sub>Quick overview of your application activity</sub>
    </td>
    <td align="center" width="33%">
      <b>Applications</b><br/><br/>
      <img src="https://github.com/Khageswar-M/apply-proof/blob/main/assets/images/Screenshot%202026-12-06%20161658.png?raw=true" alt="ApplyProof Applications" width="100%"/><br/>
      <sub>Browse, search, filter and review every record</sub>
    </td>
    <td align="center" width="33%">
      <b>Add Application</b><br/><br/>
      <img src="https://github.com/Khageswar-M/apply-proof/blob/main/assets/images/Screenshot%202026-12-06%20161707.png?raw=true" alt="ApplyProof Add Application" width="100%"/><br/>
      <sub>Log company, role, job board, resume and date</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <b>Analytics</b><br/><br/>
      <img src="https://github.com/Khageswar-M/apply-proof/blob/main/assets/images/Screenshot%202026-12-06%20161717.png?raw=true" alt="ApplyProof Analytics" width="100%"/><br/>
      <sub>Daily counts and activity trends</sub>
    </td>
    <td align="center" width="33%">
      <b>Settings</b><br/><br/>
      <img src="https://github.com/Khageswar-M/apply-proof/blob/main/assets/images/Screenshot%202026-12-06%20161726.png?raw=true" alt="ApplyProof Settings" width="100%"/><br/>
      <sub>Account options and logout</sub>
    </td>
    <td width="33%"></td>
  </tr>
</table>

---

## Architecture

ApplyProof is a **microservices** backend (Java 21, Spring Boot 4) behind a single API Gateway, with a React frontend hosted on Vercel.

<p align="center">
  <img src="https://github.com/Khageswar-M/apply-proof/blob/main/assets/images/ApplyProof-System-Design-Diagram.svg?raw=true" alt="ApplyProof system design" width="100%"/>
</p>

### Services

| Service | Responsibility |
|---|---|
| **API Gateway** | Client-facing entry point built on Spring Cloud Gateway. Routes requests, validates JWTs, applies Redis-backed rate limiting. |
| **Auth Service** | Authentication, email OTP verification, JWT-related workflows. |
| **Application Service** | Owns job-application records and publishes analytics events. |
| **Analytics Service** | Consumes events and maintains aggregated daily statistics. |
| **Mail Service** | Isolates the email-provider integration (Brevo SMTP). |

Services are split by **business capability**, not just by code module, so analytics can evolve without touching application-management logic.

### Communication paths

| Mechanism | Used for |
|---|---|
| **REST** | React client to API Gateway, and the gateway's HTTP routing to backend services |
| **gRPC and Protocol Buffers** | Synchronous service-to-service calls with strongly typed `.proto` contracts |
| **Apache Kafka** | Asynchronous events (publish and subscribe) |

### Event-driven analytics

When you add an application, the Application Service publishes an event to the `analytic-apply-count-event` topic. The Analytics Service consumes it and updates the daily aggregate, so the request you made never waits on analytics.

```mermaid
sequenceDiagram
    autonumber
    actor U as User
    participant FE as React App
    participant GW as API Gateway
    participant APP as Application Service
    participant DB as MySQL
    participant K as Kafka
    participant AN as Analytics Service

    U->>FE: Add application
    FE->>GW: REST request + JWT
    GW->>APP: Route request
    APP->>DB: Validate and persist record
    APP-->>FE: Success response
    APP--)K: Publish analytic-apply-count-event
    K--)AN: Consume event
    AN->>DB: Update daily aggregate
```

### OTP email verification

```mermaid
sequenceDiagram
    autonumber
    actor U as User
    participant GW as API Gateway
    participant AU as Auth Service
    participant R as Redis (Upstash)
    participant M as Mail Service
    participant B as Brevo SMTP

    U->>GW: Submit email
    GW->>AU: Route request
    AU->>AU: Generate time-limited OTP
    AU->>R: Store OTP (TTL 300s)
    AU->>M: Request email delivery
    M->>B: Send OTP email
    B-->>U: OTP arrives in inbox
    U->>GW: Submit OTP
    GW->>AU: Route request
    AU->>R: Validate OTP and expiry
    AU-->>U: JWT for protected API access
```

### Rate limiting

Spring Cloud Gateway uses Redis-backed rate limiters. Configured values:

| Route category | Replenish rate | Burst capacity |
|---|---:|---:|
| General IP-based traffic | 20 | 40 |
| Application routes | 5 | 10 |
| Analytics routes | 3 | 6 |
| Mail routes | 1 | 3 |

> These are configuration values, not guaranteed requests-per-second figures. The effective rate depends on the limiter configuration, key resolver and time unit.

---

## Database Design

MySQL is the relational persistence layer (Aiven MySQL in production).

<p align="center">
  <img src="https://github.com/Khageswar-M/apply-proof/blob/main/assets/images/ApplyProof-DB-Diagram.png?raw=true" alt="ApplyProof database schema" width="90%"/>
</p>

| Table | Purpose |
|---|---|
| `users` | User account records for authentication and user management |
| `job_applications` | Company, job board, role, applied resume name, status, note, and application date and time |
| `daily_application_stats` | Aggregated daily application statistics for analytics and the dashboard |

---

## Tech Stack

| Layer | Technologies |
|---|---|
| **Backend** | Java 21, Spring Boot 4, Spring Cloud Gateway |
| **Architecture** | Microservices, event-driven (Kafka), domain-oriented service split |
| **Frontend** | React.js, Redux, Tailwind CSS, shadcn/ui |
| **APIs** | REST, gRPC, Protocol Buffers |
| **Messaging** | Apache Kafka (Aiven Kafka in production) |
| **Database** | MySQL (Aiven MySQL in production) |
| **Cache and temporary data** | Redis (Upstash in production) |
| **Email** | Brevo SMTP |
| **Containers** | Docker, Docker Compose |
| **CI/CD** | GitHub Actions, Docker Hub |
| **Hosting** | AWS EC2 t4g.small with Docker (backend), Vercel (frontend) |
| **Reverse proxy and HTTPS** | Caddy |

---

## CI/CD Pipeline

Every release flows through an automated GitHub Actions pipeline: build, test, package, push, deploy.

<p align="center">
  <img src="https://github.com/Khageswar-M/apply-proof/blob/main/assets/images/ApplyProof-CI-CD-flow.png?raw=true" alt="GitHub Actions CI/CD pipeline design" width="100%"/>
</p>

**Pipeline flow**

1. Push to the repository (or open a pull request)
2. GitHub Actions checks out the code and sets up Java and Maven
3. Maven builds the services and runs the configured tests
4. Docker images are built for the backend services
5. The workflow logs in to Docker Hub using **GitHub repository secrets**
6. Images are pushed to Docker Hub
7. The workflow connects to the EC2 host, which pulls the new images and restarts the containers
8. Health checks confirm the services started correctly

**Successful deployment run**

<p align="center">
  <img src="https://github.com/Khageswar-M/apply-proof/blob/main/assets/images/Screenshot%202026-12-06%20161136.png?raw=true" alt="Successful GitHub Actions deployment run" width="100%"/>
</p>

**Branching:** `develop` holds ongoing integration work; `main` holds production-ready code.

---

## Deployment

```text
 Browser --> Vercel (React)
    |
    +--HTTPS--> Caddy --> API Gateway --> Auth | Application | Analytics | Mail
                (AWS EC2 t4g.small, Docker)        |
                                                   +-- Aiven MySQL
                                                   +-- Aiven Kafka
                                                   +-- Upstash Redis
                                                   +-- Brevo SMTP
```

| Component | Where it runs |
|---|---|
| **Frontend** | Vercel. Pushes to `main` trigger production builds; other branches can create preview deployments. |
| **Backend services** | Docker containers on an AWS EC2 `t4g.small` instance with Docker installed, pulled from Docker Hub |
| **Reverse proxy** | Caddy: automatic HTTPS, TLS termination, forwards to the API Gateway |
| **Database, Kafka, Redis** | Managed: Aiven MySQL, Aiven Kafka, Upstash Redis |
| **Email** | Brevo SMTP |

Internal service ports stay on the Docker network. Only the intended public entry point is exposed.

---

## Security

- JWT-based authentication for protected API access
- Authorization checks before returning or modifying user-specific data
- OTPs stored temporarily in Redis with an expiry (300 seconds)
- Strict rate limits on OTP and other sensitive endpoints
- Database, Kafka, Redis, SMTP and JWT secrets kept outside source control
- GitHub repository secrets for CI/CD credentials
- HTTPS for all public traffic
- EC2 security groups limited to required ports; internal service ports not exposed
- No OTPs, tokens or passwords in logs

---

## Testing

- **Unit tests** are implemented, using a centralized testing module that runs tests across the backend services. It is a test component only, not a deployed runtime service.
- Integration, API, Kafka and gRPC, end-to-end, load and security tests are planned (see the [Roadmap](#roadmap)).

---

## Getting Started (Local Development)

```bash
# 1. Clone the repository
git clone https://github.com/Khageswar-M/apply-proof.git
cd apply-proof

# 2. Configure environment variables
#    (MySQL, Kafka, Redis, JWT secret, Brevo SMTP credentials)

# 3. Start the backend with Docker Compose
cd backend
docker compose up --build

# 4. Start the frontend
cd ../webApp
npm install
npm run dev
```

> Development can run MySQL, Kafka and Redis locally. Production uses Aiven and Upstash through environment variables. Never commit real secrets.

---

## Maintenance and Monitoring

<details>
<summary><b>Current approach (click to expand)</b></summary>

<br/>

- **Health and operations:** Spring Boot Actuator exposes health and operational information through secured endpoints
- **Logs:** Spring application logs and Docker container logs are used for troubleshooting startup failures, request errors and runtime problems
- **Infrastructure:** The EC2 host and containers are inspected through AWS and Docker tooling
- **Aiven MySQL and Kafka:** review connectivity, resource usage, backups and retention, topic configuration, partitions, consumer behavior
- **Upstash Redis:** review usage, connectivity, command activity, TTL behavior and rate-limit configuration

Centralized metrics and log aggregation (Prometheus, Grafana, Loki) are planned improvements, not part of the current setup.

</details>

---

## Engineering Highlights

| Area | Consideration |
|---|---|
| **Distributed services** | Clear service responsibilities and handling of communication failures |
| **Async analytics** | Event delivery, consumer failures, retries and duplicate events |
| **Authentication** | OTP expiry, JWT validation, secure access to user data |
| **Rate limiting** | Redis-backed limits without blocking legitimate users |
| **External infrastructure** | Secure connections to Aiven, Upstash and Brevo |
| **Container deployment** | Separate development and production configuration |
| **Cloud limits** | Running multiple containers within the CPU and memory capacity of a single EC2 t4g.small instance |
| **CI/CD** | Only successfully built and tested images get released |

---

## SDLC at a Glance

This project is documented using the phases of the Software Development Life Cycle. It was built **iteratively**, and the phases below organize the work logically rather than imply a strict Waterfall process.

| Phase | What happened in ApplyProof |
|---|---|
| **Planning** | Defined the problem (forgotten applications and resume versions), goals, target users and scope |
| **Analysis** | Identified business requirements, three data areas and five service boundaries |
| **Design** | Microservices, API Gateway, event-driven analytics, REST/gRPC/Kafka split, ER design, UI design |
| **Implementation** | Spring Boot services, React frontend, Kafka producer/consumer, Redis, MySQL, JWT and OTP, Docker |
| **Testing** | Unit testing via a centralized module |
| **Deployment** | GitHub Actions, Docker Hub and AWS EC2 with Caddy; frontend on Vercel |
| **Maintenance** | Actuator health checks, Docker logs, managed-service reviews |

<details>
<summary><b>Functional requirements</b></summary>

<br/>

| ID | Requirement | Description |
|---|---|---|
| FR-01 | User authentication | Access the app through the supported authentication flow |
| FR-02 | Email OTP verification | Send a verification OTP through the email service |
| FR-03 | Authorization | Restrict protected operations to authenticated users and their own data |
| FR-04 | Job application management | Create, view and update application records |
| FR-05 | Application details | Company, role, job board, resume name, notes, status, application date and time |
| FR-06 | Status tracking | Track progress using the supported statuses |
| FR-07 | Search and filtering | Search and filter application records |
| FR-08 | Dashboard | Summary of application activity |
| FR-09 | Analytics | Statistics including daily activity |
| FR-10 | Event-driven analytics | Publish and process application events asynchronously |
| FR-11 | Email notification | Deliver verification emails through Brevo SMTP |
| FR-12 | API request management | Gateway routing, security and rate limiting |
| FR-13 | Settings and logout | Access settings and log out |

</details>

<details>
<summary><b>Non-functional requirements</b></summary>

<br/>

| Category | Requirement |
|---|---|
| Security | Authentication, authorization, HTTPS, rate limits, secrets outside source control |
| Performance | Responsive APIs, with caching or async processing where appropriate |
| Scalability | Independently deployable services that can be scaled when infrastructure permits |
| Reliability | Failures and external dependency errors are never silently treated as success |
| Data consistency | Analytics updated through event processing with retry and duplicate safeguards |
| Availability | Managed infrastructure and recoverable deployments (no availability target claimed unless measured) |
| Maintainability | Separated responsibilities, environment-variable configuration, organized workflows |
| Portability | Docker images with environment-specific configuration |
| Usability | Clear navigation, understandable statuses, accessible screens |
| Observability | Health information and logs today; metrics and log aggregation planned |

</details>

---

## Roadmap

These are planned improvements and are **not** implemented yet.

**Next up**
- [ ] **Responsive design:** the application currently targets desktop only; make every screen usable on tablet and mobile
- [ ] **Spring AI job search:** use Spring AI to find specific jobs by running a simple browser search with the exact keywords entered by the user
- [ ] **Cloudflare security check:** add a Cloudflare check to strengthen protection of the application
- [ ] **UI improvements with GSAP:** smoother animations and transitions across the interface

**Observability**
- [ ] Prometheus metrics, Grafana dashboards, Loki log aggregation
- [ ] Correlation IDs for tracing requests across services
- [ ] Kafka consumer lag and event-processing latency monitoring

**Reliability**
- [ ] Explicit retry policies for transient Kafka consumer failures
- [ ] Dead-letter topics for repeatedly failing events
- [ ] Idempotent analytics event handling to prevent duplicate counts
- [ ] Outbox pattern if reliable DB-and-Kafka publication becomes a requirement

**Testing**
- [ ] Integration and API tests
- [ ] Testcontainers-based infrastructure tests
- [ ] Kafka and gRPC communication tests
- [ ] End-to-end, load and security tests

**Product**
- [ ] Configurable date ranges and richer analytics
- [ ] Better resume-version comparison and outcome reporting
- [ ] Export application records
- [ ] Reminders and notification preferences
- [ ] Account and profile management

**Scalability**
- [ ] Scale services independently as demand grows
- [ ] Review database indexes and query performance
- [ ] Tune Kafka partitions and consumer concurrency from measured throughput
- [ ] Automated rollback and infrastructure-as-code

---

## Conclusion

ApplyProof solves a practical problem: keeping a reliable record of submitted applications and understanding your job-search activity over time. It combines a React frontend with Java 21 and Spring Boot microservices, MySQL for persistence, Redis for OTPs and rate limiting, Kafka for asynchronous analytics, and gRPC for synchronous service calls, all shipped through Docker, GitHub Actions and AWS EC2, with the frontend on Vercel.

It demonstrates microservices, event-driven communication, containerization, CI/CD and cloud deployment in a real project.

---

<div align="center">

### Built by Khageswar

[![GitHub](https://img.shields.io/badge/GitHub-Khageswar--M-181717?style=for-the-badge&logo=github&logoColor=white)](https://github.com/Khageswar-M)
[![LinkedIn](https://img.shields.io/badge/LinkedIn-Connect-0A66C2?style=for-the-badge&logo=linkedin&logoColor=white)](https://www.linkedin.com/in/khageswar-maharana-802a02349/)

If ApplyProof helped you stay organized, consider giving the repository a star.

</div>
