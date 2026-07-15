#!/usr/bin/env python3
"""
Mints a test HS256 JWT for manually calling the Account Service directly
(bypassing the Gateway) during local testing. No dependencies beyond the
standard library.

Usage:
    python3 scripts/generate-test-token.py [secret]

    secret  defaults to the dev secret baked into application.yml
            (JWT_INTERNAL_SECRET's default) - pass your own if you've
            overridden it. Must match event-gateway's secret in a real
            end-to-end setup.
"""
import base64
import hashlib
import hmac
import json
import sys
import time

DEFAULT_SECRET = "dev-only-internal-shared-secret-change-me-32bytes+"
AUDIENCE = "account-service"


def b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode()


def main():
    secret = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_SECRET

    header = {"alg": "HS256", "typ": "JWT"}
    now = int(time.time())
    payload = {
        "iss": "test-client",
        "sub": "test-client",
        "aud": [AUDIENCE],
        "scope": "internal:accounts",
        "iat": now,
        "exp": now + 3600,
    }

    signing_input = f"{b64url(json.dumps(header).encode())}.{b64url(json.dumps(payload).encode())}"
    signature = hmac.new(secret.encode(), signing_input.encode(), hashlib.sha256).digest()
    token = f"{signing_input}.{b64url(signature)}"

    print(token)


if __name__ == "__main__":
    main()
