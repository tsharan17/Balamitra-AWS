package com.balamitra.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mirrors backend/tests/test_deidentify.py so phone and cloud mask the same way. */
class DeidentifierTest {
    private val child = listOf("Ravi", "రవి", "रवि")
    private val others = listOf("Lakshmi", "లక్ష్మి", "Suresh Kumar", "Anjali")
    private fun d(t: String) = Deidentifier.deidentify(t, child, others).text
    private fun plain(t: String) = Deidentifier.deidentify(t).text

    @Test fun rosterNamesInAllScripts() {
        assertEquals("<CHILD> ate rice today", d("Ravi ate rice today"))
        assertEquals("<CHILD> stacked blocks", d("ravi stacked blocks"))
        assertEquals("<CHILD>'s mother came", d("Ravi's mother came"))
        assertEquals("<CHILD> ఈరోజు అన్నం తిన్నాడు", d("రవి ఈరోజు అన్నం తిన్నాడు"))
        assertEquals("<CHILD>కి పాలు ఇచ్చాము", d("రవికి పాలు ఇచ్చాము"))
        assertEquals("<CHILD> ने केला खाया", d("रवि ने केला खाया"))
        assertEquals("<PERSON> dropped him", d("Suresh Kumar dropped him"))
        assertEquals("<PERSON> and <CHILD> shared toys", d("Anjali and Ravi shared toys"))
    }

    @Test fun latinNameNeedsWordBoundary() {
        assertEquals("Ravindra played", d("Ravindra played"))
    }

    @Test fun phoneNumbers() {
        for (p in listOf("9876543210", "+91 98765 43210", "+91-9876543210", "098765-43210", "98765 43210")) {
            val r = Deidentifier.deidentify("call mother on $p tomorrow")
            assertTrue(p, r.text.contains("<PHONE>"))
            assertFalse(p, r.text.any { it.isDigit() })
            assertEquals(p, 1, r.counts["phone"])
        }
    }

    @Test fun idNumbersAndLongNumbers() {
        assertEquals("aadhaar <ID> given", plain("aadhaar 1234 5678 9012 given"))
        assertEquals("card no <NUMBER>", plain("card no 123456789"))
    }

    @Test fun measurementsAreUntouched() {
        val t = "weight 12.4 kg, height 94 cm, age 40 months, 3 eggs"
        assertEquals(t, plain(t))
    }

    @Test fun emailAndDates() {
        assertEquals("mail <EMAIL>, born <DATE>", plain("mail ravi.k@example.com, born 12/03/2022"))
    }

    @Test fun unknownNamesIntroducedByPhrases() {
        assertEquals("My name is <PERSON> and he ate dal", plain("My name is Sunitha and he ate dal"))
        assertEquals("mother <PERSON> said he slept well", plain("mother Padma said he slept well"))
        assertEquals("Smt <PERSON> visited", plain("Smt Kavitha visited"))
        assertEquals("<PERSON> garu brought him", plain("Padma garu brought him"))
        assertEquals("నా పేరు <PERSON>", plain("నా పేరు సునీత"))
        assertEquals("తల్లి <PERSON> వచ్చారు", plain("తల్లి పద్మ వచ్చారు"))
        assertEquals("<PERSON> जी आईं", plain("लक्ष्मी जी आईं"))
        assertEquals("मेरा नाम <PERSON> है", plain("मेरा नाम सुनीता है"))
    }

    @Test fun stopwordsAreNotMasked() {
        assertEquals("the mother is happy", plain("the mother is happy"))
    }

    @Test fun countsAndReidentify() {
        val r = Deidentifier.deidentify("Ravi ate. Call 9876543210.", child, others)
        assertEquals(1, r.counts["child"]); assertEquals(1, r.counts["phone"])
        assertTrue(r.masked > 0)
        assertEquals("Ravi did well", Deidentifier.reidentify("<CHILD> did well", "Ravi"))
    }

    @Test fun empty() { assertEquals("", plain("")) }
}
