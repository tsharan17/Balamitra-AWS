"""Checks against published WHO Child Growth Standards values.

Reference values are from the WHO simplified field tables (z-score charts),
which are rounded to 0.1 kg / 0.1 cm, so we allow +-0.06 z tolerance.
"""
import pytest

from balamitra import who_lms as w


def test_median_gives_zero():
    # Day-0 boy weight median 3.3464 kg (weianthro, sex 1, age 0)
    assert w.wfa(3.3464, 0, "M") == pytest.approx(0, abs=1e-6)
    # Day-0 boy length median 49.8842 cm
    assert w.hfa(49.8842, 0, "M") == pytest.approx(0, abs=1e-6)


@pytest.mark.parametrize("sex,months,kg,expected", [
    # WHO weight-for-age, boys 24 months: -3SD 8.6, -2SD 9.7, median 12.2, +2SD 15.3
    ("M", 24, 8.6, -3.0), ("M", 24, 9.7, -2.0), ("M", 24, 12.2, 0.0), ("M", 24, 15.3, 2.0),
    # WHO weight-for-age, girls 12 months: -2SD 7.0, median 8.9
    ("F", 12, 7.0, -2.0), ("F", 12, 8.9, 0.0),
])
def test_weight_for_age_reference(sex, months, kg, expected):
    assert w.wfa(kg, w.months_to_days(months), sex) == pytest.approx(expected, abs=0.07)


@pytest.mark.parametrize("sex,months,cm,expected", [
    # WHO length-for-age girls 24 months (length): -2SD 80.0, median 86.4
    ("F", 24, 86.4, 0.0),
    # WHO height-for-age boys 60 months: -2SD 100.7, median 110.0
    ("M", 60, 110.0, 0.0), ("M", 60, 100.7, -2.0),
])
def test_height_for_age_reference(sex, months, cm, expected):
    assert w.hfa(cm, w.months_to_days(months), sex) == pytest.approx(expected, abs=0.07)


def test_weight_for_height_uses_length_table_under_two():
    days_18m, days_36m = w.months_to_days(18), w.months_to_days(36)
    # 80 cm exists in both tables; values differ because length vs height tables differ
    z_len = w.wfh(10.0, 80.0, days_18m, "M")
    z_hgt = w.wfh(10.0, 80.0, days_36m, "M")
    assert z_len is not None and z_hgt is not None and z_len != z_hgt
    # Out of table range -> None
    assert w.wfh(5.0, 50.0, days_36m, "M") is None


def test_wfh_interpolates_between_grid_points():
    d = w.months_to_days(36)
    a, b, mid = w.wfh(13.0, 95.0, d, "F"), w.wfh(13.0, 95.1, d, "F"), w.wfh(13.0, 95.05, d, "F")
    assert min(a, b) <= mid <= max(a, b)


def test_restricted_z_above_three_is_continuous():
    d = w.months_to_days(24)
    L, M, S = w._table("weianthro")[1][d]
    sd3 = w._sd(3, L, M, S)
    assert w.wfa(sd3, d, "M") == pytest.approx(3.0, abs=1e-6)
    assert w.wfa(sd3 + 0.01, d, "M") > 3.0


def test_assess_and_bands():
    a = w.assess(38, "F", weight_kg=12.4)
    assert a.waz is not None and a.haz is None and a.whz is None
    assert a.overall in ("normal", "needs_review")
    low = w.assess(24, "M", weight_kg=8.0, height_cm=78.0)
    assert low.bands["weight_for_age"] == "severe_low"
    assert low.overall == "needs_review"
    assert w.assess(24, "M").overall == "unknown"
    d = low.to_dict()
    assert d["standard"].startswith("WHO") and isinstance(d["waz"], float)


def test_invalid_inputs():
    with pytest.raises(ValueError):
        w.wfa(10, 100, "X")
    assert w.wfa(10, 5000, "M") is None
