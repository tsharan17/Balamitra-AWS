"""Load the SYNTHETIC centre aggregates (data/synthetic/centre_aggregates.json) into DynamoDB.
Usage: python scripts/seed_aggregates.py <table-name>   (credentials from the environment)
"""
import json
import os
import sys
import time

import boto3

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "backend", "src"))
from balamitra.aggregates import validate_counts  # noqa: E402

table = boto3.resource("dynamodb").Table(sys.argv[1])
data = json.load(open(os.path.join(ROOT, "data", "synthetic", "centre_aggregates.json"), encoding="utf-8"))
assert data.get("synthetic") is True, "refusing to seed non-synthetic data"
with table.batch_writer() as batch:
    for c in data["centres"]:
        batch.put_item(Item={"centre_id": c["centre_id"], "period": c["period"], "mandal": c["mandal"],
                             "counts": validate_counts(c["counts"]), "updated_at": int(time.time()),
                             "synthetic": True})
print(f"Seeded {len(data['centres'])} synthetic centre rows into {sys.argv[1]}")
