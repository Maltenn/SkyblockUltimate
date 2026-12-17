package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class NameTagCacheTest implements NameTagCache.Codec<String> {
    private int reads;

    public boolean matches(String original, String plain) {
        return original.equals(plain);
    }

    public Tag flatten(int id, String original) {
        reads++;
        return new Tag(id, original, List.of(new Span(original, 0, false)));
    }

    public String build(List<Span> spans) {
        return spans.getFirst().text();
    }

    @Test
    void cachesAllOutcomesUntilNameWorldVersionOrCapacityChanges() {
        var cache = new NameTagCache<>(this, t -> switch (t.plain()) {
            case "hide" -> Optional.of(Edit.hide());
            case "keep" -> Optional.empty();
            default -> Optional.of(Edit.text(List.of(new Span("new", 0, false))));
        });
        for (int i = 0; i < 2; i++) {
            assertNull(cache.lookup(this, 1, 1, "hide", "hide"));
            assertEquals("keep", cache.lookup(this, 1, 2, "keep", "keep"));
            assertEquals("new", cache.lookup(this, 1, 3, "old", "old"));
        }
        assertEquals(3, reads);
        cache.lookup(this, 1, 3, new String("old"), "old");
        cache.lookup(this, 2, 3, "old", "old");
        cache.lookup("world", 2, 3, "old", "old");
        assertEquals(6, reads);
        for (int id = 4; id <= 1027; id++) {
            cache.lookup("world", 2, id, "old", "old");
        }
        cache.lookup("world", 2, 3, "old", "old");
        assertEquals(1031, reads);
    }
}
