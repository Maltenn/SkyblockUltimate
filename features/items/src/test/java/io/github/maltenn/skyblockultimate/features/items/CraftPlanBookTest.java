package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.items.CraftPlanBook.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

class CraftPlanBookTest {
    private final CraftPlanBook book = new CraftPlanBook();
    private final Item ice = new Item("Ice", Optional.of("ICE"));

    private Saved saved(String name, int n) {
        return new Saved(new Recipe(new Item(name, Optional.empty()), n,
                List.of(new Material(ice, 2, true)), false), n, Map.of(ice, 10L));
    }

    private CraftPlanUnlocks.Unlock unlock(int n) {
        return new CraftPlanUnlocks.Unlock("Recipe " + n, "Ice", "X", OptionalDouble.of(70.8), false, "4/10", false);
    }

    @Test
    void replacesAndRoundTrips() {
        assertTrue(book.save(saved("A", 1)));
        assertFalse(book.save(saved("A", 1)));
        assertTrue(book.save(saved("A", 2)));
        book.replace("Ice", List.of(unlock(1)));
        book.replace("Ice", List.of(unlock(2)));
        assertTrue(book.unlock("Recipe 1").isEmpty());
        assertEquals(1, book.size());
        var data = book.encode();
        var restored = CraftPlanBook.decode(k -> Optional.ofNullable(data.get(k)));
        assertEquals(data, restored.encode());
        assertEquals(saved("A", 2).recipe(), restored.resolve("a", s -> Optional.empty()).orElseThrow());
        assertEquals(new Count(10, 2), restored.latest(ice).orElseThrow());
        assertEquals(unlock(2), restored.unlock("Recipe 2").orElseThrow());
    }

    @Test
    void capsAndCorruption() {
        for (int i = 151; i > 0; i--) book.save(saved("A" + i, i));
        book.replace("Ice", java.util.stream.IntStream.rangeClosed(1, 401).mapToObj(this::unlock).toList());
        assertEquals(150, book.size());
        assertTrue(book.resolve("A1", s -> Optional.empty()).isEmpty());
        assertTrue(book.unlock("Recipe 1").isEmpty());
        var data = new HashMap<>(book.encode());
        assertEquals("400", data.get("unlocks"));
        data.put("recipe.1", "bad");
        data.put("unlock.0", "bad");
        var restored = CraftPlanBook.decode(k -> Optional.ofNullable(data.get(k)));
        assertEquals(149, restored.size());
        assertEquals("399", restored.encode().get("unlocks"));
        assertEquals(0, CraftPlanBook.decode(k -> Optional.of("garbage")).size());
    }
}
