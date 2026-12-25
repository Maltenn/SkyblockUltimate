package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.BeaconBoardTest.item;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.*;
import org.junit.jupiter.api.Test;

class FusionReadTest {
    private final FusionRead read = new FusionRead(TextPattern::compiled);
    private final MenuItem a = item(7, "player_head", "Cinderbat Shard", false, "Bat Family", "Required to fuse: 5");
    private final MenuItem b = item(19, "player_head", "Water Snake Shard x12", false, "Required to fuse: 2", "Owned: 1,729 Shards");
    private final MenuItem result = item(1, "paper", "?", false, "Condor NEW SHARD");
    private final MenuItem pane = item(2, "glass_pane", "Pane", false, "Condor");
    private final MenuItem button = item(5, "paper", "Close", false);

    private Menu menu(String title, MenuItem... items) {
        return new Menu("unknown", title, Optional.empty(), 54, List.of(items));
    }

    @Test void shuffledAndAmbiguous() {
        var plan = read.confirm(menu("Confirm Fusion", pane, b, result, button, a)).orElseThrow();
        assertEquals("SHARD_CINDER_BAT", plan.inputs().getLast().icon().id());
        assertEquals(1729, plan.inputs().getFirst().icon().owned().orElseThrow());
        assertEquals(new FusionRead.Output("Condor", true), plan.output().orElseThrow());
        var same = item(24, "player_head", "Cinderbat", false, "Required to fuse: 5");
        assertTrue(read.confirm(menu("Confirm Fusion", a, b, same)).isEmpty());
        assertEquals(10, read.confirm(menu("Confirm Fusion", a, same)).orElseThrow().inputs().getFirst().required());
        assertEquals(5, read.confirm(menu("Confirm Fusion", a, a)).orElseThrow().inputs().getFirst().required());
        assertTrue(read.confirm(menu("Confirm Fusion", a, item(8, "paper", "", false, "!", "Bolt"))).orElseThrow().output().isEmpty());
        assertTrue(read.confirm(menu("Confirm Fusion", a, result, item(8, "paper", "", false, "Bolt"))).orElseThrow().output().isEmpty());
        assertTrue(read.confirm(menu("Confirm Fusion", result)).isEmpty());
    }

    @Test void confirmNamesShardsInTheFirstLine() {
        var first = item(12, "player_head", "Forest Fishing IV", false, "Birries", "Required to fuse: 5");
        var second = item(14, "player_head", "Veil II", false, "Bogged", "", "Required to fuse: 2");
        var made = item(31, "player_head", "Lunar Fishing", false, "Condor NEW SHARD");
        var plan = read.confirm(menu("Confirm Fusion", first, second, made,
                item(33, "lime_terracotta", "Fuse", false, "Combine"))).orElseThrow();
        assertEquals(List.of("SHARD_BIRRIES", "SHARD_SEA_ARCHER"),
                plan.inputs().stream().map(i -> i.icon().id()).toList());
        assertEquals("Condor", plan.output().orElseThrow().name());
    }

    @Test void buttonsAroundTheBoxAreNoShards() {
        var icons = read.shards(menu("(1/3) Fusion Box", item(4, "player_head", "Fusion Box", false, "Your shards"), b,
                item(48, "hopper", "Sort", false, "A to Z"), item(53, "arrow", "Next Page", false, "Page 2")));
        assertEquals(List.of("Water Snake"), icons.stream().map(FusionRead.Icon::name).toList());
    }

    @Test void icons() {
        assertEquals(new FusionRead.Page(FusionRead.Kind.BOX, 10, 13), read.kind("(10/13) Fusion Box").orElseThrow());
        for (String title : List.of("Shard Fusion", "(1/3) Fusion Box")) {
            var icons = read.shards(menu(title, pane, b, button, item(4, "paper", "123", false, "a")));
            assertEquals(List.of(new FusionRead.Icon(19, "Water Snake", OptionalLong.of(1729))), icons);
        }
    }
}
