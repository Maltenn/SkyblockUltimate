package io.github.maltenn.skyblockultimate.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class IdTest {
    /** What an id is; the class checks it by hand because an island change makes over a thousand. */
    private static final Pattern FORMAT = Pattern.compile("[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)*");

    @Test
    void takesExactlyWhatTheFormatSays() {
        String letters = "az09_.A-\u00e9 ";
        for (int length = 0; length <= 5; length++) {
            int combinations = (int) Math.pow(letters.length(), length);
            for (int n = 0; n < combinations; n++) {
                StringBuilder text = new StringBuilder();
                for (int i = 0, rest = n; i < length; i++, rest /= letters.length()) {
                    text.append(letters.charAt(rest % letters.length()));
                }
                assertEquals(FORMAT.matcher(text).matches(), valid(text.toString()), "'" + text + "'");
            }
        }
        assertEquals(false, valid(null));
    }

    private static boolean valid(String text) {
        try {
            return Id.of(text).value().equals(text);
        } catch (IllegalArgumentException refused) {
            return false;
        }
    }
}
