import json
from decimal import Decimal

import pytest

from balamitra import aggregates as agg
from balamitra import llm
from balamitra.http import BadRequest
from handlers import aggregates as h
from handlers import connect_dots


def counts(children=20, waz=(1, 2, 15, 2, 0)):
    band = dict(zip(agg.BANDS, waz))
    normal = dict(zip(agg.BANDS, (0, 0, children, 0, 0)))
    return {"children": children, "waz": band, "haz": normal, "whz": normal,
            "observations_by_domain": {"MOTOR": 6, "LANGUAGE_COGNITIVE": 3, "SOCIO_EMOTIONAL": 9, "SELF_CARE": 7}}


# ---------- suppression ----------

def test_cells_under_five_are_suppressed():
    s = agg.suppress(agg.validate_counts(counts()))
    assert s["children"] == 20
    assert s["waz"]["severe_low"] == "<5" and s["waz"]["moderate_low"] == "<5"
    assert s["waz"]["normal"] == 15
    assert s["observations_by_domain"]["LANGUAGE_COGNITIVE"] == "<5"


def test_secondary_suppression_when_only_one_cell_hidden():
    g = agg.suppress_group({"a": 3, "b": 9, "c": 12})
    # only 'a' is under 5, so the smallest other cell ('b') is hidden too
    assert g == {"a": "<5", "b": "<5", "c": 12}
    assert agg.suppress_group({"a": 7, "b": 9}) == {"a": 7, "b": 9}


def test_no_unsuppressed_cell_below_threshold_anywhere():
    view = agg.dashboard_view([
        {"centre_id": "AWC-SHB-01", "mandal": "Shamshabad", "period": "2026-11", "counts": agg.validate_counts(counts())},
        {"centre_id": "AWC-SHB-02", "mandal": "Shamshabad", "period": "2026-11", "counts": agg.validate_counts(counts(8, (0, 1, 6, 1, 0)))},
    ])

    def walk(x):
        if isinstance(x, dict):
            for v in x.values():
                yield from walk(v)
        elif isinstance(x, list):
            for v in x:
                yield from walk(v)
        elif isinstance(x, int) and not isinstance(x, bool):
            yield x
    shown = [c["counts"] for c in view["centres"]] + [m["counts"] for m in view["mandals"]] + [view["total"]]
    for block in shown:
        assert all(n >= 5 for n in walk(block)), block   # every visible count is 5 or more
    assert view["mandals"][0]["counts"]["children"] == 28
    assert view["total"]["waz"]["severe_low"] == "<5"


def test_validate_counts_rejects_bad_input():
    with pytest.raises(BadRequest):
        agg.validate_counts({"children": -1})
    bad = counts()
    bad["waz"]["normal"] = 99  # does not add up to children
    with pytest.raises(BadRequest):
        agg.validate_counts(bad)
    with pytest.raises(BadRequest):
        agg.validate_period("Nov 2026")


# ---------- handlers (fake DynamoDB + fake JWT claims) ----------

class FakeTable:
    def __init__(self):
        self.items = {}

    def put_item(self, Item):
        self.items[(Item["centre_id"], Item["period"])] = json.loads(json.dumps(Item), parse_int=Decimal)

    def scan(self, **_):
        return {"Items": list(self.items.values())}

    def query(self, KeyConditionExpression):
        centre = KeyConditionExpression.get_expression()["values"][1]
        return {"Items": [v for (c, _), v in self.items.items() if c == centre]}


def ev(body=None, groups="worker", centre="AWC-SHB-01", qs=None):
    claims = {"cognito:groups": f"[{groups}]", "custom:centre_id": centre, "custom:mandal": "Shamshabad"}
    e = {"requestContext": {"requestId": "r1", "authorizer": {"jwt": {"claims": claims}}},
         "queryStringParameters": qs}
    if body is not None:
        e["body"] = json.dumps(body)
    return e


@pytest.fixture()
def table():
    t = FakeTable()
    h.set_table(t)
    yield t
    h.set_table(None)


def run(fn, e):
    r = fn(e, None)
    return r["statusCode"], json.loads(r["body"])


def test_worker_syncs_own_centre_only(table):
    s, b = run(h.sync_handler, ev({"period": "2026-11", "counts": counts()}))
    assert s == 200 and b["stored"]["centre_id"] == "AWC-SHB-01"
    s, _ = run(h.sync_handler, ev({"period": "2026-11", "centre_id": "AWC-CHV-02", "counts": counts()}))
    assert s == 403
    s, _ = run(h.sync_handler, ev({"period": "2026-11", "counts": counts()}, groups="supervisor"))
    assert s == 403


def test_dashboard_roles(table):
    run(h.sync_handler, ev({"period": "2026-11", "counts": counts()}))
    run(h.sync_handler, ev({"period": "2026-11", "counts": counts()}, centre="AWC-SHB-02"))
    s, b = run(h.dashboard_handler, ev(groups="supervisor"))
    assert s == 200 and b["role"] == "supervisor" and len(b["centres"]) == 2
    assert b["total"]["children"] == 40 and b["synthetic_demo_data"]
    s, b = run(h.dashboard_handler, ev(groups="worker", centre="AWC-SHB-02"))
    assert s == 200 and [c["centre_id"] for c in b["centres"]] == ["AWC-SHB-02"]
    s, _ = run(h.dashboard_handler, ev(groups="parents"))
    assert s == 403


# ---------- connect the dots ----------

class FakeBedrock:
    def __init__(self, text):
        self.text = text

    def converse(self, **_):
        return {"output": {"message": {"content": [{"text": self.text}]}}, "usage": {}, "metrics": {"latencyMs": 900}}


def test_connect_dots_requires_evidence_and_is_guardrailed():
    llm.set_client(FakeBedrock(json.dumps({
        "patterns": [{"summary": "<CHILD> often plays alone; may be autistic.", "evidence": [1, 3, 99]},
                     {"summary": "Unsupported claim", "evidence": []}],
        "suggestion": {"activity": "Ball rolling in pairs", "why": "Builds turn-taking (#1, #3)", "domain": "SOCIO_EMOTIONAL"},
        "alternatives": ["Kitchen pretend play", "Group rhyme"]})))
    try:
        r = connect_dots.handler({"body": json.dumps({
            "language": "en", "child": {"age_months": 40, "sex": "F"},
            "history": [{"days_ago": 21, "foods": ["Rice"], "observation": "Stayed alone during group play", "domain": "SOCIO_EMOTIONAL"},
                        {"days_ago": 14, "foods": ["Egg"], "observation": "Named 3 colours", "domain": "LANGUAGE_COGNITIVE"},
                        {"days_ago": 7, "foods": [], "observation": "Cried when mother Padma left", "domain": "SOCIO_EMOTIONAL"}]}),
            "requestContext": {"requestId": "c1"}}, None)
    finally:
        llm.set_client(None)
    b = json.loads(r["body"])
    assert r["statusCode"] == 200
    assert len(b["patterns"]) == 1 and b["patterns"][0]["evidence"] == [1, 3]
    assert "autistic" not in b["patterns"][0]["summary"]
    assert b["suggestion"]["domain"] == "SOCIO_EMOTIONAL" and len(b["alternatives"]) == 2
