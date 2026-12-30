<h1 align="center">✈️ Flowmatic — Backend</h1>

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" />
  <img src="https://img.shields.io/badge/Spring_Boot-3.5-6DB33F?style=for-the-badge&logo=springboot&logoColor=white" />
  <img src="https://img.shields.io/badge/Spring_Security-JWT-6DB33F?style=for-the-badge&logo=springsecurity&logoColor=white" />
  <img src="https://img.shields.io/badge/PostgreSQL-316192?style=for-the-badge&logo=postgresql&logoColor=white" />
  <img src="https://img.shields.io/badge/Claude_API-Anthropic-D97706?style=for-the-badge&logo=anthropic&logoColor=white" />
</p>

<p align="center">
  🎬 <a href="https://youtu.be/2Y1YIsrA-W8"><strong>Watch the demo video</strong></a>
</p>

---

## 📖 About the Project

**Flowmatic** is a REST API for a B2B SaaS platform that helps travel agencies create, manage and send professional travel quotes. It handles multi-agency authentication, quote lifecycle management, AI-powered PDF extraction, and image upload.

The project was developed as a final bootcamp project following a professional workflow with **Spring Boot 3**, **Spring Security + JWT**, **layered architecture (Controller → Service → Repository)**, **MapStruct** for DTO mapping, and unit testing with **Mockito**.

The API is consumed by a React frontend ([flowmatic-front](https://github.com/Charlottedoulcet/flowmatic-front)). Architecture, API, data model and business rules are in [ARCHI.md](./ARCHI.md).

### 🎯 Project Goals

- Build a complete REST API with Spring Boot 3
- Implement multi-agency data isolation with `agency_id` filtering
- Secure endpoints with Spring Security + JWT and role-based access (ADMIN / EMPLOYEE)
- Integrate the Claude AI API (Anthropic) for PDF travel itinerary extraction
- Handle image uploads via Cloudinary
- Apply layered architecture with interfaces and MapStruct mappers
- Write unit tests with JUnit and Mockito

---

## ✨ Main Features

- 🔐 **JWT Authentication** — register, login, stateless token-based sessions
- 👥 **Role-based access control** — ADMIN and EMPLOYEE roles with protected endpoints
- 📝 **Quote CRUD** — create, list, update, delete and change status on travel quotes
- 🤖 **PDF extraction** — upload a PDF and extract structured quote data via the Claude AI API (Sonnet 5.6)
- 🔄 **Quote lifecycle** — status transitions with history (rules in [ARCHI.md](./ARCHI.md#quote-lifecycle))
- 🔎 **Search, filters, pagination and stats** on quotes
- 🔗 **Public share link** — read-only client view of a quote, revocable, with expiry
- ❤️ **Health check** — `/actuator/health`, and a request id on every log line
- 👤 **Employee management** — ADMIN can create and manage agency employees
- 🏢 **Agency settings** — logo (Cloudinary), brand colors, terms & conditions
- 🖼️ **Image search** — Unsplash integration for cover images
- ⚠️ **Global exception handling** — consistent error responses across all endpoints
- 🏗️ **Multi-agency isolation** — all data is scoped by `agency_id`

---

## 🛠️ Technologies

| Technology             | Use                                    |
| ---------------------- | -------------------------------------- |
| Java 21                | Primary language                       |
| Spring Boot 3.5        | Backend framework                      |
| Spring Security        | Authentication & authorization         |
| Spring Data JPA        | ORM with Hibernate                     |
| PostgreSQL             | Relational database                    |
| Maven                  | Dependency management and build        |
| Lombok                 | Boilerplate reduction                  |
| MapStruct 1.5          | Entity ↔ DTO mapping                   |
| java-jwt 4.5           | JWT token creation and validation      |
| Cloudinary             | Image upload and CDN                   |
| Claude API (Anthropic) | AI-powered PDF extraction (Sonnet 5.6) |
| springdoc-openapi      | OpenAPI spec and Swagger UI            |
| Mockito + JUnit        | Unit testing                           |
| spring-dotenv          | Environment variables from `.env`      |

---

## 🐳 Run everything with Docker (recommended)

The Docker Compose stack (Postgres + back + front) lives in the separate **`flowmatic-infra`** repository (private).
With access to it, clone it next to `flowmatic-back` and `flowmatic-front`, copy `.env.example` to `.env`, then:

```bash
docker compose up --build
```

Front: `http://localhost:5173` · API: `http://localhost:8080`. The manual setup below still works.

---

## 🚀 Installation & Setup

### Prerequisites

- **Java 21**
- **PostgreSQL** on `localhost:5432`
- A **Cloudinary** account, an **Anthropic API key** and an **Unsplash** access key

### Steps

```bash
git clone https://github.com/Charlottedoulcet/flowmatic-back.git
cd flowmatic-back
createdb flowmatic          # or: CREATE DATABASE flowmatic;
```

Create a `.env` file at the root (never commit it):

```env
DB_USERNAME=your_postgres_username
DB_PASSWORD=your_postgres_password
JWT_SECRET=a_random_secret_string_at_least_32_chars
JWT_EXPIRATION=86400000
CLOUDINARY_CLOUD_NAME=your_cloud_name
CLOUDINARY_API_KEY=your_api_key
CLOUDINARY_API_SECRET=your_api_secret
ANTHROPIC_API_KEY=your_anthropic_api_key
UNSPLASH_ACCESS_KEY=your_unsplash_access_key
# optional
CORS_ALLOWED_ORIGIN=http://localhost:5173
FORWARD_HEADERS_STRATEGY=none
SWAGGER_ENABLED=true
```

- `SWAGGER_ENABLED`: serves `/v3/api-docs` and `/swagger-ui.html`. `true` by default when run directly,
  `false` by default in Docker Compose.
- `FORWARD_HEADERS_STRATEGY`: keep `none`, unless the API is only reachable through a reverse proxy that
  overwrites `X-Forwarded-For` (then `native`).

```bash
./mvnw spring-boot:run
```

Tables are created on startup by Hibernate (`ddl-auto=update`). API at `http://localhost:8080`.

---

## 🎭 Demo data

Start the backend with `app.demo.enabled=true` to create a fictional agency with 12 quotes in every status:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments=--app.demo.enabled=true
```

Log in with `camille.demo@example.com` / `demo1234`. It is created once and existing data is left untouched.
Cover photos come from Unsplash. The password is public: **local use only**, never enable this on a deployed instance.

---

## 📚 API

Endpoints, authentication, quote lifecycle and data model: [ARCHI.md](./ARCHI.md).
Schemas and try-it-out: Swagger UI at `http://localhost:8080/swagger-ui.html`.

---

## ⚙️ CI

GitHub Actions (`.github/workflows/ci.yml`) runs on push and pull requests to `dev` and `main`:

- **test**: Java 21, a `postgres:16` service, fake env values, then `./mvnw -B verify`.
- **docker**: `docker build .` (no push).

Run the same locally (needs PostgreSQL on `localhost:5432` with a `flowmatic` database, and the `.env` variables exported):

```bash
./mvnw -B verify
docker build .
```

## 👩‍💻 Team

| Developer                   | GitHub                                                   | LinkedIn                                                        |
| --------------------------- | -------------------------------------------------------- | --------------------------------------------------------------- |
| **Marie-Charlotte Doulcet** | [@Charlottedoulcet](https://github.com/Charlottedoulcet) | [LinkedIn](https://www.linkedin.com/in/marie-charlottedoulcet/) |

> 💙 Project developed during the **FemCoders Bootcamp P8 — March 2026**

---

## 🌱 Possible Future Improvements

- 📧 **Email** — employee invitations, password reset, sending a quote to the client
- 👥 **Customer management** — a customer book per agency
- ✅ **Online acceptance** — let the client accept a shared quote
- 🤖 **AI service** — connect [flowmatic_ai](https://github.com/Charlottedoulcet/flowmatic_ai)
