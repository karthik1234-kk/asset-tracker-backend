# Internal Asset Tracking Management System (FSD-26) - Backend

## 1. Project Overview
REST API for an internal asset tracking system. **ADMIN**s create and manage assets and assign them to users;
**USER**s request, use and return assets. The critical business rule is enforced on the server and by the database:

> An asset must be returned before it can be reassigned to another user. Any attempt to reassign a not-yet-returned asset is rejected (HTTP 409).

All data is stored in MongoDB (no in-memory or hardcoded storage), every API except register/login/health is JWT protected with role-based access control, and secrets come from environment variables.

## 2. Tech Stack
| Layer | Technology |
|---|---|
| Runtime / framework | Node.js, Express 4 |
| Database | MongoDB (Mongoose 8), MongoDB Atlas in production |
| Auth | JWT (jsonwebtoken), bcryptjs password hashing |
| Hosting | Render (API), MongoDB Atlas (database) |

## 3. User Roles and Permissions
| Action | USER | ADMIN |
|---|:-:|:-:|
| Register / Login | Yes | Yes (needs admin registration code) |
| View assets with live status | Yes | Yes (also sees the holder) |
| View own assigned assets | Yes | - |
| Request an AVAILABLE asset | Yes | - |
| Mark own asset as returned | Yes | - |
| Create / edit / delete assets | - | Yes |
| View all requests & assignments | - | Yes |
| Approve / reject requests | - | Yes |
| Assign / unassign assets | - | Yes |

## 4. Asset Lifecycle and Business Rules
```
AVAILABLE --request--> REQUESTED --approve/assign--> ASSIGNED --return/unassign--> AVAILABLE
                           |--reject--> AVAILABLE
MAINTENANCE = not lendable (admin toggles AVAILABLE <-> MAINTENANCE)
```
* Only `AVAILABLE` assets can be requested (atomic `findOneAndUpdate` prevents double requests).
* Assigning an `ASSIGNED` (not yet returned) asset -> **409 Conflict**.
* Assigning a `REQUESTED` asset to a different user than the requester -> **409**.
* Only the owner can return; only `ASSIGNED` records can be returned or unassigned.
* Database guard: unique partial index on `Assignment.asset` where `active = true`, so an asset can never have two open records.

## 5. API Endpoints
Base URL: `/api`. All routes except health/register/login need `Authorization: Bearer <token>`.

| Method | Endpoint | Role | Description |
|---|---|---|---|
| GET | `/health` | public | Service and DB connection status |
| POST | `/auth/register` | public | `name, email, password, role?, adminCode?` |
| POST | `/auth/login` | public | Returns `{token, user}` |
| GET | `/auth/me` | any | Current user |
| GET | `/users` | ADMIN | List users (for assigning) |
| GET | `/assets?status=` | any | Assets with live status (admin also sees holder) |
| POST | `/assets` | ADMIN | Create asset `{name,type,status}` |
| PUT | `/assets/:id` | ADMIN | Update name/type/status (AVAILABLE or MAINTENANCE) |
| DELETE | `/assets/:id` | ADMIN | Delete (not if requested/assigned) |
| GET | `/assignments` | ADMIN | All requests and assignments (`?status=`) |
| GET | `/assignments/my` | USER | My requests and assignments |
| POST | `/assignments/request` | USER | `{assetId}` request an available asset |
| PATCH | `/assignments/:id/return` | USER | Mark my asset returned |
| POST | `/assignments/assign` | ADMIN | `{assetId,userId}` assign (rule enforced) |
| PATCH | `/assignments/:id/approve` | ADMIN | Approve a request |
| PATCH | `/assignments/:id/reject` | ADMIN | Reject a request |
| PATCH | `/assignments/:id/unassign` | ADMIN | Unassign (asset becomes AVAILABLE) |

## 6. Database Schema (MongoDB collections)
- **users**: `name, email (unique), password (bcrypt hash), role (USER|ADMIN), timestamps`
- **assets**: `name, type, status (AVAILABLE|REQUESTED|ASSIGNED|MAINTENANCE), timestamps`
- **assignments**: `asset -> assets, user -> users, status (REQUESTED|ASSIGNED|RETURNED|REJECTED|UNASSIGNED), active (bool), assignedBy -> users, assignedAt, returnedAt, timestamps`. Index: `{asset:1}` unique, partial on `active:true`.

## 7. Run Locally
Prerequisites: Node.js 18+ and MongoDB (local) or a MongoDB Atlas connection string.
```bash
npm install
cp .env.example .env      # Windows: copy .env.example .env  (then edit the values)
npm run seed              # optional demo data
npm run dev               # http://localhost:5000  (health: /api/health)
```
Demo logins after `npm run seed`: `admin@example.com / Admin@123` and `user@example.com / User@123`.
To register your own admin, choose role ADMIN and send the `ADMIN_CODE` from `.env`.

### Environment variables
`PORT, MONGO_URI, JWT_SECRET, JWT_EXPIRES_IN, ADMIN_CODE, CLIENT_URL` (see `.env.example`).

## 8. Deployment (Render + MongoDB Atlas)
1. Atlas: create a free cluster, a database user, allow network access `0.0.0.0/0`, copy the connection string (database name `asset_tracking`).
2. Render: New Web Service from this repo, runtime **Node**, build command `npm install`, start command `npm start`.
3. Environment variables on Render: `MONGO_URI`, `JWT_SECRET`, `ADMIN_CODE` (and `CLIENT_URL` = frontend URL once it is deployed).

## 9. Live Links
* Backend: `https://asset-tracker-backend-mz8f.onrender.com`  (health check: `/api/health`)
* Frontend: `https://asset-tracker-frontend-bice.vercel.app`
* Admin registration code / demo admin login: `123456`

## 10. Folder Structure
```
src/
  server.js          app setup, DB connection
  middleware/        JWT auth + role checks
  models/            User, Asset, Assignment
  routes/            auth, users, assets, assignments
  scripts/seed.js    optional demo data
  utils/http.js      error helpers
```

