#!/usr/bin/env python3
"""
Presque Vu (Engram) REST Backend Server
=======================================
Zero-dependency Python 3 REST API backed by SQLite providing:
- User Registration (POST /api/auth/register) with scrypt password hashing
- User Sign-In (POST /api/auth/login) issuing HMAC-SHA256 JWT Bearer tokens
- Session Revocation / Logout (POST /api/auth/logout)
- Remote User Profile Retrieval & Updates (GET/PUT /api/profile)
- Authenticated Memory Palace Cloud Sync (GET/PUT /api/sync/snapshot)
- Health Check (GET /api/health)

Configuration via environment variables:
- ENGRAM_HOST (default: 0.0.0.0)
- ENGRAM_PORT (default: 8080)
- ENGRAM_DB_PATH (default: ./engram_backend.db)
- ENGRAM_JWT_SECRET (optional; auto-generated locally into .engram_secret if unset)
"""

from __future__ import annotations

import base64
import hashlib
import hmac
import json
import os
import re
import secrets
import sqlite3
import sys
import time
import uuid
from contextlib import closing
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from typing import Any, Optional, Tuple
from urllib.parse import urlparse

BASE_DIR = Path(__file__).resolve().parent
EMAIL_REGEX = re.compile(r"^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$")
ALLOWED_LANGUAGES = {"EN", "RU", "KZ"}
TOKEN_TTL_SECONDS = 60 * 60 * 24 * 30  # 30 days
MAX_REQUEST_BYTES = 5 * 1024 * 1024  # 5 MB snapshot ceiling


def now_ms() -> int:
    return int(time.time() * 1000)


def load_or_create_jwt_secret(secret_path: Path) -> bytes:
    env_secret = os.environ.get("ENGRAM_JWT_SECRET", "").strip()
    if env_secret:
        return env_secret.encode("utf-8")
    if secret_path.exists():
        content = secret_path.read_text(encoding="utf-8").strip()
        if content:
            return content.encode("utf-8")
    generated = secrets.token_hex(32)
    secret_path.write_text(generated, encoding="utf-8")
    return generated.encode("utf-8")


def b64url_encode(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def b64url_decode(segment: str) -> bytes:
    padding = "=" * (-len(segment) % 4)
    return base64.urlsafe_b64decode(segment + padding)


def hash_password(password: str) -> str:
    salt = secrets.token_bytes(16)
    derived = hashlib.scrypt(password.encode("utf-8"), salt=salt, n=16384, r=8, p=1, dklen=32)
    return f"scrypt${b64url_encode(salt)}${b64url_encode(derived)}"


def verify_password(password: str, stored_hash: str) -> bool:
    try:
        scheme, salt_b64, hash_b64 = stored_hash.split("$")
        if scheme != "scrypt":
            return False
        salt = b64url_decode(salt_b64)
        expected = b64url_decode(hash_b64)
        actual = hashlib.scrypt(password.encode("utf-8"), salt=salt, n=16384, r=8, p=1, dklen=32)
        return hmac.compare_digest(actual, expected)
    except Exception:
        return False


def create_jwt(user_id: str, email: str, jti: str, secret: bytes) -> str:
    header = {"alg": "HS256", "typ": "JWT"}
    issued_at = int(time.time())
    payload = {
        "sub": user_id,
        "email": email,
        "jti": jti,
        "iat": issued_at,
        "exp": issued_at + TOKEN_TTL_SECONDS,
    }
    header_b64 = b64url_encode(json.dumps(header, separators=(",", ":")).encode("utf-8"))
    payload_b64 = b64url_encode(json.dumps(payload, separators=(",", ":")).encode("utf-8"))
    signing_input = f"{header_b64}.{payload_b64}".encode("ascii")
    signature = hmac.new(secret, signing_input, hashlib.sha256).digest()
    return f"{header_b64}.{payload_b64}.{b64url_encode(signature)}"


def decode_and_verify_jwt(token: str, secret: bytes) -> Optional[dict[str, Any]]:
    try:
        parts = token.split(".")
        if len(parts) != 3:
            return None
        header_b64, payload_b64, sig_b64 = parts
        signing_input = f"{header_b64}.{payload_b64}".encode("ascii")
        expected_sig = hmac.new(secret, signing_input, hashlib.sha256).digest()
        actual_sig = b64url_decode(sig_b64)
        if not hmac.compare_digest(expected_sig, actual_sig):
            return None
        payload = json.loads(b64url_decode(payload_b64).decode("utf-8"))
        if int(payload.get("exp", 0)) < int(time.time()):
            return None
        return payload
    except Exception:
        return None


class EngramBackendStore:
    """SQLite persistence layer for users, active sessions, and cloud palace snapshots."""

    def __init__(self, db_path: str) -> None:
        self.db_path = db_path
        self._init_schema()

    def _connect(self) -> sqlite3.Connection:
        conn = sqlite3.connect(self.db_path, timeout=15.0)
        conn.row_factory = sqlite3.Row
        conn.execute("PRAGMA foreign_keys = ON;")
        return conn

    def _init_schema(self) -> None:
        with closing(self._connect()) as conn:
            with conn:
                conn.executescript(
                """
                CREATE TABLE IF NOT EXISTS users (
                    id TEXT PRIMARY KEY,
                    email TEXT NOT NULL UNIQUE,
                    password_hash TEXT NOT NULL,
                    display_name TEXT NOT NULL,
                    bio TEXT NOT NULL DEFAULT '',
                    preferred_language TEXT NOT NULL DEFAULT 'EN',
                    created_at INTEGER NOT NULL,
                    last_sync_at INTEGER
                );

                CREATE TABLE IF NOT EXISTS sessions (
                    jti TEXT PRIMARY KEY,
                    user_id TEXT NOT NULL,
                    created_at INTEGER NOT NULL,
                    revoked INTEGER NOT NULL DEFAULT 0,
                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                );

                CREATE TABLE IF NOT EXISTS cloud_snapshots (
                    user_id TEXT PRIMARY KEY,
                    snapshot_json TEXT NOT NULL,
                    constants_count INTEGER NOT NULL DEFAULT 0,
                    lexicon_count INTEGER NOT NULL DEFAULT 0,
                    palace_rooms_count INTEGER NOT NULL DEFAULT 0,
                    recall_sessions_count INTEGER NOT NULL DEFAULT 0,
                    synced_at INTEGER NOT NULL,
                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                );
                """
            )

    def create_user(
        self,
        email: str,
        password: str,
        display_name: str,
        bio: str,
        preferred_language: str,
    ) -> Tuple[Optional[dict[str, Any]], Optional[str]]:
        normalized_email = email.strip().lower()
        user_id = str(uuid.uuid4())
        created_at = now_ms()
        password_hash = hash_password(password)

        try:
            with closing(self._connect()) as conn:
                with conn:
                    conn.execute(
                        """
                        INSERT INTO users (id, email, password_hash, display_name, bio, preferred_language, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """,
                        (
                            user_id,
                            normalized_email,
                            password_hash,
                            display_name.strip(),
                            bio.strip(),
                            preferred_language,
                            created_at,
                        ),
                    )
        except sqlite3.IntegrityError:
            return None, "EMAIL_EXISTS"

        return self.get_user_profile(user_id), None

    def authenticate_user(self, email: str, password: str) -> Optional[dict[str, Any]]:
        normalized_email = email.strip().lower()
        with closing(self._connect()) as conn:
            row = conn.execute(
                "SELECT * FROM users WHERE email = ?",
                (normalized_email,),
            ).fetchone()
        if row is None:
            return None
        if not verify_password(password, row["password_hash"]):
            return None
        return self.get_user_profile(row["id"])

    def record_session(self, jti: str, user_id: str) -> None:
        with closing(self._connect()) as conn:
            with conn:
                conn.execute(
                    "INSERT INTO sessions (jti, user_id, created_at, revoked) VALUES (?, ?, ?, 0)",
                    (jti, user_id, now_ms()),
                )

    def is_session_active(self, jti: str, user_id: str) -> bool:
        with closing(self._connect()) as conn:
            row = conn.execute(
                "SELECT revoked FROM sessions WHERE jti = ? AND user_id = ?",
                (jti, user_id),
            ).fetchone()
        return row is not None and row["revoked"] == 0

    def revoke_session(self, jti: str) -> None:
        with closing(self._connect()) as conn:
            with conn:
                conn.execute("UPDATE sessions SET revoked = 1 WHERE jti = ?", (jti,))

    def get_user_profile(self, user_id: str) -> Optional[dict[str, Any]]:
        with closing(self._connect()) as conn:
            user = conn.execute(
                """
                SELECT id, email, display_name, bio, preferred_language, created_at, last_sync_at
                FROM users WHERE id = ?
                """,
                (user_id,),
            ).fetchone()
            if user is None:
                return None
            snap = conn.execute(
                """
                SELECT constants_count, lexicon_count, palace_rooms_count, recall_sessions_count, synced_at
                FROM cloud_snapshots WHERE user_id = ?
                """,
                (user_id,),
            ).fetchone()

        stats = {
            "constantsCount": int(snap["constants_count"]) if snap else 0,
            "lexiconCount": int(snap["lexicon_count"]) if snap else 0,
            "palaceRoomsCount": int(snap["palace_rooms_count"]) if snap else 0,
            "recallSessionsCount": int(snap["recall_sessions_count"]) if snap else 0,
        }
        return {
            "id": user["id"],
            "email": user["email"],
            "displayName": user["display_name"],
            "bio": user["bio"],
            "preferredLanguage": user["preferred_language"],
            "role": "AUTHENTICATED",
            "createdAt": int(user["created_at"]),
            "lastSyncAt": int(user["last_sync_at"]) if user["last_sync_at"] is not None else None,
            "cloudStats": stats,
        }

    def update_user_profile(
        self,
        user_id: str,
        display_name: str,
        bio: str,
        preferred_language: str,
    ) -> Optional[dict[str, Any]]:
        with closing(self._connect()) as conn:
            with conn:
                conn.execute(
                    """
                    UPDATE users
                    SET display_name = ?, bio = ?, preferred_language = ?
                    WHERE id = ?
                    """,
                    (display_name.strip(), bio.strip(), preferred_language, user_id),
                )
        return self.get_user_profile(user_id)

    def save_cloud_snapshot(self, user_id: str, payload: dict[str, Any]) -> dict[str, Any]:
        constants = payload.get("constants", [])
        lexicon = payload.get("lexicon", [])
        palace_rooms = payload.get("palaceRooms", [])
        palace_links = payload.get("palaceLinks", [])
        recall_sessions = payload.get("recallSessions", [])

        synced_at = now_ms()
        normalized_snapshot = {
            "constants": constants if isinstance(constants, list) else [],
            "lexicon": lexicon if isinstance(lexicon, list) else [],
            "palaceRooms": palace_rooms if isinstance(palace_rooms, list) else [],
            "palaceLinks": palace_links if isinstance(palace_links, list) else [],
            "recallSessions": recall_sessions if isinstance(recall_sessions, list) else [],
        }

        c_count = len(normalized_snapshot["constants"])
        l_count = len(normalized_snapshot["lexicon"])
        r_count = len(normalized_snapshot["palaceRooms"])
        s_count = len(normalized_snapshot["recallSessions"])

        with closing(self._connect()) as conn:
            with conn:
                conn.execute(
                    """
                    INSERT INTO cloud_snapshots (
                        user_id, snapshot_json, constants_count, lexicon_count,
                        palace_rooms_count, recall_sessions_count, synced_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT(user_id) DO UPDATE SET
                        snapshot_json = excluded.snapshot_json,
                        constants_count = excluded.constants_count,
                        lexicon_count = excluded.lexicon_count,
                        palace_rooms_count = excluded.palace_rooms_count,
                        recall_sessions_count = excluded.recall_sessions_count,
                        synced_at = excluded.synced_at
                    """,
                    (
                        user_id,
                        json.dumps(normalized_snapshot, ensure_ascii=False),
                        c_count,
                        l_count,
                        r_count,
                        s_count,
                        synced_at,
                    ),
                )
                conn.execute("UPDATE users SET last_sync_at = ? WHERE id = ?", (synced_at, user_id))

        return {
            "syncedAt": synced_at,
            "message": "Memory Palace synchronized to cloud.",
            "cloudStats": {
                "constantsCount": c_count,
                "lexiconCount": l_count,
                "palaceRoomsCount": r_count,
                "recallSessionsCount": s_count,
            },
        }

    def get_cloud_snapshot(self, user_id: str) -> dict[str, Any]:
        with closing(self._connect()) as conn:
            row = conn.execute(
                "SELECT snapshot_json, synced_at FROM cloud_snapshots WHERE user_id = ?",
                (user_id,),
            ).fetchone()

        if row is None:
            return {
                "hasSnapshot": False,
                "syncedAt": None,
                "constants": [],
                "lexicon": [],
                "palaceRooms": [],
                "palaceLinks": [],
                "recallSessions": [],
            }

        data = json.loads(row["snapshot_json"])
        return {
            "hasSnapshot": True,
            "syncedAt": int(row["synced_at"]),
            "constants": data.get("constants", []),
            "lexicon": data.get("lexicon", []),
            "palaceRooms": data.get("palaceRooms", []),
            "palaceLinks": data.get("palaceLinks", []),
            "recallSessions": data.get("recallSessions", []),
        }


class EngramHttpServer(ThreadingHTTPServer):
    allow_reuse_address = True

    def __init__(
        self,
        server_address: Tuple[str, int],
        store: EngramBackendStore,
        jwt_secret: bytes,
    ) -> None:
        self.store = store
        self.jwt_secret = jwt_secret
        super().__init__(server_address, EngramRequestHandler)


class EngramRequestHandler(BaseHTTPRequestHandler):
    server: EngramHttpServer

    def log_message(self, format: str, *args: Any) -> None:
        if os.environ.get("ENGRAM_QUIET_LOGS") == "1":
            return
        sys.stdout.write(f"[PresqueVu-API] {self.address_string()} - {format % args}\n")
        sys.stdout.flush()

    def _send_json(self, status: int, body: dict[str, Any]) -> None:
        raw = json.dumps(body, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Headers", "Authorization, Content-Type")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS")
        self.end_headers()
        self.wfile.write(raw)

    def _send_error(self, status: int, message: str, code: str) -> None:
        self._send_json(status, {"error": message, "code": code})

    def _read_json_body(self) -> Tuple[Optional[dict[str, Any]], Optional[str]]:
        try:
            length = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            return None, "Invalid Content-Length header."
        if length > MAX_REQUEST_BYTES:
            return None, "Payload exceeds maximum allowed size."
        if length <= 0:
            return {}, None
        raw = self.rfile.read(length)
        try:
            parsed = json.loads(raw.decode("utf-8"))
        except Exception:
            return None, "Malformed JSON request body."
        if not isinstance(parsed, dict):
            return None, "JSON body must be an object."
        return parsed, None

    def _authenticate_request(self) -> Optional[Tuple[str, str]]:
        auth_header = self.headers.get("Authorization", "")
        if not auth_header.startswith("Bearer "):
            self._send_error(
                HTTPStatus.UNAUTHORIZED,
                "Missing Bearer token. Please sign in to access this resource.",
                "UNAUTHORIZED",
            )
            return None
        token = auth_header[7:].strip()
        payload = decode_and_verify_jwt(token, self.server.jwt_secret)
        if payload is None:
            self._send_error(
                HTTPStatus.UNAUTHORIZED,
                "Invalid or expired session token. Please sign in again.",
                "TOKEN_EXPIRED",
            )
            return None
        user_id = str(payload.get("sub", ""))
        jti = str(payload.get("jti", ""))
        if not user_id or not jti or not self.server.store.is_session_active(jti, user_id):
            self._send_error(
                HTTPStatus.UNAUTHORIZED,
                "Session has been signed out or revoked. Please sign in again.",
                "SESSION_REVOKED",
            )
            return None
        return user_id, jti

    def do_OPTIONS(self) -> None:
        self.send_response(HTTPStatus.NO_CONTENT)
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Headers", "Authorization, Content-Type")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS")
        self.end_headers()

    def do_GET(self) -> None:
        path = urlparse(self.path).path.rstrip("/")
        if path == "/api/health":
            self._send_json(
                HTTPStatus.OK,
                {
                    "status": "ok",
                    "service": "presque-vu-backend",
                    "timestamp": now_ms(),
                },
            )
            return

        if path == "/api/profile":
            auth = self._authenticate_request()
            if auth is None:
                return
            user_id, _ = auth
            profile = self.server.store.get_user_profile(user_id)
            if profile is None:
                self._send_error(HTTPStatus.NOT_FOUND, "User profile not found.", "NOT_FOUND")
                return
            self._send_json(HTTPStatus.OK, {"user": profile})
            return

        if path == "/api/sync/snapshot":
            auth = self._authenticate_request()
            if auth is None:
                return
            user_id, _ = auth
            snapshot = self.server.store.get_cloud_snapshot(user_id)
            self._send_json(HTTPStatus.OK, snapshot)
            return

        self._send_error(HTTPStatus.NOT_FOUND, f"Endpoint '{path}' not found.", "NOT_FOUND")

    def do_POST(self) -> None:
        path = urlparse(self.path).path.rstrip("/")

        if path == "/api/auth/register":
            body, err = self._read_json_body()
            if err or body is None:
                self._send_error(HTTPStatus.BAD_REQUEST, err or "Invalid body", "VALIDATION_ERROR")
                return

            email = str(body.get("email", "")).strip()
            password = str(body.get("password", ""))
            display_name = str(body.get("displayName", "")).strip()
            bio = str(body.get("bio", "")).strip()[:200]
            preferred_lang = str(body.get("preferredLanguage", "EN")).strip().upper()
            if preferred_lang not in ALLOWED_LANGUAGES:
                preferred_lang = "EN"

            if not EMAIL_REGEX.match(email):
                self._send_error(
                    HTTPStatus.BAD_REQUEST,
                    "Please enter a valid email address.",
                    "VALIDATION_ERROR",
                )
                return
            if len(password) < 8:
                self._send_error(
                    HTTPStatus.BAD_REQUEST,
                    "Password must be at least 8 characters long.",
                    "VALIDATION_ERROR",
                )
                return
            if len(display_name) < 2 or len(display_name) > 50:
                self._send_error(
                    HTTPStatus.BAD_REQUEST,
                    "Display name must be between 2 and 50 characters.",
                    "VALIDATION_ERROR",
                )
                return

            user, create_err = self.server.store.create_user(
                email=email,
                password=password,
                display_name=display_name,
                bio=bio,
                preferred_language=preferred_lang,
            )
            if create_err == "EMAIL_EXISTS" or user is None:
                self._send_error(
                    HTTPStatus.CONFLICT,
                    "An account with this email already exists. Try signing in instead.",
                    "EMAIL_EXISTS",
                )
                return

            jti = str(uuid.uuid4())
            self.server.store.record_session(jti, user["id"])
            token = create_jwt(user["id"], user["email"], jti, self.server.jwt_secret)
            self._send_json(HTTPStatus.CREATED, {"accessToken": token, "user": user})
            return

        if path == "/api/auth/login":
            body, err = self._read_json_body()
            if err or body is None:
                self._send_error(HTTPStatus.BAD_REQUEST, err or "Invalid body", "VALIDATION_ERROR")
                return

            email = str(body.get("email", "")).strip()
            password = str(body.get("password", ""))
            if not email or not password:
                self._send_error(
                    HTTPStatus.BAD_REQUEST,
                    "Email and password are required.",
                    "VALIDATION_ERROR",
                )
                return

            user = self.server.store.authenticate_user(email, password)
            if user is None:
                self._send_error(
                    HTTPStatus.UNAUTHORIZED,
                    "Invalid email or password. Please check your credentials.",
                    "INVALID_CREDENTIALS",
                )
                return

            jti = str(uuid.uuid4())
            self.server.store.record_session(jti, user["id"])
            token = create_jwt(user["id"], user["email"], jti, self.server.jwt_secret)
            self._send_json(HTTPStatus.OK, {"accessToken": token, "user": user})
            return

        if path == "/api/auth/logout":
            auth = self._authenticate_request()
            if auth is None:
                return
            _, jti = auth
            self.server.store.revoke_session(jti)
            self._send_json(HTTPStatus.OK, {"message": "Signed out successfully."})
            return

        self._send_error(HTTPStatus.NOT_FOUND, f"Endpoint '{path}' not found.", "NOT_FOUND")

    def do_PUT(self) -> None:
        path = urlparse(self.path).path.rstrip("/")

        if path == "/api/profile":
            auth = self._authenticate_request()
            if auth is None:
                return
            user_id, _ = auth
            body, err = self._read_json_body()
            if err or body is None:
                self._send_error(HTTPStatus.BAD_REQUEST, err or "Invalid body", "VALIDATION_ERROR")
                return

            display_name = str(body.get("displayName", "")).strip()
            bio = str(body.get("bio", "")).strip()[:200]
            preferred_lang = str(body.get("preferredLanguage", "EN")).strip().upper()
            if preferred_lang not in ALLOWED_LANGUAGES:
                preferred_lang = "EN"

            if len(display_name) < 2 or len(display_name) > 50:
                self._send_error(
                    HTTPStatus.BAD_REQUEST,
                    "Display name must be between 2 and 50 characters.",
                    "VALIDATION_ERROR",
                )
                return

            updated = self.server.store.update_user_profile(
                user_id=user_id,
                display_name=display_name,
                bio=bio,
                preferred_language=preferred_lang,
            )
            if updated is None:
                self._send_error(HTTPStatus.NOT_FOUND, "User profile not found.", "NOT_FOUND")
                return
            self._send_json(HTTPStatus.OK, {"user": updated})
            return

        if path == "/api/sync/snapshot":
            auth = self._authenticate_request()
            if auth is None:
                return
            user_id, _ = auth
            body, err = self._read_json_body()
            if err or body is None:
                self._send_error(HTTPStatus.BAD_REQUEST, err or "Invalid body", "VALIDATION_ERROR")
                return
            receipt = self.server.store.save_cloud_snapshot(user_id, body)
            self._send_json(HTTPStatus.OK, receipt)
            return

        self._send_error(HTTPStatus.NOT_FOUND, f"Endpoint '{path}' not found.", "NOT_FOUND")


def create_server(
    host: str = "0.0.0.0",
    port: int = 8080,
    db_path: Optional[str] = None,
    jwt_secret: Optional[bytes] = None,
) -> EngramHttpServer:
    resolved_db = db_path or os.environ.get("ENGRAM_DB_PATH", str(BASE_DIR / "engram_backend.db"))
    resolved_secret = jwt_secret or load_or_create_jwt_secret(BASE_DIR / ".engram_secret")
    store = EngramBackendStore(resolved_db)
    return EngramHttpServer((host, port), store, resolved_secret)


def main() -> None:
    host = os.environ.get("ENGRAM_HOST", "0.0.0.0")
    port = int(os.environ.get("ENGRAM_PORT", "8080"))
    server = create_server(host=host, port=port)
    print(f"Presque Vu REST Backend listening on http://{host}:{port}")
    print(f"Android Emulator base URL: http://10.0.2.2:{port}/")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nShutting down Presque Vu REST Backend...")
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
