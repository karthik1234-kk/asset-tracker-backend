# Internal Asset Tracking Management System (FSD-26) - Backend

Spring Boot REST API with JWT security, MongoDB Atlas and Swagger UI.

## 1. Project Overview
**ADMIN**s create and manage assets and assign them to users; **USER**s request, use and return assets.
Critical business rule, enforced on the server:

> An asset must be returned before it can be reassigned to another user. Any attempt to reassign an asset that is not yet returned is rejected with HTTP 409.

Every state change is an atomic conditional MongoDB update (`findAndModify` with the expected current status),
so two simultaneous requests can never both win the same asset. All data lives in MongoDB (no in-memory storage).

## 2. Tech Stack
| Layer | Technology |
|---|---|
| Language / framework | Java 17, Spring Boot 3.3 (Web, Security, Validation) |
| Database | MongoDB (Spring Data MongoDB), MongoDB Atlas in production |
| Auth | JWT (jjwt) + BCrypt, role-based access (`@PreAuthorize`) |
| API docs | Swagger UI / OpenAPI (springdoc-openapi 2.6) |
| Build / deploy | Maven, Docker, Render |

## 3. User Roles and Permissions
| Action | USER | ADMIN |
|---|:-:|:-:|
| Register / login | Yes | Yes |
| View all assets with live status | Yes | Yes (also sees the holder) |
| View own requests / assigned assets | Yes | - |
| Request an AVAILABLE asset | Yes | - |
| Mark own asset as returned | Yes | - |
| Create / edit / delete assets | - | Yes |
| View all requests and assignments | - | Yes |
| Approve / reject requests | - | Yes |
| Assign / unassign assets | - | Yes |

## 4. Asset Lifecycle
```
AVAILABLE --request--> REQUESTED --approve--> ASSIGNED --return / unassign--> AVAILABLE
                           '--reject--> AVAILABLE
MAINTENANCE = not lendable (ADMIN toggles AVAILABLE <-> MAINTENANCE)
```
* Only an `AVAILABLE` asset can be requested or assigned (otherwise 409).
* Assigning an `ASSIGNED` asset that has not been returned -> **409 Conflict**.
* Only the owner can return an asset; only `ASSIGNED` records can be returned or unassigned.

## 5. API Documentation (Swagger)
Start the application and open **`/swagger-ui.html`** (e.g. http://localhost:8080/swagger-ui.html).
1. Call `POST /api/auth/register` (or `/login`) and copy the `token` from the response.
2. Click **Authorize**, paste the token (without the word `Bearer`), and call the protected endpoints.

OpenAPI JSON: `/v3/api-docs`. Health check: `/api/health`.

## 6. API Endpoints
Base path `/api`. Everything except `/health`, `/auth/register` and `/auth/login` needs `Authorization: Bearer <token>`.

| Method | Endpoint | Role | Description |
|---|---|---|---|
| GET | `/health` | public | Service and DB connection status |
| POST | `/auth/register` | public | `{name,email,password,role?,adminCode?}` |
| POST | `/auth/login` | public | `{email,password}` -> `{token,user}` |
| GET | `/auth/me` | any | Current user |
| GET | `/users` | ADMIN | List users (assign dropdown) |
| GET | `/assets?status=` | any | Assets with live status (ADMIN also sees the holder) |
| POST | `/assets` | ADMIN | `{name,type,status}` status = AVAILABLE or MAINTENANCE |
| PUT | `/assets/{id}` | ADMIN | Update name/type/status |
| DELETE | `/assets/{id}` | ADMIN | Delete (not while requested/assigned) |
| GET | `/assignments?status=` | ADMIN | All requests and assignments |
| GET | `/assignments/my` | USER | My requests and assignments |
| POST | `/assignments/request` | USER | `{assetId}` request an available asset |
| PATCH | `/assignments/{id}/return` | USER | Mark my asset as returned |
| POST | `/assignments/assign` | ADMIN | `{assetId,userId}` (409 if not returned) |
| PATCH | `/assignments/{id}/approve` | ADMIN | Approve a request |
| PATCH | `/assignments/{id}/reject` | ADMIN | Reject a request |
| PATCH | `/assignments/{id}/unassign` | ADMIN | Unassign (asset becomes AVAILABLE) |

Errors are returned as `{ "message": "..." }` with 400 / 401 / 403 / 404 / 409.

## 7. Database Schema (MongoDB collections)
- **users**: `_id, name, email (unique), password (BCrypt), role (USER|ADMIN), createdAt`
- **assets**: `_id, name, type, status (AVAILABLE|REQUESTED|ASSIGNED|MAINTENANCE), assignedToId, createdAt`
- **assignments**: `_id, assetId, userId, status (REQUESTED|ASSIGNED|RETURNED|REJECTED|UNASSIGNED), requestedAt, assignedAt, returnedAt, updatedAt, assignedById, returnedBy`

Collections and indexes are created automatically.

## 8. Run Locally
Prerequisites: JDK 17+, Maven 3.9+, MongoDB on `localhost:27017` **or** a MongoDB Atlas connection string.
```bash
mvn spring-boot:run
```
It starts on port **8080** with safe local defaults (`mongodb://localhost:27017/asset_tracking`), so no setup is needed
for a quick run; Swagger UI works even before the database is reachable.

To use Atlas or your own secrets, copy `.env.example` to `.env` (or set environment variables) and edit it:
```bash
cp .env.example .env      # Windows: copy .env.example .env
mvn spring-boot:run
```
Build a jar: `mvn clean package -DskipTests` then `java -jar target/asset-tracking-system-1.0.0.jar`.

### Environment variables
| Variable | Purpose | Default |
|---|---|---|
| `MONGO_URI` | MongoDB / Atlas connection string (database name inside) | `mongodb://localhost:27017/asset_tracking` |
| `JWT_SECRET` | JWT signing key, 32+ characters | dev-only value (**change in production**) |
| `JWT_EXPIRATION_MS` | Token lifetime | `86400000` (1 day) |
| `ADMIN_REGISTRATION_CODE` | Code needed to register as ADMIN. **Empty = open ADMIN registration (demo mode)** | empty |
| `CLIENT_URL` | Allowed frontend origins (comma separated, `*` = all) | `*` |
| `PORT` | HTTP port | `8080` |

## 9. Deployment (Render + MongoDB Atlas)
1. Atlas: create a free cluster, a database user, allow network access `0.0.0.0/0`, copy the connection string (keep the database name in it).
2. Render: **New > Web Service** from this repo, runtime **Docker** (uses the included `Dockerfile`).
3. Add environment variables: `MONGO_URI`, `JWT_SECRET`, `ADMIN_REGISTRATION_CODE`, `CLIENT_URL` (frontend URL).

## 10. Live Links
* Backend API: `<add your Render URL>`  (Swagger: `<Render URL>/swagger-ui.html`, health: `<Render URL>/api/health`)
* Frontend: `<add your Vercel URL>`
* Admin registration code / demo admin login: `<add for evaluators>`

## 11. Project Structure
```
src/main/java/com/time/assettracking/
  AssetTrackingApplication.java   entry point
  config/        SecurityConfig, OpenApiConfig (Swagger), IndexInitializer
  security/      JwtService, JwtAuthFilter
  controller/    Auth, User, Asset, Assignment, Health controllers
  service/       AuthService, AssetService, AssignmentService (business rules)
  repository/    Spring Data repositories + AtomicOps (atomic state transitions)
  entity/        User, Asset, Assignment and status enums
  dto/           request/response records, ResponseMapper
  exception/     ApiException, GlobalExceptionHandler
```
