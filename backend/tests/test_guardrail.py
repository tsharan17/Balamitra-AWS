from balamitra.guardrail import contains_diagnostic_claim, sanitize, sanitize_obj


def test_english_diagnoses_rewritten():
    r = sanitize("The child may have autism and is malnourished.", "en")
    assert "autism" not in r.text.lower()
    assert "malnourished" not in r.text.lower()
    assert "referral" in r.text and r.rewrites == 2


def test_telugu_and_hindi_terms_rewritten_in_same_language():
    te = sanitize("<CHILD> కి ఆటిజం ఉండవచ్చు", "te")
    assert "ఆటిజం" not in te.text and "రిఫరల్" in te.text
    hi = sanitize("बच्चे में कुपोषण है", "hi")
    assert "कुपोषण" not in hi.text and "सुपरवाइज़र" in hi.text


def test_clean_text_untouched():
    text = "<CHILD> stacked six blocks and shared crayons."
    r = sanitize(text, "en")
    assert r.text == text and r.rewrites == 0
    assert not contains_diagnostic_claim(text)


def test_sanitize_obj_recursive():
    obj = {"a": ["has developmental delay", 3], "b": {"c": "diagnosed with fever"}}
    out, n = sanitize_obj(obj, "en")
    assert n == 2
    assert "delay" not in out["a"][0] and out["a"][1] == 3
    assert "diagnosed" not in out["b"]["c"]


def test_unknown_language_defaults_to_english():
    assert "referral" in sanitize("autistic", "fr").text
