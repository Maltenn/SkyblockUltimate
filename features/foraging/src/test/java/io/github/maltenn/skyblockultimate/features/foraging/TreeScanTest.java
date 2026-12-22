package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.TreePatterns;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TreeScanTest {
    private final TreeScan scan = new TreeScan(TreePatterns.PROGRESS.compiled(), TreePatterns.CUTTERS.compiled());
    private final Vec3 player = new Vec3(0, 64, 0);

    private NameTag tag(int id, String text, double x, double y) {
        return new NameTag(id, text, player.add(x, y, 0));
    }

    private Optional<TreeScan.Seen> read(boolean any, NameTag... tags) {
        return scan.read(List.of(tags), player, "Me", any, null);
    }

    @Test
    void repeatedTextUsesCurrentPlayerPositionAndFallbackSetting() {
        var tags = List.of(tag(1, "FIG TREE 88%", 1, 0), tag(2, "Alex", 1, 1));
        assertTrue(scan.read(tags, player, "Alex", false, null).orElseThrow().own());
        assertTrue(scan.read(tags, player, "Me", false, null).isEmpty());
        assertFalse(scan.read(tags, player, "Me", true, null).orElseThrow().own());
        assertTrue(scan.read(tags, player.add(10, 0, 0), "Me", true, null).isEmpty());
    }

    @Test
    void nearestOwnWinsEvenWithFallback() {
        var seen = read(true, tag(1, "FIG TREE 88%", 1, 0), tag(2, "Alex", 1, 1),
                tag(3, "MANGROVE TREE 5%", 10, 0), tag(4, "Me", 10, 1),
                tag(5, "HELIX TREE 100%", 6, 0), tag(6, "mE", 6.5, 2.5)).orElseThrow();
        assertEquals(new TreeScan.Seen(5, "helix", 100, true, 1, player.add(6, 0, 0)), seen);
    }

    @Test
    void sharedTree() {
        var seen = read(false, tag(1, "FIG TREE 88%", 1, 0), tag(2, "3 players", 1, -1)).orElseThrow();
        assertTrue(seen.own());
        assertEquals(3, seen.cutters());
    }

    @Test
    void unpairedAndUnrelatedTags() {
        var tree = tag(1, "FIG TREE 50%", 8, 0);
        assertTrue(read(false, tree).isEmpty());
        assertTrue(read(false, tree, tag(2, "Me", 8, 3), tag(3, "1 player", 8.51, 0)).isEmpty());
        assertTrue(read(true, tag(2, "Radiant 29s", 1, 0), tag(3, "[Lv5] Zombie", 2, 0),
                tag(4, "FIG TREE 101%", 2, 0), tag(5, "FIG TREE 90%", 8.1, 0)).isEmpty());
        assertFalse(read(true, tree).orElseThrow().own());
        assertEquals(2, read(true, tree, tag(2, "FIG TREE 1%", 4, 0)).orElseThrow().id());
    }

    @Test
    void decoratedCuttersDoNotMatchPartialUsernames() {
        var tree = tag(1, "FIG TREE 88%", 1, 0);
        assertTrue(read(false, tree, tag(2, "[MVP+] Me", 1, 1)).isPresent());
        assertTrue(read(false, tree, tag(2, "[MVP+] Meow", 1, 1)).isEmpty());
        assertEquals(12, read(false, tree, tag(2, "Cutting: 12 players", 1, 1)).orElseThrow().cutters());
    }
}
