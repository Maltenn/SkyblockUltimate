package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

class BaitSackStateTest {
    @Test
    void newestEvidencePersists() {
        var store = new BaitSackState.Store() {
            final HashMap<String, String> data = new HashMap<>();
            public Optional<String> get(String key) { return Optional.ofNullable(data.get(key)); }
            public void set(String key, String value) { data.put(key, value); }
        };
        var sack = new BaitSackState(store);
        var now = Instant.EPOCH;
        assertTrue(sack.state().isEmpty());
        store.set("bait_sack_at", "yesterday");
        sack.chat(false, now);
        assertTrue(sack.changed());
        assertFalse(sack.state().orElseThrow());
        sack.chat(true, now.plusSeconds(1));
        assertTrue(sack.state().orElseThrow());
        sack.menu(true, now.plusSeconds(3));
        assertFalse(sack.changed());
        sack.menu(false, now.plusSeconds(2));
        assertFalse(sack.changed());
        assertTrue(new BaitSackState(store).state().orElseThrow());
        sack.menu(false, now.plusSeconds(4));
        sack.used(now.plusSeconds(5));
        assertTrue(sack.changed());
        assertTrue(sack.state().orElseThrow());
    }

    @Test
    void menuReadsNextActionOnlyAfterLoreArrives() {
        assertTrue(BaitSackState.toggle(List.of(), TextPattern::compiled).isEmpty());
        assertTrue(BaitSackState.toggle(List.of("Click to disable!"), TextPattern::compiled).orElseThrow());
        assertFalse(BaitSackState.toggle(List.of("Click to enable!"), TextPattern::compiled).orElseThrow());
        assertFalse(BaitSackState.toggle(List.of("Other"), TextPattern::compiled).orElseThrow());
    }
}
