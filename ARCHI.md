# Flowmatic — Architecture

Single architecture reference for the whole project. Each repository has its own README for setup.
Request and response schemas are described by the OpenAPI spec (Swagger UI, see the README).
How the app works, in one diagram: [docs/app-overview.mmd](docs/app-overview.mmd).

## Overview

Flowmatic is a B2B platform for travel agencies: upload a PDF quote from a receptive / DMC, extract structured
data with the Claude API, adjust it, and present a branded travel proposal to the client.

| Repository        | Content                                         | Port | Branch    |
| ----------------- | ----------------------------------------------- | ---- | --------- |
| `flowmatic-front` | React 19, Vite, MUI 7 (served by nginx in Docker) | 5173 | `dev`     |
| `flowmatic-back`  | Java 21, Spring Boot 3.5 REST API                | 8080 | `dev`     |
| `flowmatic-infra` | Docker Compose: PostgreSQL 16 + back + front (private) | -    | `develop` |
| `flowmatic_ai`    | Python / FastAPI service for future AI features  | 8000 | `dev`     |

```mermaid
flowchart LR
    Browser -->|static SPA| Front[flowmatic-front]
    Browser -->|"REST /api (JWT)"| Back[flowmatic-back]
    Back --> DB[(PostgreSQL)]
    Back --> Claude[Claude API]
    Back --> Cloudinary
    Back --> Unsplash
```

The browser calls the API directly (`VITE_API_URL`); CORS allows one configured front origin.
The AI service is not called by the backend yet and is not part of the Compose stack.

## Backend

Layers: `controller` → `service` → `repository`, with `dto`, `mapper` (MapStruct), `entity`, `security`,
`validation`, `exception` and `config` under `com.flowmatic.flowmatic_back`. Entities are never returned to clients.

### Authentication and roles

- `POST /api/auth/login` returns the raw JWT in `token`; clients send `Authorization: Bearer <token>`.
- The JWT subject is the user id. Roles are reloaded from the database on every request.
- Changing a password revokes that user's existing tokens.
- Roles: `ADMIN` (agency settings, employees), `EMPLOYEE` (quotes, extraction, image search, share links).
  The user who registers an agency gets both.
- Every query is scoped to the caller's agency.

### API

| Method and path | Access | Purpose |
| --------------- | ------ | ------- |
| `POST /api/auth/register`, `POST /api/auth/login` | public | Create an agency and its owner; log in |
| `GET /api/quotes?status&q&scope&page&size` | EMPLOYEE | Paginated list; `scope` = `mine` or `all` (default), `size` 1-50 |
| `GET /api/quotes/stats?scope` | EMPLOYEE | Counts by status, revenue of paid quotes per currency |
| `POST /api/quotes`, `GET/PUT/DELETE /api/quotes/{id}` | EMPLOYEE | Quote CRUD |
| `PATCH /api/quotes/{id}/status` | EMPLOYEE | Change status |
| `GET /api/quotes/{id}/history` | EMPLOYEE | Status change history |
| `GET/POST/DELETE /api/quotes/{id}/share-link` | EMPLOYEE | Read, create or revoke the public link |
| `GET /api/public/quotes/{token}` | public | Client-facing, read-only view of a shared quote |
| `POST /api/quotes/extract` | EMPLOYEE | PDF (10 MB max) → extracted data, nothing saved |
| `GET /api/images/search?query` | EMPLOYEE | Unsplash search |
| `POST /api/uploads/image` | authenticated | JPEG, PNG or WebP (5 MB max) → Cloudinary URL |
| `GET /api/agency` / `PUT /api/agency` | authenticated / ADMIN | Branding and terms |
| `GET/POST /api/users`, `PUT/DELETE /api/users/{id}` | ADMIN | Employees |
| `GET /actuator/health` | public | Status only |

Errors are `{status, error, message, timestamp}` with French messages.
Date-times are UTC instants (`...Z`); trip dates are plain `yyyy-MM-dd` dates.
Rate limits (HTTP 429) apply to register, login, extraction, image search, image upload and public share links.

### Quote lifecycle

```
PENDING → SENT | CANCELLED
SENT    → SIGNED | CANCELLED
SIGNED  → PAID | CANCELLED
PAID, CANCELLED are final
```

- Only `PENDING` and `SENT` quotes can be edited.
- A quote that was signed at least once (`signedAt`) is never deleted.
- Updates and status changes lock the quote row.
- Every creation and status change is recorded in the history.

### Share links

Available for `SENT`, `SIGNED` and `PAID` quotes. A link lasts 1 to 365 days (default 30), only one is active
per quote, only a hash of the token is stored, and the public response carries no internal ids, status or
client email. The front serves it at `/p/{token}`.

### PDF extraction

`PdfExtractionService` sends the PDF and `resources/prompts/extraction-prompt.txt` to the Claude API
(`claude-sonnet-5-6`, low effort). The front pre-fills the form; the quote is stored only when the user saves it.

## Data model

Tables are created by Hibernate (`ddl-auto=update`); there are no migration files yet.

```mermaid
erDiagram
    agencies ||--o{ users : has
    agencies ||--o{ quotes : owns
    users ||--o{ user_roles : has
    users |o--o{ quotes : creates
    quotes ||--o{ quote_days : has
    quotes ||--o{ quote_inclusions : has
    quotes ||--o{ payment_conditions : has
    quotes ||--o{ quote_supplements : has
    quotes ||--o{ quote_accommodations : has
    quotes ||--o{ quote_status_history : records
    quotes ||--o{ quote_share_links : "shared by"

    agencies {
        bigint id PK
        string name
        string logo_url
        string primary_color
        string secondary_color
        text terms_and_conditions
        timestamp created_at
        timestamp updated_at
    }
    users {
        bigint id PK
        bigint agency_id FK
        string email UK
        string password "BCrypt"
        string first_name
        string last_name
        int token_version
        timestamp created_at
        timestamp updated_at
    }
    user_roles {
        bigint user_id FK
        string role "ADMIN or EMPLOYEE"
    }
    quotes {
        bigint id PK
        bigint agency_id FK
        bigint created_by FK
        string reference_number UK
        string title
        string client_name
        string client_email
        int participant_count
        string destination
        text travel_wishes
        string cover_image_url
        date start_date
        date end_date
        decimal price_per_person
        string currency
        string status
        timestamp signed_at
        timestamp created_at
        timestamp updated_at
    }
    quote_days {
        bigint quote_id FK
        int day_number
        string date "free text"
        string title
        text summary
        string night_location
        text description
        string transport_duration
        string accommodation_name
        string accommodation_location
        string room_type
        string meals
        string included_in_day
    }
    quote_inclusions {
        bigint quote_id FK
        text description
        boolean included
    }
    payment_conditions {
        bigint quote_id FK
        string description
        decimal percentage
        string due_date_description
    }
    quote_supplements {
        bigint quote_id FK
        string description
        decimal price_per_person
        decimal total_price
        string currency
    }
    quote_accommodations {
        bigint quote_id FK
        string name
        string location
        string rating
        text description
        int display_order
    }
    quote_status_history {
        bigint quote_id FK
        string from_status
        string to_status
        bigint changed_by FK
        timestamp changed_at
    }
    quote_share_links {
        bigint quote_id FK
        string token_hash UK
        timestamp expires_at
        timestamp revoked_at
        bigint created_by FK
    }
```

## Frontend

`src/` is organised as `pages` (one per route), `components` (by feature), `routes`, `context` (auth),
`services` (one Axios instance in `api.js`), `hooks`, `utils` and `styles` (MUI theme).

- The JWT is kept in `localStorage`; a 401 logs the user out.
- Forms use React Hook Form and warn before unsaved changes are lost.
- The preview and the public page use the agency's colours; "Télécharger PDF" uses the browser print dialog.
