package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.Attunement.ASHEN;
import static io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.DaggerLine.FIREDUST;
import static io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.DaggerLine.TWILIGHT;
import static io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.advise;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.Advice;
import io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.Attunement;
import io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.Dagger;
import io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.DaggerLine;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DaggerAdviceTest {
    static SkyblockItem item(String id, String... lore) {
        return new SkyblockItem(id, Optional.empty(), "My " + id, List.of(lore), 1, Optional.empty(),
                "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void idsAndModes() {
        for (String id : List.of("FIREDUST_DAGGER", "BURSTFIRE_DAGGER", "HEARTFIRE_DAGGER")) {
            assertEquals(FIREDUST, DaggerLine.of(id));
        }
        for (String id : List.of("MAWDUST_DAGGER", "BURSTMAW_DAGGER", "HEARTMAW_DAGGER")) {
            assertEquals(TWILIGHT, DaggerLine.of(id));
        }
        assertNull(DaggerAdvice.held(item("OTHER", "Attuned: Spirit")));
        assertNull(DaggerAdvice.mode(item("FIREDUST_DAGGER", "Attuned: Spirit")));
        assertEquals(ASHEN, DaggerAdvice.mode(item("BURSTFIRE_DAGGER", "Lore", "Attuned: ASHEN")));
    }

    @Test
    void allHeldAndRequiredModes() {
        for (Attunement need : Attunement.values()) {
            String family = need.line == FIREDUST ? "Firedust" : "Twilight";
            Dagger spare = new Dagger(need.line, family, need);
            for (Attunement active : Attunement.values()) {
                Dagger held = new Dagger(active.line, "Held", active);
                if (active == need) {
                    assertEquals(new Advice("hit", "Hit"), advise(need, 3L, held, null));
                    assertEquals(new Advice("hit", "Hit · next soon"), advise(need, 2L, held, null));
                } else if (active.line == need.line) {
                    assertEquals(new Advice("switch", "Right-click: " + need.label()), advise(need, 1L, held, null));
                } else {
                    assertEquals(new Advice("swap", family + " · " + need.label()), advise(need, null, held, spare));
                    assertEquals(new Advice("missing", "No " + need.label() + " dagger"), advise(need, null, held, null));
                }
            }
            assertEquals(new Advice("switch", family), advise(need, null, new Dagger(need.line, "", null), null));
        }
        assertEquals(new Advice("wait", "Immune"), advise(null, null, null, null));
    }

    @Test
    void flipOnlyIfTheNamedTierNeedsIt() {
        var items = List.of(item("FIREDUST_DAGGER", "Attuned: Ashen"), item("HEARTFIRE_DAGGER", "Attuned: Auric"));
        Dagger best = BlazeDaggers.best(p -> items.stream().anyMatch(p), ASHEN);
        assertEquals(new Advice("swap", "Pyrochaos · Ashen then right-click"), advise(ASHEN, null, null, best));
        var copies = List.of(items.getLast(), item("HEARTFIRE_DAGGER", "Attuned: Ashen"));
        best = BlazeDaggers.best(p -> copies.stream().anyMatch(p), ASHEN);
        assertEquals(new Advice("swap", "Pyrochaos · Ashen"), advise(ASHEN, null, null, best));
        best = BlazeDaggers.best(p -> p.test(item("BURSTFIRE_DAGGER")), ASHEN);
        assertEquals(new Advice("swap", "Kindlebane · Ashen"), advise(ASHEN, null, null, best));
    }
}
