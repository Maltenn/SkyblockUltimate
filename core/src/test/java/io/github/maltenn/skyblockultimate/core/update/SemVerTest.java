package io.github.maltenn.skyblockultimate.core.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SemVerTest {
    @Test
    void parsesAndPreservesMetadata() {
        SemVer version = SemVer.parse("v1.2.3-beta.11+ci.003");
        assertEquals("1.2.3-beta.11+ci.003", version.toString());
        assertEquals(List.of("beta", "11"), version.prerelease());
        assertTrue(version.isPrerelease());
        assertEquals(0, version.compareTo(SemVer.parse("1.2.3-beta.11+other")));
    }

    @Test
    void rejectsMalformedAndOversizedVersions() {
        for (String text : List.of("1.2", "01.2.3", "1.b.3", "1.2.3-", "1.2.3-01", "1.2.3-a..b",
                "1.2.3+", "1.2.3+bad!", "1.2.3-" + "x".repeat(59), "1234567890.2.3",
                "1.2.3-1234567890", "1.2.3+1234567890", "1.2.3-" + "x.".repeat(10) + "x")) {
            assertTrue(SemVer.tryParse(text).isEmpty(), text);
        }
    }

    @Test
    void precedence() {
        List<String> chain = List.of("0.1.0-SNAPSHOT", "0.1.0", "0.3.0-beta.2", "0.3.0", "0.3.1-beta.1",
                "1.0.0-1", "1.0.0-alpha", "1.0.0-alpha.1", "1.0.0-alpha.beta", "1.0.0-beta",
                "1.0.0-beta.2", "1.0.0-beta.11", "1.0.0-rc.1", "1.0.0");
        for (int i = 1; i < chain.size(); i++) {
            SemVer left = SemVer.parse(chain.get(i - 1));
            SemVer right = SemVer.parse(chain.get(i));
            assertTrue(left.compareTo(right) < 0 && right.compareTo(left) > 0);
        }
    }
}
