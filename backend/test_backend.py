#!/usr/bin/env python3
"""
Automated end-to-end tests for Presque Vu (Engram) REST Backend.
Verifies registration, validation, duplicate handling, login, JWT auth enforcement,
remote profile retrieval & updates, cloud palace snapshot sync/restore, and logout revocation.
"""

from __future__ import annotations

import json
import os
import tempfile
import threading
import unittest
import urllib.error
import urllib.request
from pathlib import Path

from server import create_server


class PresqueVuBackendTest(unittest.TestCase):
    def setUp(self) -> None:
        os.environ["ENGRAM_QUIET_LOGS"] = "1"
        self._tmp_dir = tempfile.TemporaryDirectory()
        db_path = str(Path(self._tmp_dir.name) / "test_engram.db")
        self.server = create_server(
            host="127.0.0.1",
            port=0,
            db_path=db_path,
            jwt_secret=b"unit-test-ephemeral-signing-key",
        )
        self.port = self.server.server_address[1]
        self.base_url = f"http://127.0.0.1:{self.port}"
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()

    def tearDown(self) -> None:
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=3)
        self._tmp_dir.cleanup()

    def _request(
        self,
        method: str,
        path: str,
        payload: dict | None = None,
        token: str | None = None,
    ) -> tuple[int, dict]:
        headers = {"Content-Type": "application/json"}
        if token:
            headers["Authorization"] = f"Bearer {token}"
        data = json.dumps(payload).encode("utf-8") if payload is not None else None
        req = urllib.request.Request(
            f"{self.base_url}{path}",
            data=data,
            headers=headers,
            method=method,
        )
        try:
            with urllib.request.urlopen(req) as resp:
                return resp.status, json.loads(resp.read().decode("utf-8"))
        except urllib.error.HTTPError as err:
            return err.code, json.loads(err.read().decode("utf-8"))

    def test_health_endpoint(self) -> None:
        status, body = self._request("GET", "/api/health")
        self.assertEqual(status, 200)
        self.assertEqual(body["status"], "ok")

    def test_full_auth_profile_sync_and_logout_lifecycle(self) -> None:
        # 1. Protected routes reject unauthenticated calls with 401
        status, _ = self._request("GET", "/api/profile")
        self.assertEqual(status, 401)
        status, _ = self._request("GET", "/api/sync/snapshot")
        self.assertEqual(status, 401)

        # 2. Registration validates fields
        status, body = self._request(
            "POST",
            "/api/auth/register",
            {"email": "bad-email", "password": "short", "displayName": "A"},
        )
        self.assertEqual(status, 400)
        self.assertEqual(body["code"], "VALIDATION_ERROR")

        # 3. Valid registration creates account & returns JWT token
        status, reg_body = self._request(
            "POST",
            "/api/auth/register",
            {
                "email": "architect@palace.example",
                "password": "StrongPassword123",
                "displayName": "Memory Architect",
                "bio": "Building spatial loci",
                "preferredLanguage": "KZ",
            },
        )
        self.assertEqual(status, 201)
        token = reg_body["accessToken"]
        self.assertTrue(len(token) > 20)
        self.assertEqual(reg_body["user"]["displayName"], "Memory Architect")
        self.assertEqual(reg_body["user"]["preferredLanguage"], "KZ")

        # 4. Duplicate registration returns 409 Conflict
        status, dup_body = self._request(
            "POST",
            "/api/auth/register",
            {
                "email": "architect@palace.example",
                "password": "StrongPassword123",
                "displayName": "Duplicate User",
            },
        )
        self.assertEqual(status, 409)
        self.assertEqual(dup_body["code"], "EMAIL_EXISTS")

        # 5. Profile retrieval & update
        status, prof_body = self._request("GET", "/api/profile", token=token)
        self.assertEqual(status, 200)
        self.assertEqual(prof_body["user"]["email"], "architect@palace.example")

        status, upd_body = self._request(
            "PUT",
            "/api/profile",
            {
                "displayName": "Grand Archivist",
                "bio": "Multilingual writer & mnemonist",
                "preferredLanguage": "EN",
            },
            token=token,
        )
        self.assertEqual(status, 200)
        self.assertEqual(upd_body["user"]["displayName"], "Grand Archivist")
        self.assertEqual(upd_body["user"]["preferredLanguage"], "EN")

        # 6. Initial snapshot reports hasSnapshot=False
        status, empty_snap = self._request("GET", "/api/sync/snapshot", token=token)
        self.assertEqual(status, 200)
        self.assertFalse(empty_snap["hasSnapshot"])

        # 7. Upload snapshot and fetch back
        snapshot_payload = {
            "constants": [{"id": "c-1", "title": "Door Code", "secretValue": "4829#"}],
            "lexicon": [{"id": "l-1", "title": "Gate", "phrase": "C-beams glitter"}],
            "palaceRooms": [{"id": "r-1", "name": "Entry Hall"}],
            "palaceLinks": [{"roomId": "r-1", "nodeId": "c-1", "nodeType": "CONSTANT"}],
            "recallSessions": [{"id": "s-1", "totalCards": 2, "correctCount": 2}],
        }
        status, sync_receipt = self._request("PUT", "/api/sync/snapshot", snapshot_payload, token=token)
        self.assertEqual(status, 200)
        self.assertEqual(sync_receipt["cloudStats"]["constantsCount"], 1)
        self.assertEqual(sync_receipt["cloudStats"]["palaceRoomsCount"], 1)

        status, pulled_snap = self._request("GET", "/api/sync/snapshot", token=token)
        self.assertEqual(status, 200)
        self.assertTrue(pulled_snap["hasSnapshot"])
        self.assertEqual(len(pulled_snap["constants"]), 1)
        self.assertEqual(pulled_snap["constants"][0]["title"], "Door Code")

        # 8. Logout revokes token immediately
        status, _ = self._request("POST", "/api/auth/logout", token=token)
        self.assertEqual(status, 200)

        status, revoked_body = self._request("GET", "/api/profile", token=token)
        self.assertEqual(status, 401)
        self.assertEqual(revoked_body["code"], "SESSION_REVOKED")

        # 9. Wrong password rejected; correct login succeeds with fresh token
        status, _ = self._request(
            "POST",
            "/api/auth/login",
            {"email": "architect@palace.example", "password": "WrongPassword!"},
        )
        self.assertEqual(status, 401)

        status, login_body = self._request(
            "POST",
            "/api/auth/login",
            {"email": "architect@palace.example", "password": "StrongPassword123"},
        )
        self.assertEqual(status, 200)
        self.assertEqual(login_body["user"]["cloudStats"]["lexiconCount"], 1)


if __name__ == "__main__":
    unittest.main()
