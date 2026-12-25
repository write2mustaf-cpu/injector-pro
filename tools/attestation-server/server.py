#!/usr/bin/env python3
"""Play Integrity verdict service for Haqin Pro.

The app obtains an integrity token with Play Integrity and cannot judge it on its own: the
verdict has to come from a backend holding Google Cloud credentials. This is that backend.

Endpoint:
    POST /verify
    {"token": "...", "nonce": "...", "package": "com.haqinpro.app",
     "version_code": 27, "requested_at": 1712345678901}
    -> 200 {"verdict": "PASS" | "FAIL"}

Run:
    pip install -r requirements.txt
    GOOGLE_APPLICATION_CREDENTIALS=sa.json python3 server.py --port 8080

Set HAQIN_INTEGRITY_STUB=1 only for tests: it answers from a fixed table and talks to no one.
"""

from __future__ import annotations

import argparse
import base64
import hashlib
import json
import base64
import binascii
import os
import secrets
import sys
import threading
import time
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from typing import Any, Callable

PASS = "PASS"
FAIL = "FAIL"

PLAY_INTEGRITY_URL = "https://playintegrity.googleapis.com/v1/{package}:decodeIntegrityToken"
SCOPE = "https://www.googleapis.com/auth/playintegrity"

Decoder = Callable[[dict[str, Any], str], dict[str, Any]]

CHALLENGE_TTL_SECONDS = 300

# Synthetic digests for the offline self-test: one is the "official" signing certificate.
STUB_CERT = base64.urlsafe_b64encode(bytes(range(32))).decode().rstrip("=")
STUB_OTHER_CERT = base64.urlsafe_b64encode(bytes(range(32, 64))).decode().rstrip("=")


class NonceStore:
    """Single-use nonces with a TTL. A stolen token cannot be replayed against a consumed nonce."""

    def __init__(self, ttl: int = CHALLENGE_TTL_SECONDS, clock: Callable[[], float] = time.time) -> None:
        self._ttl = ttl
        self._clock = clock
        self._issued: dict[str, float] = {}
        self._lock = threading.Lock()

    def issue(self) -> str:
        nonce = secrets.token_hex(16)
        with self._lock:
            self._prune()
            self._issued[nonce] = self._clock() + self._ttl
        return nonce

    def consume(self, nonce: str) -> bool:
        with self._lock:
            self._prune()
            return self._issued.pop(nonce, None) is not None

    def _prune(self) -> None:
        now = self._clock()
        for nonce in [n for n, expiry in self._issued.items() if expiry <= now]:
            del self._issued[nonce]


def _b64url(raw: bytes) -> str:
    return base64.urlsafe_b64encode(raw).decode().rstrip("=")


def stub_decoder(request: dict[str, Any], token: str) -> dict[str, Any]:
    """Test double: recognises synthetic tokens and never uses the network."""
    package = request.get("package", "")
    details = {"requestPackageName": package, "nonce": request.get("nonce")}
    if token == "stub-pass":
        payload = {
            "requestDetails": details,
            "appIntegrity": {
                "appRecognitionVerdict": "PLAY_RECOGNIZED",
                "certificateSha256Digest": [STUB_CERT],
            },
            "deviceIntegrity": {"deviceRecognitionVerdict": ["MEETS_DEVICE_INTEGRITY"]},
        }
    elif token == "stub-unknown-app":
        payload = {
            "requestDetails": details,
            "appIntegrity": {
                "appRecognitionVerdict": "UNRECOGNIZED_VERSION",
                "certificateSha256Digest": [STUB_CERT],
            },
            "deviceIntegrity": {"deviceRecognitionVerdict": ["MEETS_DEVICE_INTEGRITY"]},
        }
    elif token == "stub-other-cert":
        payload = {
            "requestDetails": details,
            "appIntegrity": {
                "appRecognitionVerdict": "PLAY_RECOGNIZED",
                "certificateSha256Digest": [STUB_OTHER_CERT],
            },
            "deviceIntegrity": {"deviceRecognitionVerdict": ["MEETS_DEVICE_INTEGRITY"]},
        }
    elif token == "stub-unknown-device":
        payload = {
            "requestDetails": details,
            "appIntegrity": {
                "appRecognitionVerdict": "PLAY_RECOGNIZED",
                "certificateSha256Digest": [STUB_CERT],
            },
            "deviceIntegrity": {"deviceRecognitionVerdict": ["MEETS_BASIC_INTEGRITY"]},
        }
    else:
        raise ValueError("unknown token")
    return {"tokenPayloadExternal": payload}


def google_decoder(request: dict[str, Any], token: str) -> dict[str, Any]:
    package = request["package"]
    from google.auth.transport.requests import AuthorizedSession  # noqa: PLC0415
    from google.oauth2 import service_account  # noqa: PLC0415

    credentials_path = os.environ.get("GOOGLE_APPLICATION_CREDENTIALS")
    if not credentials_path:
        raise RuntimeError("GOOGLE_APPLICATION_CREDENTIALS is not set")
    credentials = service_account.Credentials.from_service_account_file(
        credentials_path, scopes=[SCOPE]
    )
    session = AuthorizedSession(credentials)
    response = session.post(
        PLAY_INTEGRITY_URL.format(package=package), json={"integrityToken": token}, timeout=15
    )
    if response.status_code != 200:
        raise RuntimeError(f"play integrity returned {response.status_code}")
    return response.json()


def judge(
    request: dict[str, Any],
    payload: dict[str, Any],
    expected_package: str | None = None,
    expected_certs: tuple[str, ...] = (),
) -> tuple[str, str]:
    """Turns a decoded token payload into a verdict and the field that decided it.

    The reason is returned with the verdict so an operator can see why a device failed instead of
    reading a bare FAIL.
    """
    details = payload.get("requestDetails") or {}
    package = request.get("package") or ""
    if details.get("requestPackageName") != package:
        return FAIL, "package"
    if expected_package and package != expected_package:
        return FAIL, "expected-package"

    nonce = request.get("nonce") or ""
    echoed = details.get("nonce")
    if nonce and echoed is not None and echoed != nonce:
        return FAIL, "nonce-echo"
    request_hash = details.get("requestHash")
    if request_hash and nonce:
        if request_hash != _b64url(hashlib.sha256(nonce.encode()).digest()):
            return FAIL, "request-hash"

    version = request.get("version_code")
    if version is not None and details.get("requestPackageName") == package:
        reported = (payload.get("appIntegrity") or {}).get("versionCode")
        if reported is not None and str(reported) != str(version):
            return FAIL, "version"

    app = payload.get("appIntegrity") or {}
    if expected_certs:
        presented = {_digest_hex(value) for value in app.get("certificateSha256Digest") or []}
        wanted = {_digest_hex(value) for value in expected_certs}
        if not presented & wanted:
            return FAIL, "certificate" if presented else "certificate-missing"

    app_integrity = app.get("appRecognitionVerdict")
    device = (payload.get("deviceIntegrity") or {}).get("deviceRecognitionVerdict") or []
    if app_integrity != "PLAY_RECOGNIZED":
        return FAIL, "app-recognition"
    if "MEETS_DEVICE_INTEGRITY" not in device:
        return FAIL, "device-integrity"
    return PASS, "ok"


class RateLimiter:
    """Sliding window per client address: the verdict endpoint is cheap to call, expensive to abuse."""

    def __init__(self, limit: int, window: float = 60.0, clock: Callable[[], float] = time.monotonic) -> None:
        self._limit = limit
        self._window = window
        self._clock = clock
        self._hits: dict[str, list[float]] = {}
        self._lock = threading.Lock()

    def allow(self, key: str) -> tuple[bool, int]:
        if self._limit <= 0:
            return True, 0
        now = self._clock()
        with self._lock:
            hits = [stamp for stamp in self._hits.get(key, []) if now - stamp < self._window]
            if len(hits) >= self._limit:
                retry = max(1, int(self._window - (now - hits[0])) + 1)
                self._hits[key] = hits
                return False, retry
            hits.append(now)
            self._hits[key] = hits
            return True, 0


def _digest_hex(value: str) -> str:
    """Accepts a hex or base64url SHA-256 digest and returns lowercase hex without separators."""
    cleaned = value.strip().replace(":", "").replace(" ", "")
    if len(cleaned) == 64 and all(char in "0123456789abcdefABCDEF" for char in cleaned):
        return cleaned.lower()
    padded = cleaned + "=" * (-len(cleaned) % 4)
    try:
        return base64.urlsafe_b64decode(padded).hex()
    except (ValueError, binascii.Error):
        return ""


class Handler(BaseHTTPRequestHandler):
    decoder: Decoder = staticmethod(google_decoder)
    expected_package: str | None = None
    nonces: NonceStore | None = None
    require_challenge = True
    limiter: RateLimiter | None = None
    expected_certs: tuple[str, ...] = ()

    def do_POST(self) -> None:  # noqa: N802
        if self.path == "/challenge":
            self._reply(200, {"nonce": self.nonces.issue(), "expires_in": CHALLENGE_TTL_SECONDS})
            return
        if self.path != "/verify":
            self._reply(404, {"error": "not found"})
            return
        if self.limiter is not None:
            allowed, retry_after = self.limiter.allow(self.client_address[0])
            if not allowed:
                self._reply(429, {"error": "rate limited", "verdict": FAIL}, {"Retry-After": str(retry_after)})
                return
        length = int(self.headers.get("Content-Length") or 0)
        if length <= 0 or length > 64 * 1024:
            self._reply(400, {"error": "empty or oversized body"})
            return
        try:
            request = json.loads(self.rfile.read(length))
        except (ValueError, UnicodeDecodeError):
            self._reply(400, {"error": "invalid json"})
            return
        for field in ("token", "package"):
            if not isinstance(request.get(field), str) or not request[field]:
                self._reply(400, {"error": f"missing {field}"})
                return
        if self.require_challenge:
            nonce = request.get("nonce")
            if not isinstance(nonce, str) or not self.nonces.consume(nonce):
                self._reply(200, {"verdict": FAIL, "reason": "nonce"})
                return
        try:
            decoded = self.decoder(request, request["token"])  # type: ignore[misc]
            payload = decoded.get("tokenPayloadExternal") or decoded
        except Exception as error:  # noqa: BLE001 - any failure is a verdict, not a crash
            self._reply(502, {"error": str(error), "verdict": FAIL})
            return
        verdict, reason = judge(request, payload, self.expected_package, self.expected_certs)
        self._reply(200, {"verdict": verdict, "reason": reason})

    def _reply(self, status: int, body: dict[str, Any], headers: dict[str, str] | None = None) -> None:
        raw = json.dumps(body).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        for name, value in (headers or {}).items():
            self.send_header(name, value)
        self.send_header("Content-Length", str(len(raw)))
        self.end_headers()
        self.wfile.write(raw)

    def log_message(self, fmt: str, *args: Any) -> None:
        sys.stderr.write("%s - %s\n" % (self.address_string(), fmt % args))


def build_server(
    port: int,
    decoder: Decoder,
    expected_package: str | None = None,
    require_challenge: bool = True,
    nonces: NonceStore | None = None,
    rate_limit: int = 0,
    expected_certs: tuple[str, ...] = (),
) -> ThreadingHTTPServer:
    handler = type(
        "BoundHandler",
        (Handler,),
        {
            "decoder": staticmethod(decoder),
            "expected_package": expected_package,
            "require_challenge": require_challenge,
            "nonces": nonces or NonceStore(),
            "limiter": RateLimiter(rate_limit) if rate_limit else None,
            "expected_certs": expected_certs,
        },
    )
    return ThreadingHTTPServer(("0.0.0.0", port), handler)


def _post(port: int, path: str, body: dict[str, Any]) -> tuple[int, dict[str, Any]]:
    request = urllib.request.Request(
        f"http://127.0.0.1:{port}{path}",
        data=json.dumps(body).encode(),
        headers={"Content-Type": "application/json"},
    )
    try:
        with urllib.request.urlopen(request, timeout=10) as response:
            return response.status, json.loads(response.read())
    except urllib.error.HTTPError as error:
        return error.code, json.loads(error.read())


def self_test() -> int:
    nonces = NonceStore()
    cert_nonces = NonceStore()
    limited_nonces = NonceStore()
    server = build_server(0, stub_decoder, expected_package="com.haqinpro.app", nonces=nonces)
    port = server.server_address[1]
    threading.Thread(target=server.serve_forever, daemon=True).start()
    try:
        base = {"package": "com.haqinpro.app", "version_code": 27, "requested_at": 1}

        status, body = _post(port, "/challenge", {})
        issued = body.get("nonce")
        cases = [
            ("issued nonce, good token", {"token": "stub-pass", "nonce": issued, **base}, 200, PASS, "ok"),
            ("replay of the same nonce", {"token": "stub-pass", "nonce": issued, **base}, 200, FAIL, "nonce"),
            ("nonce the server never issued", {"token": "stub-pass", "nonce": "ab" * 16, **base}, 200, FAIL, "nonce"),
            ("empty nonce", {"token": "stub-pass", "nonce": "", **base}, 200, FAIL),
            ("missing package", {"token": "stub-pass", "nonce": nonces.issue(), "version_code": 27}, 400, None),
            ("unknown app", {"token": "stub-unknown-app", "nonce": nonces.issue(), **base}, 200, FAIL, "app-recognition"),
            ("weak device", {"token": "stub-unknown-device", "nonce": nonces.issue(), **base}, 200, FAIL, "device-integrity"),
            ("other package", {"token": "stub-pass", "nonce": nonces.issue(), **{**base, "package": "com.example.other"}}, 200, FAIL, "expected-package"),
            ("undecodable token", {"token": "nope", "nonce": nonces.issue(), **base}, 502, FAIL),
        ]
        failures = 0
        if not isinstance(issued, str) or len(issued) != 32:
            print(f"FAIL /challenge returned {issued!r}")
            failures += 1
        else:
            print(f"ok   /challenge issued a 32-digit nonce ({status})")
        for case in cases:
            label, payload, expected_status, expected_verdict = case[:4]
            expected_reason = case[4] if len(case) > 4 else None
            status, answer = _post(port, "/verify", payload)
            verdict = answer.get("verdict")
            reason = answer.get("reason")
            ok = (
                status == expected_status
                and (expected_verdict is None or verdict == expected_verdict)
                and (expected_reason is None or reason == expected_reason)
            )
            print(f"{'ok  ' if ok else 'FAIL'} {label:32} status={status} verdict={verdict} reason={reason}")
            failures += 0 if ok else 1
    finally:
        server.shutdown()
        server.server_close()

    certs = build_server(
        0,
        stub_decoder,
        expected_package="com.haqinpro.app",
        expected_certs=(STUB_CERT,),
        nonces=cert_nonces,
    )
    cert_port = certs.server_address[1]
    threading.Thread(target=certs.serve_forever, daemon=True).start()
    try:
        for token, expected, reason in (("stub-pass", PASS, "ok"), ("stub-other-cert", FAIL, "certificate")):
            status, answer = _post(cert_port, "/verify", {"token": token, "nonce": cert_nonces.issue(), **base})
            ok = status == 200 and answer.get("verdict") == expected and answer.get("reason") == reason
            print(
                f"{'ok  ' if ok else 'FAIL'} {('certificate digest ' + expected).ljust(32)}"
                f" status={status} verdict={answer.get('verdict')} reason={answer.get('reason')}"
            )
            failures += 0 if ok else 1
    finally:
        certs.shutdown()
        certs.server_close()

    limited = build_server(
        0,
        stub_decoder,
        expected_package="com.haqinpro.app",
        rate_limit=2,
        nonces=limited_nonces,
    )
    limited_port = limited.server_address[1]
    threading.Thread(target=limited.serve_forever, daemon=True).start()
    try:
        codes = [
            _post(limited_port, "/verify", {"token": "stub-pass", "nonce": limited_nonces.issue(), **base})[0]
            for _ in range(3)
        ]
        ok = codes[:2] == [200, 200] and codes[2] == 429
        print(f"{'ok  ' if ok else 'FAIL'} {'rate limit returns 429':32} statuses={codes}")
        failures += 0 if ok else 1
    finally:
        limited.shutdown()
        limited.server_close()

    optional = build_server(0, stub_decoder, expected_package="com.haqinpro.app", require_challenge=False)
    port = optional.server_address[1]
    threading.Thread(target=optional.serve_forever, daemon=True).start()
    try:
        status, answer = _post(port, "/verify", {"token": "stub-pass", "nonce": "cd" * 16, **base})
        ok = status == 200 and answer.get("verdict") == PASS
        print(f"{'ok  ' if ok else 'FAIL'} {'optional mode accepts a local nonce':32} status={status} verdict={answer.get('verdict')}")
        failures += 0 if ok else 1
    finally:
        optional.shutdown()
        optional.server_close()
    return 1 if failures else 0


def main() -> int:
    parser = argparse.ArgumentParser(description="Play Integrity verdict service")
    parser.add_argument("--port", type=int, default=int(os.environ.get("PORT", "8080")))
    parser.add_argument("--package", default=os.environ.get("HAQIN_PACKAGE"), help="expected package name")
    parser.add_argument("--self-test", action="store_true", help="run the offline checks and exit")
    parser.add_argument(
        "--cert-sha256",
        action="append",
        default=[],
        help="expected signing certificate SHA-256 (hex or base64url); repeat for several",
    )
    parser.add_argument(
        "--rate-limit",
        type=int,
        default=int(os.environ.get("HAQIN_RATE_LIMIT", "30")),
        help="verdict requests per minute per client address; 0 disables",
    )
    parser.add_argument(
        "--challenge-mode",
        choices=("required", "optional"),
        default=os.environ.get("HAQIN_CHALLENGE_MODE", "required"),
        help="required: only server-issued single-use nonces are accepted",
    )
    args = parser.parse_args()
    if args.self_test:
        return self_test()
    decoder: Decoder = stub_decoder if os.environ.get("HAQIN_INTEGRITY_STUB") == "1" else google_decoder
    if decoder is stub_decoder:
        print("WARNING: stub mode active, verdicts are not real", file=sys.stderr)
    server = build_server(
        args.port,
        decoder,
        args.package,
        require_challenge=args.challenge_mode == "required",
        rate_limit=args.rate_limit,
        expected_certs=tuple(args.cert_sha256),
    )
    print(f"listening on 0.0.0.0:{server.server_address[1]}", file=sys.stderr)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
