package io.github.maltenn.skyblockultimate.core.diagnostics;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ScrubberTest {
    static final String UUID = "12345678-1234-1234-1234-123456789abc";
    static final Scrubber SCRUB = new Scrubber("Steve", UUID, "C:\\Users\\Marc", "marc", "mc.test:25565");

    @Test
    void identitiesAndLiteralNames() {
        assertEquals("<player> Steven <uuid> <uuid>", SCRUB.scrub("sTeVe Steven " + UUID + " " + UUID.replace("-", "")));
        assertEquals("axb <player>", new Scrubber("a.b", "", null, "", null).scrub("axb a.b"));
        assertEquals("unchanged", new Scrubber(null, "", null, "", "").scrub("unchanged"));
    }

    @Test
    void pathsAndAddresses() {
        assertEquals("~/... ~/...", SCRUB.scrub("C:\\Users\\Marc\\AppData\\log /home/marc/error"));
        assertEquals("<server> <server> <server> <server> <server>",
                SCRUB.scrub("127.0.0.1:80 mc.test mc.test:25565 2001:db8::1 ::1"));
    }

    @Test
    void addressDelimitersAndMixedSeparators() {
        assertEquals("from <server> and <server>.", SCRUB.scrub("from [::1]:25565 and fe80::abc."));
        assertEquals("~/...", SCRUB.scrub("c:/users/Marc/AppData"));
        assertEquals("<server>", SCRUB.scrub("::ffff:192.0.2.1"));
    }

    @Test
    void credentialsAndRandomStrings() {
        for (String text : new String[]{"token=abc", "key=abc", "password='a b'", "secret=abc",
                "Authorization: Bearer abc", "Bearer xyz", "abcd".repeat(10), "aB/+".repeat(9)}) {
            assertEquals("<redacted>", SCRUB.scrub(text));
        }
    }
}
