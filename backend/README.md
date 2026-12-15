# Presque Vu (Engram) REST Backend

A lightweight, zero-dependency **Python 3 + SQLite** REST API server powering user authentication, remote user profiles, and Memory Palace cloud synchronization for the **Presque Vu** Android application.

## Features
- **Password Security:** Salted `scrypt` password hashing (`hashlib.scrypt`) — plaintext passwords are never stored.
- **Session Tokens:** HMAC-SHA256 signed JWT Bearer tokens with server-side session revocation on logout.
- **SQLite Persistence:** Automatically creates `engram_backend.db` with `users`, `sessions`, and `cloud_snapshots` tables.
- **No Pre-Seeded Demo Accounts:** Every user registers their own account directly through `POST /api/auth/register` or the Android Sign-Up screen.
- **No Hardcoded Secrets:** Set `ENGRAM_JWT_SECRET` in your environment; otherwise, a local secret is generated on first launch into `.engram_secret` (gitignored).

## Quick Start

Requires **Python 3.10+** (standard library only — no `pip install` needed).

```bash
cd backend
python server.py
```

The server listens on `http://0.0.0.0:8080` by default:
- **Android Emulator:** `http://10.0.2.2:8080/` (pre-configured as default in the Android app)
- **Physical Android Device on same Wi-Fi:** `http://<YOUR_COMPUTER_LAN_IP>:8080/` (configurable inside the app's Auth/Profile Server URL dialog)

## Environment Variables

| Variable | Default | Description |
| :--- | :--- | :--- |
| `ENGRAM_HOST` | `0.0.0.0` | Bind interface |
| `ENGRAM_PORT` | `8080` | Listening TCP port |
| `ENGRAM_DB_PATH` | `./engram_backend.db` | SQLite database file path |
| `ENGRAM_JWT_SECRET` | *(auto-generated locally)* | Signing secret for JWT tokens |

## REST API Endpoints

| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/health` | Public | Server liveness check |
| `POST` | `/api/auth/register` | Public | Create a new user account and issue Bearer JWT |
| `POST` | `/api/auth/login` | Public | Authenticate existing user and issue Bearer JWT |
| `POST` | `/api/auth/logout` | Bearer JWT | Revoke current session token |
| `GET` | `/api/profile` | Bearer JWT | Retrieve remote user profile and cloud backup counts |
| `PUT` | `/api/profile` | Bearer JWT | Update display name, bio, and preferred recall language |
| `PUT` | `/api/sync/snapshot` | Bearer JWT | Upload local Room Memory Palace snapshot to cloud |
| `GET` | `/api/sync/snapshot` | Bearer JWT | Download cloud Memory Palace snapshot for restore/merge |

## Running Automated Backend Tests

```bash
cd backend
python -m unittest discover -v
```
