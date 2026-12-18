package io.github.maltenn.skyblockultimate.features.garden;

import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.garden.ComposterUpgradeSheet.Upgrade.*;
import static io.github.maltenn.skyblockultimate.features.garden.ComposterUpgradeSheetTest.*;
import static org.junit.jupiter.api.Assertions.*;

class ComposterUpgradeStoreTest {
    @Test void roundTrip() {
        var labels = new HashMap<String, String>();
        var store = new ComposterUpgradeStore(new ComposterUpgradeStore.Store() {
            public Optional<String> label(String key) { return Optional.ofNullable(labels.get(key)); }
            public void setLabel(String key, String value) { labels.put(key, value); }
        });
        var sheet = read(button("Multi Drop IV", "Upgrade Cost:", "250 Brass", "Jacob's Ticket x32",
                "", "Click to upgrade!"), button("Fuel Cap XXV"));
        store.save(sheet);
        assertEquals(2, store.load().entries().size());
        assertTrue(store.load().entries().get(FUEL).maxed());
        var saved = store.load().entries().get(MULTI);
        assertEquals(4, saved.level());
        assertEquals(sheet.entries().get(MULTI).cost(), saved.cost());
        assertFalse(saved.ready());
        for (String bad : List.of("", "v2|1", "v1|-1", "v1|26", "v1|1|2|Cactus", "v1|0|a", "v1|1|2|A|0")) {
            labels.replaceAll((k, v) -> bad);
            assertTrue(store.load().entries().isEmpty());
        }
    }
}
