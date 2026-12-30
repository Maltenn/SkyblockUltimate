package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventoryColumn.Piece;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class InventoryColumnRegistryTest {
    private static List<Piece> four(String item) {
        return Collections.nCopies(4, new Piece(item, Optional.empty(), new PanelPart(Optional.empty(), Optional.empty())));
    }

    @Test
    void firstOwnerWithFourPiecesHasTheColumnAndABrokenOneIsOut() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var broken = new ArrayList<Id>();
        var registry = new InventoryColumnRegistry(thread, (owner, during, error) -> broken.add(owner));
        assertTrue(registry.isEmpty());
        assertTrue(registry.pieces().isEmpty());
        registry.show(Id.of("test.broken"), () -> { throw new IllegalStateException("broken"); });
        registry.show(Id.of("test.none"), List::of);
        var first = registry.show(Id.of("test.first"), () -> four("A"));
        registry.show(Id.of("test.second"), () -> four("B"));
        assertEquals(four("A"), registry.pieces());
        assertEquals(four("A"), registry.pieces());
        assertEquals(List.of(Id.of("test.broken")), broken);
        first.close();
        first.close();
        assertEquals(four("B"), registry.pieces());
        assertFalse(registry.available());
        registry.report(true);
        assertTrue(registry.available());
    }
}
