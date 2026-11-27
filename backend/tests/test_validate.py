import pytest

from balamitra.http import BadRequest
from balamitra.validate import child_context, normalize_extraction


def test_spoken_weight_kept():
    r = normalize_extraction({"weight_kg": 12.4}, "<CHILD> weight 12.4 kg today")
    assert r["weight_kg"] == 12.4


def test_hallucinated_weight_dropped():
    # weight never mentioned -> any number from the model is dropped
    assert normalize_extraction({"weight_kg": 12.8}, "<CHILD> ate rice")["weight_kg"] is None
    # digits present but different value -> dropped
    assert normalize_extraction({"weight_kg": 14}, "weight 12 kg")["weight_kg"] is None


def test_height_never_invented_from_weight():
    r = normalize_extraction({"weight_kg": 12.4, "height_cm": 94.0}, "weight 12.4 kg")
    assert r["weight_kg"] == 12.4 and r["height_cm"] is None


def test_number_words_accepted_only_with_unit():
    assert normalize_extraction({"weight_kg": 12}, "బరువు పన్నెండు కిలోలు")["weight_kg"] == 12
    assert normalize_extraction({"weight_kg": 12}, "పన్నెండు అరటిపండ్లు")["weight_kg"] is None


def test_out_of_range_dropped():
    assert normalize_extraction({"weight_kg": 95}, "weight 95 kg")["weight_kg"] is None


def test_foods_dedup_and_observation_domains():
    r = normalize_extraction({
        "foods": ["rice", "Rice", "dal", 5],
        "observations": [{"text_en": "Stacked 6 blocks", "domain": "MOTOR"},
                         {"text_en": "Sang a rhyme", "domain": "WRONG"},
                         {"text_local": "no english"}],
        "confidence": 3,
    }, "x")
    assert r["foods"] == ["Rice", "Dal"]
    assert [o["domain"] for o in r["observations"]] == ["MOTOR", "LANGUAGE_COGNITIVE"]
    assert r["primary_domain"] == "MOTOR" and r["confidence"] == 1.0


def test_child_context_accepts_deidentified_only():
    assert child_context({"child": {"pid": "p_8f3a91c2", "age_months": 40, "sex": "F"}}) == \
        {"pid": "p_8f3a91c2", "age_months": 40, "sex": "F"}
    with pytest.raises(BadRequest):
        child_context({"child": {"name": "Ravi", "age_months": 40}})
    with pytest.raises(BadRequest):
        child_context({"child": {"age_months": 99}})
