"""Centre aggregates (Cognito-protected).

POST /v1/sync/aggregates     (group: worker)      store this month's counts for the worker's own centre
GET  /v1/dashboard/aggregates (worker or supervisor) suppressed counts; workers see only their centre

Stored items contain counts only: no names, no ids, no free text.
"""
import os
import time
from decimal import Decimal

from balamitra import aggregates as agg
from balamitra.http import BadRequest, api_handler, claims

_table = None


def table():
    global _table
    if _table is None:
        import boto3
        _table = boto3.resource("dynamodb").Table(os.environ["AGGREGATES_TABLE"])
    return _table


def set_table(t) -> None:
    global _table
    _table = t


def _groups(c: dict) -> set:
    g = c.get("cognito:groups") or ""
    if isinstance(g, list):
        return set(g)
    return set(g.strip("[]").replace(",", " ").split())


def _plain(v):
    """DynamoDB returns Decimals; convert back to int."""
    if isinstance(v, dict):
        return {k: _plain(x) for k, x in v.items()}
    if isinstance(v, list):
        return [_plain(x) for x in v]
    if isinstance(v, Decimal):
        return int(v)
    return v


@api_handler("POST /v1/sync/aggregates")
def sync_handler(body, event):
    c = claims(event)
    if "worker" not in _groups(c):
        return 403, {"error": "forbidden", "message": "only workers sync centre counts"}, {}
    centre = c.get("custom:centre_id")
    if not centre or not agg.CENTRE_RE.match(centre):
        return 403, {"error": "forbidden", "message": "user has no centre"}, {}
    if body.get("centre_id") not in (None, centre):
        return 403, {"error": "forbidden", "message": "workers can only sync their own centre"}, {}
    period = agg.validate_period(body.get("period"))
    counts = agg.validate_counts(body.get("counts"))
    table().put_item(Item={
        "centre_id": centre, "period": period, "mandal": c.get("custom:mandal") or "Unknown",
        "counts": counts, "updated_at": int(time.time()),
    })
    return 200, {"stored": {"centre_id": centre, "period": period, "children": counts["children"]}}, {}


@api_handler("GET /v1/dashboard/aggregates")
def dashboard_handler(body, event):
    c = claims(event)
    groups = _groups(c)
    if not groups & {"worker", "supervisor"}:
        return 403, {"error": "forbidden"}, {}
    qs = event.get("queryStringParameters") or {}
    period = qs.get("period")
    if period:
        agg.validate_period(period)

    if "supervisor" in groups:
        items, kwargs = [], {}
        while True:  # small table: a scan is fine at centre scale
            page = table().scan(**kwargs)
            items += page.get("Items", [])
            if "LastEvaluatedKey" not in page:
                break
            kwargs["ExclusiveStartKey"] = page["LastEvaluatedKey"]
        role = "supervisor"
    else:
        centre = c.get("custom:centre_id")
        if not centre:
            raise BadRequest("user has no centre")
        from boto3.dynamodb.conditions import Key
        items = table().query(KeyConditionExpression=Key("centre_id").eq(centre)).get("Items", [])
        role = "worker"

    items = [_plain(i) for i in items]
    periods = sorted({i["period"] for i in items})
    chosen = period or (periods[-1] if periods else None)
    rows = [i for i in items if i["period"] == chosen]
    return 200, {"role": role, "period": chosen, "periods": periods, "synthetic_demo_data": True,
                 **agg.dashboard_view(rows)}, {"rows": len(rows)}
