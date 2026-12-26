package com.example.mdaproject.domain;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SearchMatcherTest {

    @Test
    public void matchesEnglishIgnoringCaseSpacesAndPunctuation() {
        assertTrue(SearchMatcher.matches("drigh road", "Drigh Road Station"));
        assertTrue(SearchMatcher.matches("ev1", "EV-1"));
        assertTrue(SearchMatcher.matches("ii chundrigar", "I.I. Chundrigar Road"));
    }

    @Test
    public void matchesUrduWithOrWithoutVowelMarks() {
        assertTrue(SearchMatcher.matches("گلشن حدید", "گلشنِ حدید"));
        assertTrue(SearchMatcher.matches("کارساز", "Karsaz", "کارساز"));
    }

    @Test
    public void acceptsArabicKeyboardLetters() {
        // Typed with Arabic yeh (U+064A), stored with Urdu yeh (U+06CC).
        assertTrue(SearchMatcher.matches("\u0646\u064A\u067E\u0627", "نیپا چورنگی"));
    }

    @Test
    public void emptyOrUnknownTextMatchesNothing() {
        assertFalse(SearchMatcher.matches("  ", "Tower"));
        assertFalse(SearchMatcher.matches("lahore", "Tower", "ٹاور"));
    }
}
