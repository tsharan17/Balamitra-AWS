import pytest

from balamitra.deidentify import deidentify, reidentify

ROSTER_CHILD = ["Ravi", "రవి", "रवि"]
ROSTER_OTHERS = ["Lakshmi", "లక్ష్మి", "Suresh Kumar", "Anjali"]


def d(text):
    return deidentify(text, ROSTER_CHILD, ROSTER_OTHERS)


@pytest.mark.parametrize("text,expected", [
    ("Ravi ate rice today", "<CHILD> ate rice today"),
    ("ravi stacked blocks", "<CHILD> stacked blocks"),
    ("Ravi's mother came", "<CHILD>'s mother came"),
    ("రవి ఈరోజు అన్నం తిన్నాడు", "<CHILD> ఈరోజు అన్నం తిన్నాడు"),
    ("రవికి పాలు ఇచ్చాము", "<CHILD>కి పాలు ఇచ్చాము"),          # Telugu case suffix
    ("रवि ने केला खाया", "<CHILD> ने केला खाया"),
    ("Suresh Kumar dropped him", "<PERSON> dropped him"),
    ("Anjali and Ravi shared toys", "<PERSON> and <CHILD> shared toys"),
])
def test_roster_names(text, expected):
    assert d(text).text == expected


def test_does_not_match_name_inside_other_word():
    # "Ravi" must not hit "Ravindra" (Latin needs a word boundary)
    assert d("Ravindra played").text == "Ravindra played"


@pytest.mark.parametrize("phone", [
    "9876543210", "+91 98765 43210", "+91-9876543210", "098765-43210", "98765 43210",
])
def test_phone_numbers(phone):
    r = deidentify(f"call mother on {phone} tomorrow")
    assert "<PHONE>" in r.text
    assert not any(ch.isdigit() for ch in r.text)
    assert r.counts["phone"] == 1


def test_aadhaar_like_and_long_numbers():
    assert deidentify("aadhaar 1234 5678 9012 given").text == "aadhaar <ID> given"
    assert deidentify("card no 123456789").text == "card no <NUMBER>"


def test_measurements_are_untouched():
    text = "weight 12.4 kg, height 94 cm, age 40 months, 3 eggs"
    assert deidentify(text).text == text


def test_email_and_dates():
    r = deidentify("mail ravi.k@example.com, born 12/03/2022")
    assert r.text == "mail <EMAIL>, born <DATE>"


@pytest.mark.parametrize("text,expected", [
    ("My name is Sunitha and he ate dal", "My name is <PERSON> and he ate dal"),
    ("mother Padma said he slept well", "mother <PERSON> said he slept well"),
    ("Smt Kavitha visited", "Smt <PERSON> visited"),
    ("Padma garu brought him", "<PERSON> garu brought him"),
    ("నా పేరు సునీత", "నా పేరు <PERSON>"),
    ("తల్లి పద్మ వచ్చారు", "తల్లి <PERSON> వచ్చారు"),
    ("लक्ष्मी जी आईं", "<PERSON> जी आईं"),
    ("मेरा नाम सुनीता है", "मेरा नाम <PERSON> है"),
])
def test_unknown_names_via_phrases(text, expected):
    assert deidentify(text).text == expected


def test_phrase_stopwords_not_masked():
    assert deidentify("the mother is happy").text == "the mother is happy"


def test_counts_and_reidentify():
    r = d("Ravi ate. Call 9876543210.")
    assert r.counts["child"] == 1 and r.counts["phone"] == 1 and r.changed
    assert reidentify("<CHILD> did well", "Ravi") == "Ravi did well"


def test_empty():
    assert deidentify("").text == ""
