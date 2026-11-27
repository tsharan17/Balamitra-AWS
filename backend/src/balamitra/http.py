"""HTTP helpers shared by all Lambda handlers (API Gateway HTTP API, payload v2).

Logging rule: we log ONLY request id, route, status, latency and engine
metadata. Request bodies, transcripts and model output are never logged.
"""
from __future__ import annotations

import base64
import functools
import json
import time

MAX_BODY_BYTES = 16 * 1024


class BadRequest(Exception):
    def __init__(self, message: str, status: int = 400):
        super().__init__(message)
        self.status = status


def parse_body(event: dict) -> dict:
    raw = event.get("body") or ""
    if event.get("isBase64Encoded"):
        try:
            raw = base64.b64decode(raw).decode("utf-8")
        except Exception:
            raise BadRequest("body is not valid base64/utf-8")
    if len(raw.encode("utf-8")) > MAX_BODY_BYTES:
        raise BadRequest("body too large", 413)
    try:
        body = json.loads(raw) if raw else {}
    except json.JSONDecodeError:
        raise BadRequest("body is not valid JSON")
    if not isinstance(body, dict):
        raise BadRequest("body must be a JSON object")
    return body


def response(status: int, body: dict) -> dict:
    return {
        "statusCode": status,
        "headers": {"content-type": "application/json; charset=utf-8",
                    "cache-control": "no-store"},
        "body": json.dumps(body, ensure_ascii=False),
    }


def log_line(**fields) -> None:
    print(json.dumps(fields, ensure_ascii=True))


def api_handler(route: str):
    """Wrap a function (body, event) -> (status, payload, log_extra)."""
    def deco(fn):
        @functools.wraps(fn)
        def wrapper(event, context):
            t0 = time.monotonic()
            request_id = (event.get("requestContext") or {}).get("requestId") or \
                getattr(context, "aws_request_id", "local")
            extra = {}
            try:
                body = parse_body(event) if event.get("body") is not None else {}
                status, payload, extra = fn(body, event)
            except BadRequest as e:
                status, payload = e.status, {"error": "bad_request", "message": str(e)}
            except Exception as e:  # never leak internals or inputs
                status, payload = 500, {"error": "internal_error"}
                extra = {"exception": type(e).__name__}
            payload.setdefault("request_id", request_id)
            log_line(request_id=request_id, route=route, status=status,
                     latency_ms=int((time.monotonic() - t0) * 1000), **(extra or {}))
            return response(status, payload)
        return wrapper
    return deco


def claims(event: dict) -> dict:
    """JWT claims from the Cognito authorizer (empty for public routes)."""
    return (((event.get("requestContext") or {}).get("authorizer") or {})
            .get("jwt") or {}).get("claims") or {}
