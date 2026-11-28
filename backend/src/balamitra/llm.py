"""Thin wrapper around the Amazon Bedrock Converse API.

* Model ID comes from the BEDROCK_MODEL_ID environment variable.
* Instructions are sent inside the user turn (not the `system` field), because
  some open-weight models on Bedrock (e.g. Gemma) do not accept a system role.
* Output must be a single JSON object; code fences are stripped.
* Any Bedrock or parsing failure raises LLMError -> the handler returns 503 and
  the app falls back to its offline rule-based parser.
"""
from __future__ import annotations

import json
import os
import re
import time

DEFAULT_MODEL_ID = "google.gemma-3-27b-it"

_client = None


class LLMError(Exception):
    """Bedrock unavailable, throttled, or returned unusable output."""


def model_id() -> str:
    return os.environ.get("BEDROCK_MODEL_ID", DEFAULT_MODEL_ID)


def _get_client():
    global _client
    if _client is None:
        import boto3  # imported lazily so unit tests don't need AWS
        from botocore.config import Config

        _client = boto3.client(
            "bedrock-runtime",
            config=Config(connect_timeout=3, read_timeout=20,
                          retries={"max_attempts": 2, "mode": "standard"}),
        )
    return _client


def warm() -> None:
    """Create the boto3 client during the Lambda init phase (faster cold starts)."""
    if os.environ.get("AWS_LAMBDA_FUNCTION_NAME"):
        try:
            _get_client()
        except Exception:
            pass


def set_client(client) -> None:
    """Inject a fake client (tests)."""
    global _client
    _client = client


_FENCE_RE = re.compile(r"^```(?:json)?\s*|\s*```$", re.MULTILINE)


def parse_json_object(text: str) -> dict:
    """Extract the first JSON object from model text."""
    cleaned = _FENCE_RE.sub("", (text or "").strip())
    try:
        obj = json.loads(cleaned)
    except json.JSONDecodeError:
        start, end = cleaned.find("{"), cleaned.rfind("}")
        if start == -1 or end <= start:
            raise LLMError("model returned no JSON object")
        try:
            obj = json.loads(cleaned[start:end + 1])
        except json.JSONDecodeError as e:
            raise LLMError(f"model returned invalid JSON: {e.msg}") from None
    if not isinstance(obj, dict):
        raise LLMError("model JSON is not an object")
    return obj


def converse_json(prompt: str, max_tokens: int = 400, temperature: float = 0.2) -> tuple[dict, dict]:
    """Send one prompt, return (parsed_json, meta). meta has model_id, latency, tokens."""
    mid = model_id()
    t0 = time.monotonic()
    try:
        resp = _get_client().converse(
            modelId=mid,
            messages=[{"role": "user", "content": [{"text": prompt}]}],
            inferenceConfig={"maxTokens": max_tokens, "temperature": temperature},
        )
    except Exception as e:  # botocore ClientError, timeouts, etc.
        raise LLMError(f"bedrock call failed: {type(e).__name__}") from None
    try:
        text = resp["output"]["message"]["content"][0]["text"]
    except (KeyError, IndexError, TypeError):
        raise LLMError("unexpected Bedrock response shape") from None
    usage = resp.get("usage", {})
    meta = {
        "provider": "amazon-bedrock",
        "model_id": mid,
        "model_latency_ms": resp.get("metrics", {}).get("latencyMs",
                                                        int((time.monotonic() - t0) * 1000)),
        "input_tokens": usage.get("inputTokens"),
        "output_tokens": usage.get("outputTokens"),
        "stop_reason": resp.get("stopReason"),
    }
    return parse_json_object(text), meta


warm()
