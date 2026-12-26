package com.example.mdaproject.domain;

import java.text.Normalizer;
import java.util.Locale;

/** Forgiving text search for English and Urdu names. */
public final class SearchMatcher {

    private SearchMatcher() {
    }

    /**
     * Lower case, without spaces, punctuation or vowel marks, so "ev1" finds "EV-1". Arabic
     * keyboard letters are turned into their Urdu forms.
     */
    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replace('\u064A', '\u06CC') // Arabic yeh to Urdu yeh
                .replace('\u0643', '\u06A9') // Arabic kaf to Urdu keheh
                .replaceAll("[^\\p{L}\\p{N}]", "")
                .toLowerCase(Locale.ROOT);
    }

    /** True if any field contains the query. An empty query matches nothing. */
    public static boolean matches(String query, String... fields) {
        String wanted = normalize(query);
        if (wanted.isEmpty()) {
            return false;
        }
        for (String field : fields) {
            if (normalize(field).contains(wanted)) {
                return true;
            }
        }
        return false;
    }
}
