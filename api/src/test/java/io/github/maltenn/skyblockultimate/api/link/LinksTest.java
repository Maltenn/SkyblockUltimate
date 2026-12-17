package io.github.maltenn.skyblockultimate.api.link;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.URI;
import org.junit.jupiter.api.Test;

class LinksTest {
    @Test
    void rejectsNonHttpsAndMissingHosts() {
        for (String value : new String[]{"http://example.org", "file:///tmp/test", "https:opaque", "/relative"}) {
            assertThrows(IllegalArgumentException.class, () -> new Links.Link("Page", URI.create(value)));
        }
    }
}
