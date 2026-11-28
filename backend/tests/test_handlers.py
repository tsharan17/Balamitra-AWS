import json

import pytest

from balamitra import llm
from handlers import extract, parent


class FakeBedrock:
    def __init__(self, text=None, exc=None):
        self.text, self.exc, self.calls = text, exc, []

    def converse(self, **kwargs):
        self.calls.append(kwargs)
        if self.exc:
            raise self.exc
        return {"output": {"message": {"content": [{"text": self.text}]}},
                "usage": {"inputTokens": 100, "outputTokens": 50},
                "metrics": {"latencyMs": 420}, "stopReason": "end_turn"}


def event(body):
    return {"body": json.dumps(body, ensure_ascii=False),
            "requestContext": {"requestId": "req-123"}}


@pytest.fixture(autouse=True)
def _reset():
    yield
    llm.set_client(None)


def call(fn, body):
    r = fn(event(body), None)
    return r["statusCode"], json.loads(r["body"])


def test_extract_happy_path_and_privacy(capsys):
    fake = FakeBedrock('```json\n{"foods":["rice","dal"],"weight_kg":12.4,"height_cm":94,'
                       '"observations":[{"text_en":"Stacked 6 blocks","text_local":"6 బ్లాకులు పేర్చాడు",'
                       '"domain":"MOTOR"}],"primary_domain":"MOTOR","confidence":0.9}\n```')
    llm.set_client(fake)
    status, body = call(extract.handler, {
        "language": "te",
        "transcript": "<CHILD> అన్నం పప్పు తిన్నాడు. బరువు 12.4 కిలోలు. అమ్మ నంబర్ 9876543210",
        "child": {"pid": "p_abc12345", "age_months": 40, "sex": "M"},
    })
    assert status == 200
    rec = body["record"]
    assert rec["weight_kg"] == 12.4 and rec["height_cm"] is None   # height not spoken
    assert rec["foods"] == ["Rice", "Dal"]
    assert body["engine"]["provider"] == "amazon-bedrock"
    # WHO z-score computed server-side from the spoken weight + de-identified age/sex
    assert body["growth"]["waz"] is not None and body["growth"]["haz"] is None
    assert body["growth"]["standard"].startswith("WHO")
    # phone number never reached the model
    sent = fake.calls[0]["messages"][0]["content"][0]["text"]
    assert "9876543210" not in sent and "<PHONE>" in sent
    # logs contain no transcript / model text
    logs = capsys.readouterr().out
    assert "అన్నం" not in logs and "Stacked" not in logs and "req-123" in logs


def test_extract_bedrock_failure_returns_503():
    llm.set_client(FakeBedrock(exc=RuntimeError("throttled")))
    status, body = call(extract.handler, {"language": "en", "transcript": "ate rice"})
    assert status == 503 and body["fallback"] == "offline_rule_based"


def test_extract_bad_json_returns_503():
    llm.set_client(FakeBedrock("sorry, I cannot"))
    status, _ = call(extract.handler, {"language": "en", "transcript": "ate rice"})
    assert status == 503


def test_extract_rejects_identifying_child_fields():
    llm.set_client(FakeBedrock("{}"))
    status, _ = call(extract.handler, {"language": "en", "transcript": "x",
                                       "child": {"name": "Ravi"}})
    assert status == 400


def test_extract_validates_language_and_length():
    assert call(extract.handler, {"language": "fr", "transcript": "x"})[0] == 400
    assert call(extract.handler, {"language": "en", "transcript": "x" * 2000})[0] == 400


def test_parent_message_guardrailed():
    llm.set_client(FakeBedrock('{"message":"<CHILD> may be autistic but ate well.",'
                               '"home_tip":"Play with spoons."}'))
    status, body = call(parent.handler, {
        "language": "en",
        "record": {"age_months": 40, "foods": ["Rice"], "observations": ["stacked blocks"],
                   "growth_status": "normal"},
    })
    assert status == 200
    assert "autistic" not in body["message"] and body["guardrail"]["rewrites"] == 1
    assert "<CHILD>" in body["message"] and body["safety_notice"]


def test_parent_review_note_is_deterministic():
    llm.set_client(FakeBedrock('{"message":"<CHILD> ate well.","home_tip":"Sing."}'))
    _, body = call(parent.handler, {"language": "te", "record": {
        "foods": ["Egg"], "growth_status": "needs_review"}})
    assert body["message"].endswith(parent.REVIEW_NOTE["te"])
    _, body = call(parent.handler, {"language": "te", "record": {
        "foods": ["Egg"], "growth_status": "normal"}})
    assert parent.REVIEW_NOTE["te"] not in body["message"]


def test_parent_needs_content_and_handles_failure():
    assert call(parent.handler, {"language": "te", "record": {}})[0] == 400
    llm.set_client(FakeBedrock(exc=TimeoutError()))
    status, body = call(parent.handler, {"language": "te", "record": {"foods": ["Egg"]}})
    assert status == 503 and body["fallback"] == "offline_template"
