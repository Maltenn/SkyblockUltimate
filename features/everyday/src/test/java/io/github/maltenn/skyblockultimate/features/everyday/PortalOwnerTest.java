package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.LoreEdit;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PortalOwnerTest {
    /** Lore and data of NotEnoughUpdates-REPO WIZARD_PORTAL_MEMENTO.json. */
    private static final List<String> TRADED = List.of("Commemorates your participation in",
            "the Repair Wizard Portal city project.", "", "Edition 1", "May 28th 2023", "",
            "Memento acquirer name becomes", "hidden if traded.", "", "SPECIAL MEMENTO");

    private static Optional<LoreEdit> edit(String id, List<String> lore, Map<String, Object> data) {
        return PortalOwner.edit(new SkyblockItem(id, Optional.empty(), "Piece of Wizard Portal", lore, 1, Optional.empty(),
                "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), data));
    }

    @Test
    void theNameComesBackWhereItStood() {
        var edit = edit("WIZARD_PORTAL_MEMENTO", TRADED, Map.of("recipient_name", "§b[MVP§d+§b] lrg89§f")).orElseThrow();
        assertEquals(3, edit.from());
        assertEquals(3, edit.to());
        assertEquals("Earned by: [MVP+] lrg89", edit.lines().getFirst().plain());
    }

    @Test
    void nothingToAdd() {
        var name = Map.<String, Object>of("recipient_name", "§aAlex");
        assertTrue(edit("WIZARD_PORTAL_MEMENTO", List.of("a", "", "Earned by: Alex"), name).isEmpty());
        assertTrue(edit("WIZARD_PORTAL_MEMENTO", TRADED, Map.of()).isEmpty());
        assertTrue(edit("OTHER_MEMENTO", TRADED, name).isEmpty());
        assertEquals(1, edit("WIZARD_PORTAL_MEMENTO", List.of("no gap"), name).orElseThrow().from());
    }
}
