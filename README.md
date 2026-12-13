# Internal Asset Tracking Management System (FSD-26) - Spring Boot + MongoDB Atlas

## Project overview
Admins create and manage organisational assets and assign them to users. Users request available assets,
view what is assigned to them and mark assets as returned.

**Critical rule:** an asset must be returned before it can be assigned to anyone else. It is enforced in the backend
with an atomic MongoDB `findAndModify` whose condition is `status == AVAILABLE`. If nothing matches, the API answers
**409 Conflict**, so a non-returned asset can never be reassigned, even under concurrent requests.
All state is stored in MongoDB Atlas.

## Tech stack
- Backend: Java 17+, Spring Boot 3.3, Spring Web, Spring Security (stateless JWT), Spring Data MongoDB, Bean Validation, jjwt 0.12
- Database: MongoDB Atlas
- Frontend: React 18 + Vite + React Router
- Build: Maven

## User roles and permissions
| Capability | USER | ADMIN |
|---|---|---|
| Register / login | yes | yes |
| View all assets with live status and holder | yes | yes |
| View own assignments & history | yes | - |
| Request an AVAILABLE asset | yes | - |
| Mark own asset as returned | yes | - |
| Create / edit / delete assets | - | yes |
| View all requests and assignments | - | yes |
| Assign directly / approve / reject / unassign | - | yes |

Roles are enforced with `@PreAuthorize` on every endpoint (role read from the DB on each request) and with route guards
in the React app. Registering as ADMIN needs `ADMIN_REGISTRATION_CODE`.

## Lifecycle
- Asset status: `AVAILABLE` -> `ASSIGNED` -> (returned) `AVAILABLE`; `MAINTENANCE` assets cannot be requested/assigned.
- Assignment status: `REQUESTED` -> `ASSIGNED` -> `RETURNED`, or `REQUESTED` -> `REJECTED`.
- "Unassign" = the admin recording the return of an active assignment; this frees the asset for reassignment.
- An asset that has assignment history cannot be deleted (set it to MAINTENANCE instead).

## API endpoints
Base path `/api`. Everything except register/login needs `Authorization: Bearer <token>`.

| Method | Path | Role | Description |
|---|---|---|---|
| POST | /auth/register | public | `{name,email,password,role?,adminCode?}` |
| POST | /auth/login | public | `{email,password}` -> `{token,user}` |
| GET | /auth/me | any | current user |
| GET | /users | ADMIN | list USER accounts |
| GET | /assets?status= | any | list assets (live status + holder) |
| POST | /assets | ADMIN | `{name,type,status?}` |
| PUT | /assets/{id} | ADMIN | update name/type/status (not while ASSIGNED) |
| DELETE | /assets/{id} | ADMIN | delete (not while ASSIGNED / with history) |
| GET | /assignments?status= | ADMIN | all requests & assignments |
| GET | /assignments/mine | USER | my requests & assignments |
| POST | /assignments/request | USER | `{assetId}` |
| POST | /assignments/{id}/return | USER | mark my assigned asset as returned |
| POST | /assignments/assign | ADMIN | `{assetId,userId}` (409 if not returned) |
| POST | /assignments/{id}/approve | ADMIN | approve request (409 if not returned) |
| POST | /assignments/{id}/reject | ADMIN | reject request |
| POST | /assignments/{id}/unassign | ADMIN | end an active assignment |

Errors are returned as `{ "message": "..." }` with 400/401/403/404/409.

## Database collections (MongoDB)
- **users**: `_id, name, email (unique index), password (BCrypt), role: USER|ADMIN, createdAt`
- **assets**: `_id, name, type, status: AVAILABLE|ASSIGNED|MAINTENANCE, assignedToId, createdAt`
- **assignments**: `_id, assetId, userId, status: REQUESTED|ASSIGNED|RETURNED|REJECTED, requestedAt, assignedAt, returnedAt, assignedById, returnedBy`

Collections and indexes are created automatically on first use.

## MongoDB Atlas setup
1. Create a free cluster at https://cloud.mongodb.com.
2. **Database Access** -> Add Database User (username + password).
3. **Network Access** -> Add IP Address -> `0.0.0.0/0` (allow from anywhere; needed for cloud hosting).
4. **Database** -> Connect -> Drivers -> copy the connection string and put it in `MONGO_URI`:
   `mongodb+srv://<user>:<password>@<cluster>.mongodb.net/asset_tracker?retryWrites=true&w=majority`
   (keep `/asset_tracker` before the `?`; URL-encode special characters in the password).

## Run locally
Prerequisites: JDK 17+, Maven 3.9+, Node 18+, an Atlas connection string.

```bash
# Backend
cd backend
cp .env.example .env        # fill MONGO_URI, JWT_SECRET (32+ chars), ADMIN_REGISTRATION_CODE
mvn spring-boot:run         # http://localhost:8080

# Frontend (new terminal)
cd frontend
cp .env.example .env        # VITE_API_URL=http://localhost:8080/api
npm install
npm run dev                 # http://localhost:5173
```

## Environment variables
Backend: `PORT, MONGO_URI, JWT_SECRET (>=32 chars), JWT_EXPIRATION_MS, CLIENT_URL, ADMIN_REGISTRATION_CODE`
Frontend: `VITE_API_URL`

## Deployment
- Database: MongoDB Atlas (above).
- Backend: Render/Railway as a Docker service using `backend/Dockerfile` (root dir `backend`); set the env vars above, `CLIENT_URL` = frontend URL.
- Frontend: Vercel/Netlify - root `frontend`, build `npm run build`, output `dist`, `VITE_API_URL=https://<backend>/api`.

## Live links
- Frontend: _add your deployed URL_
- Backend: https://asset-tracker-backend-mpf7.onrender.com
- Test admin registration code: 123456
