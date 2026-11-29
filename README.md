# StageFlow – Microservices-Based Event Ticketing & Capacity Management System

StageFlow is a distributed, full-stack event management and ticket reservation platform engineered with Spring Boot microservices, Spring Cloud Netflix Eureka, Spring Cloud Gateway, and a React single-page application. The platform provides end-to-end event capacity tracking, atomic seat holding with pessimistic database locking, automated hold expiration, role-based access control, and centralized gateway routing.

---

## 1. System Architecture

```text
                  React Frontend (:5173)
                            │
                            ▼ (HTTP / JWT Bearer)
                   API Gateway (:8080)
                            │
                            ▼ (Lookup via Eureka)
                   Eureka Server (:8761)
                            │
         ┌──────────────────┼──────────────────┐
         ▼                  ▼                  ▼
    User Service      Event Service      Booking Service
       (:8081)            (:8082)            (:8083)
         │                  ▲                  │
         │                  │── OpenFeign ─────┘ (reserve / release capacity)
         │                  │
         └──────── PostgreSQL (stageflow_db) ──┘
```

### Architecture Highlights
- **Single Public Entry Point**: The React frontend talks exclusively to **API Gateway** on port `8080`. Frontend clients never call individual microservices directly.
- **Service Discovery**: Microservices register dynamically with **Eureka Server** (`:8761`). The Gateway and Feign clients resolve network addresses using logical service IDs (`lb://user-service`, `lb://event-service`, `lb://booking-service`).
- **Synchronous Capacity Integration**: When holding or cancelling a seat, **Booking Service** communicates directly with **Event Service** using declarative **Spring Cloud OpenFeign** clients.
- **Stateless Authorization**: Authentication is managed through cryptographically signed HMAC-SHA JSON Web Tokens (JWT) verified independently by downstream microservices.
- **Concurrency & Race Condition Prevention**: Seat allocation employs JPA `PESSIMISTIC_WRITE` row locks, while event capacity management uses atomic database decrement and increment operations.

---

## 2. Microservice Catalog & Port Assignments

| Service Name | Port | Technology | Primary Role |
| :--- | :--- | :--- | :--- |
| **Eureka Server** | `8761` | Spring Cloud Netflix Eureka Server | Service Registry & Discovery Directory |
| **API Gateway** | `8080` | Spring Cloud Gateway (WebFlux), Netty | Centralized Routing, Reverse Proxy, CORS Filtering |
| **User Service** | `8081` | Spring Boot 4, Spring Security, JPA | Registration, Authentication, Password Hashing, JWT Issuance |
| **Event Service** | `8082` | Spring Boot 4, Spring Security, JPA | Event Catalog CRUD, Atomic Capacity Reservation & Release |
| **Booking Service** | `8083` | Spring Boot 4, OpenFeign, JPA, Scheduling | Seat Generation, Seat Holds, Pessimistic Locking, Expiration Worker |
| **StageFlow Frontend** | `5173` | React 19, Vite, Tailwind CSS v4 | Interactive UI, Seat Selection Grid, Admin Portals |

---

## 3. Component Deep Dive

### 3.1 Eureka Server (`:8761`)
- **Role**: Operates as the standalone service discovery directory.
- **Configuration**: Self-registration is disabled (`eureka.client.register-with-eureka=false`, `eureka.client.fetch-registry=false`).
- **Function**: Other microservices announce their IP address, port, and health heartbeat; the API Gateway and OpenFeign clients query Eureka to locate target instances. Eureka contains no business logic or persistence.

### 3.2 API Gateway (`:8080`)
- **Role**: Reactive gateway implemented on Spring Cloud Gateway with Project Reactor and Netty (WebFlux).
- **Routing Rules**:
  - `/api/auth/**` &rarr; `lb://user-service`
  - `/api/users/**` &rarr; `lb://user-service`
  - `/api/events/**` &rarr; `lb://event-service`
  - `/api/bookings/**` &rarr; `lb://booking-service`
- **CORS Configuration**: Handles browser preflight `OPTIONS` requests and allows traffic from `http://localhost:5173` across `GET`, `POST`, `PUT`, `DELETE`.
- **Note**: Spring MVC dependencies are strictly excluded to maintain non-blocking reactive performance.

### 3.3 User Service (`:8081`)
- **Role**: Handles identity management, credential encryption, and role assignment.
- **Security Rule**: Public registration (`POST /api/auth/register`) always assigns `ROLE_USER`; a `role` field in the request body is ignored. An existing admin can promote users with `PUT /api/users/{id}`.
- **Endpoints (User CRUD)**:
  - `POST /api/auth/register`: Create user account (public).
  - `POST /api/auth/login`: Validate credentials with BCrypt; issues signed JWT. Wrong email or password returns `401`.
  - `GET /api/users/me` / `PUT /api/users/me`: Read / update own profile (`name`, `password`).
  - `GET /api/users/{id}`: Read one user (self or admin).
  - `GET /api/users`, `GET /api/users/admin/all`: List all users (admin).
  - `PUT /api/users/{id}`: Update a user's `name` / `role` (admin).
  - `DELETE /api/users/{id}`: Delete a user (admin; cannot delete yourself).

### 3.4 Event Service (`:8082`)
- **Role**: Maintains event records, schedule metadata, venue details, and capacity counters.
- **Capacity Management**:
  - `POST /api/events/{id}/reserve-capacity`: Decrements available seats atomically (`availableSeats = availableSeats - 1`) if `availableSeats > 0`.
  - `POST /api/events/{id}/release-capacity`: Increments available seats atomically (`availableSeats = availableSeats + 1`) if `availableSeats < capacity`.
- **Authorization**:
  - Public / User: View events (`GET /api/events`, `GET /api/events/{id}`, `GET /api/events/{id}/capacity`).
  - Admin Only: Create, edit, and delete events (`POST`, `PUT`, `DELETE`).
  - Internal Only: `reserve-capacity` / `release-capacity` require the shared `X-Internal-Key` header (sent only by Booking Service). Calls from browsers or the gateway without it get `403`.

### 3.5 Booking Service (`:8083`)
- **Role**: Orchestrates seat states, seat holding, and booking lifecycles.
- **Seat Management**:
  - Admin explicitly triggers seat layout generation: `POST /api/bookings/seats/generate/{eventId}`.
  - Listing seats (`GET /api/bookings/seats/event/{eventId}`) returns an empty list if seats have not yet been generated (no silent auto-generation).
- **Seat States**: `AVAILABLE` &rarr; `HELD` &rarr; `BOOKED` (or returns to `AVAILABLE` on cancel/expiration).
- **Booking States**: `PENDING` &rarr; `CONFIRMED` / `CANCELLED` / `EXPIRED`.
- **Pessimistic Concurrency**: Holds acquire a database row lock via `@Lock(LockModeType.PESSIMISTIC_WRITE)` to prevent race conditions when concurrent users target the same seat.
- **Automated Hold Expiration**: A Spring `@Scheduled` background worker checks every 30 seconds for held seats exceeding the 5-minute threshold, automatically resetting them to `AVAILABLE`, transitioning the booking to `EXPIRED`, and invoking `releaseCapacity` on Event Service.
- **Inter-Service Communication**: Communicates with Event Service via `@FeignClient(name = "event-service")` for event verification and capacity reservation (load-balanced across Event Service instances).
- **Endpoints (Booking CRUD)**: the acting user always comes from the JWT `userId` claim, never from the URL.
  - `POST /api/bookings/hold?eventId=&seatId=`: Create (hold a seat, `PENDING`).
  - `GET /api/bookings/my`: Own bookings. `GET /api/bookings/{id}`, `GET /api/bookings/user/{userId}`: owner or admin. `GET /api/bookings`: all bookings (admin).
  - `POST /api/bookings/{id}/confirm`, `POST /api/bookings/{id}/cancel`: Update (owner).

### 3.6 Frontend (`:5173`)
- **Role**: Single Page Application built with React 19, Vite, Tailwind CSS v4, and Lucide icons.
- **Integration**: All API requests route to `http://localhost:8080`.
- **State Management**:
  - Stores JWT in `localStorage` under key `stageflow_token`.
  - Stores cached user payload under `stageflow_user`.
  - Axios interceptor automatically attaches `Authorization: Bearer <token>` to outbound requests.
- **Seat Selector Contract**:
  - Visually formats seat labels (e.g., `A1`, `B3`).
  - Submits the numeric database identifier (`seat.id`) to the backend booking endpoints.
- **Role-Based Views**: Conditionally renders admin management actions (Create Event, Edit Event, Generate Seats, View User Directory) while client-side route guards (`ProtectedRoute.jsx`) block unauthorized navigation. Backend security filters remain authoritative.

---

## 4. JWT Authentication, CRUD & Load Balancing

### 4.1 JWT Authentication
A **JWT (JSON Web Token)** is a signed string the server gives you at login. It has three parts, `header.payload.signature`. The payload holds who you are, for example `{"sub":"me@x.com","role":"USER","userId":10,"exp":...}`. The signature is made with a secret key that only the servers know, so nobody can edit the payload (say, change `USER` to `ADMIN`) without the signature breaking.

How StageFlow uses it:
1. `POST /api/auth/login` (user-service) checks the BCrypt password hash and returns a JWT signed with HS512 that expires after 24 hours.
2. The frontend stores the token and sends `Authorization: Bearer <token>` on every request.
3. The gateway forwards the header. **Each service verifies the signature itself** (`JwtAuthenticationFilter`) with the shared `STAGEFLOW_JWT_SECRET`, so no session store is needed (stateless).
4. `@PreAuthorize("hasRole('ADMIN')")` guards admin actions. Booking Service reads the user id from the token's `userId` claim, so a user cannot act as someone else.
5. A missing, expired or tampered token returns `401`. A valid token without the required role returns `403`.

Service-to-service calls that have no user (the hold-expiry job) use a separate shared key (`X-Internal-Key`, `STAGEFLOW_INTERNAL_KEY`) instead of a JWT.

### 4.2 CRUD Operations
**CRUD** = **C**reate, **R**ead, **U**pdate, **D**elete, the four basic operations on stored data, mapped to HTTP `POST`, `GET`, `PUT`, `DELETE`.

| Resource | Create | Read | Update | Delete |
| :--- | :--- | :--- | :--- | :--- |
| Users | `POST /api/auth/register` | `GET /api/users/me`, `/{id}`, `/api/users` | `PUT /api/users/me`, `/{id}` | `DELETE /api/users/{id}` |
| Events | `POST /api/events` | `GET /api/events`, `/{id}` | `PUT /api/events/{id}` | `DELETE /api/events/{id}` |
| Bookings | `POST /api/bookings/hold` | `GET /api/bookings/my`, `/{id}`, `/api/bookings` | `POST /{id}/confirm`, `/{id}/cancel` | (cancel; history is kept) |

### 4.3 Load Balancing
**Load balancing** means running several copies (instances) of a service and spreading requests across them, so more users can be served and the app keeps working if one copy goes down.

How StageFlow does it:
- Every instance registers in **Eureka** under its service name with a unique id (`event-service:8082`, `event-service:9082`, ...).
- The gateway routes use `lb://service-name`, and Booking Service's Feign client uses `name = "event-service"`. Both go through **Spring Cloud LoadBalancer**, which picks an instance **round-robin** from Eureka's list.
- Every response carries an `X-Instance-Id` header showing which instance answered.

Try it by starting a second Event Service on another port (in its own terminal, from `event-service/`):
```powershell
$env:SERVER_PORT = "9082"; .\mvnw.cmd spring-boot:run
```
Within about 10 seconds it shows up at http://localhost:8761, and repeated calls alternate:
```powershell
1..4 | % { (Invoke-WebRequest http://localhost:8080/api/events).Headers["X-Instance-Id"] }
# event-service:8082, event-service:9082, event-service:8082, event-service:9082
```
Any service works the same way (`user-service` → e.g. 9081, `booking-service` → 9083). Running several booking-service instances is safe: the hold-expiry job re-checks each seat under a row lock, so two instances never release the same seat twice.

### 4.4 Demo Accounts (quick login)
Set `STAGEFLOW_DEMO_ENABLED=true` in the root `.env` and restart user-service. It then:
- creates **Demo User** (`demo.user@stageflow.app`) and **Demo Admin** (`demo.admin@stageflow.app`) with random passwords nobody knows, and restores their roles if they were changed;
- shows "Demo user" / "Demo admin" one-click buttons on the login page (`GET /api/auth/demo`, `POST /api/auth/demo-login {"role":"USER"|"ADMIN"}`).

Optionally set `STAGEFLOW_DEMO_PASSWORD` too: both demo accounts then get that password (re-applied on every start), so they also work in the normal login form and in Postman. Without it their passwords are random and only the buttons work. The buttons never send a password to the browser. With the flag off (the default) the buttons disappear and the endpoints return 404. Anyone who can open the site can sign in as the demo admin while it's on, so keep it off for real use.

### 4.5 Testing Login and JWT with Postman
`postman/` contains a ready collection (38 requests, 72 automatic checks):

1. In Postman, **Import** `postman/StageFlow.postman_collection.json` and `postman/StageFlow.local.postman_environment.json`.
2. Pick the **StageFlow Local** environment (top right).
3. Start all services. The admin token comes from demo mode, so keep `STAGEFLOW_DEMO_ENABLED=true`.
4. Open the collection, click **Run**, and run all folders in order.

| Folder | What it proves |
| :--- | :--- |
| 1. Auth | Sign-up can't grant ADMIN, duplicate email = 409, wrong password = 401, login returns a JWT with `sub`, `role`, `userId`, 24 h expiry |
| 2. JWT security | `GET /api/users/me/token` shows the decoded token (email, role, userId, expiry). No token, garbage, tampered signature, payload edited to ADMIN, wrong secret and expired token are all 401; wrong role is 403 |
| 3. Admin CRUD | Create / update event, seats generated automatically, 404 for missing event |
| 4. Booking | Booking user comes from the token (a fake `userId` in the URL is ignored), confirm returns a signed QR ticket |
| 5. Check-in | Only admins can scan; a ticket admits once; forged tickets are rejected; internal capacity endpoint is 403 from outside |
| 6. Cleanup | Cancels the booking, deletes the test event and user; the deleted user's token stops working |

Command line (no Postman app needed):
```powershell
npx newman run postman/StageFlow.postman_collection.json -e postman/StageFlow.local.postman_environment.json
```
If you change `STAGEFLOW_JWT_SECRET`, put the same value in the environment's `jwtSecret` (used only to build the expired-token test).

### 4.6 Ticket Prices and Test Payments
Admins set a **ticket price (₹)** in the event form; `0` means free. Free events work as before (hold, then confirm). For paid events the user holds a seat, then pays in a **test-mode checkout** (`POST /api/bookings/{id}/pay`); a successful payment confirms the booking and issues the QR ticket. `/confirm` on a paid event returns 400 "Payment required".

| Test value | Result |
| :--- | :--- |
| Card `4242 4242 4242 4242`, any future MM/YY, any CVC | Success |
| Card `4000 0000 0000 0002` | Declined (seat stays held, user can retry) |
| Card `4000 0000 0000 9995` | Insufficient funds |
| UPI `success@upi` (or any valid UPI ID) | Success |
| UPI `failure@upi` | Declined |

No real money moves. Only the card brand and last 4 digits are stored (`payments` table), never the full number or CVC. Cancelling a paid booking marks its payment **refunded**. The ticket page shows a receipt and the admin overview shows revenue.

### 4.7 Role Hierarchy & Admin Elevation
All public registrations produce standard `USER` accounts. An admin can promote a user with `PUT /api/users/{id}` and body `{"role":"ADMIN"}`. The very first admin has to be set in PostgreSQL:

```sql
UPDATE users
SET role = 'ADMIN'
WHERE email = 'admin@example.com';
```

---

## 5. Database Setup (PostgreSQL)

All business microservices connect to a shared PostgreSQL database named `stageflow_db`.

### 1. Create the Database
```sql
CREATE DATABASE stageflow_db;
```

### 2. Choose Local or Neon
Database settings are not stored in the committed config. Each business service (`user-service`, `event-service`, `booking-service`) loads a git-ignored `.env` file from the repo root and picks a Spring profile from `STAGEFLOW_DB`:

| `STAGEFLOW_DB` | Profile file | Database |
| :--- | :--- | :--- |
| `local` (default) | `application-local.properties` | PostgreSQL on `localhost:5432/stageflow_db` |
| `neon` | `application-neon.properties` | Neon serverless PostgreSQL (SSL, small Hikari pool) |

Setup:
```powershell
Copy-Item .env.example .env   # then fill in LOCAL_* and/or NEON_* values
```

Switch databases by editing `STAGEFLOW_DB` in `.env`, or override it for one terminal:
```powershell
$env:STAGEFLOW_DB = "neon"; .\mvnw.cmd spring-boot:run
```

### 3. Neon Setup
1. Create a project at [console.neon.tech](https://console.neon.tech) (the default database is `neondb`).
2. Click **Connect**, turn on **Connection pooling**, and copy the connection details.
3. Fill `.env`, converting the `postgresql://user:password@host/db?...` string into its JDBC parts:
   ```properties
   NEON_DB_URL=jdbc:postgresql://ep-xxxx-pooler.<region>.aws.neon.tech/neondb?sslmode=require&channelBinding=require
   NEON_DB_USERNAME=neondb_owner
   NEON_DB_PASSWORD=<password>
   ```
4. Start the services with `STAGEFLOW_DB=neon`. Hibernate (`ddl-auto=update`) creates the tables on first start.
5. Optional: copy existing local data to Neon (start the services on Neon once first so the tables exist). Load it through the **direct** host (the hostname without `-pooler`). The dump clears `search_path`, and through the pooler that setting sticks to a shared connection and breaks later queries:
   ```powershell
   & "C:\Program Files\PostgreSQL\17\bin\pg_dump.exe" --data-only --no-owner -h localhost -U postgres -d stageflow_db -f stageflow_data.sql
   & "C:\Program Files\PostgreSQL\17\bin\psql.exe" "postgresql://<user>:<password>@<direct-host-without-pooler>/neondb?sslmode=require" --single-transaction -f stageflow_data.sql
   ```

> [!NOTE]
> booking-service's hold-expiry job queries the database every 30 seconds, so Neon can't scale to zero while it is running. Stop it when you're not using it to save free-tier compute hours.

> [!TIP]
> Hibernate automatically creates and updates tables (`users`, `events`, `seats`, `bookings`) upon service startup.

---

## 6. Monorepo Project Structure

```text
D:\StageFlow
├── eureka-server/           # Service discovery registry (:8761)
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   └── src/
├── api-gateway/             # Spring Cloud Gateway reverse proxy (:8080)
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   └── src/
├── user-service/            # Identity, authentication & JWT provider (:8081)
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   └── src/
├── event-service/           # Event catalog & capacity manager (:8082)
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   └── src/
├── booking-service/         # Seat generation, holds & booking worker (:8083)
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   └── src/
├── stageflow-frontend/      # React 19 / Vite client (:5173)
│   ├── package.json
│   ├── vite.config.js
│   ├── public/
│   └── src/
├── .gitignore               # Monorepo global ignore configuration
└── README.md                # Project master documentation
```

---

## 7. Local Startup Order

To allow services to register and discover dependencies smoothly, start components in the following sequence:

1. **PostgreSQL**: Ensure the PostgreSQL server is running and `stageflow_db` is created.
2. **Eureka Server** (`:8761`): Start first so the service registry is active.
3. **User Service** (`:8081`): Initializes user and auth schema.
4. **Event Service** (`:8082`): Initializes event tables and capacity endpoints.
5. **Booking Service** (`:8083`): Discovers Event Service through Eureka; starts the hold expiration scheduler.
6. **API Gateway** (`:8080`): Discovers all downstream routes.
7. **Frontend** (`:5173`): Vite development server; connects to API Gateway.

---

## 8. Build & Execution Commands

### 8.1 Backend Microservices
Open a terminal in the directory of any microservice (`eureka-server`, `api-gateway`, `user-service`, `event-service`, `booking-service`):

```powershell
# Compile sources
.\mvnw.cmd clean compile

# Run tests
.\mvnw.cmd test

# Package runnable JAR (excluding test execution)
.\mvnw.cmd clean package -DskipTests

# Start the Spring Boot application locally
.\mvnw.cmd spring-boot:run
```

*(On macOS/Linux, replace `.\mvnw.cmd` with `./mvnw`)*

### 8.2 Frontend
Open a terminal in `stageflow-frontend/`:

```powershell
# Install npm dependencies
npm install

# Start local development server (http://localhost:5173)
npm run dev

# Create optimized production build (output in dist/)
npm run build

# Preview production build locally
npm run preview
```

---

## 9. GitHub Setup & Best Practices

When committing and pushing this monorepo to a remote GitHub repository:

1. **Verify No Sensitive Data**:
   Ensure real database passwords and private API keys are not committed. Use environment variables:
   - the `.env` file (database credentials, see `.env.example`)
   - `STAGEFLOW_JWT_SECRET`
2. **Global `.gitignore`**:
   The root `.gitignore` excludes `target/`, `node_modules/`, `dist/`, `.settings/`, `.classpath`, and `.env` files.
3. **Initialize Repository**:
   ```powershell
   git init -b main
   git add .
   git commit -m "feat: complete StageFlow microservices monorepo"
   git remote add origin https://github.com/YOUR_USERNAME/StageFlow.git
   git push -u origin main
   ```

---

## 10. Future Deployment Considerations

When moving from local development to production or containerized environments:
- **Containerization**: Create multi-stage `Dockerfile` definitions for each backend service (using Eclipse Temurin JDK 21) and an Nginx container for `stageflow-frontend`.
- **Orchestration**: Deploy using Docker Compose or Kubernetes manifests with internal DNS mappings replacing `localhost`.
- **Configuration Management**: Centralize runtime configurations using environment variable injection or Spring Cloud Config Server.
- **Database Partitioning**: Migrate from a shared PostgreSQL database (`stageflow_db`) to isolated per-service databases (`stageflow_user_db`, `stageflow_event_db`, `stageflow_booking_db`) for true bounded-context isolation.
