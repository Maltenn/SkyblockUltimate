package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.BlazeDirection.Direction.*;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import java.util.List;
import java.util.Locale;

record BlazeDirection(Direction direction, Source source, boolean conflict) {
    static final String HIGHER = "Higher Blaze";
    static final String LOWER = "Lower Blaze";

    enum Direction { LOWEST_FIRST, HIGHEST_FIRST, UNKNOWN }
    enum Source { SETTING, ROOM, KILL, CHEST, HEIGHT, NONE }

    String order() { return direction.name().toLowerCase(Locale.ROOT); }
    String evidence() { return source.name().toLowerCase(Locale.ROOT) + (conflict ? "_conflict" : ""); }

    static BlazeDirection decide(String setting, Direction room, Direction kill, Direction chest, Direction height) {
        Direction manual = switch (setting) {
            case "lowest_first" -> LOWEST_FIRST;
            case "highest_first" -> HIGHEST_FIRST;
            default -> UNKNOWN;
        };
        Direction[] votes = {manual, room, kill, chest, height};
        Direction winner = UNKNOWN;
        Source source = Source.NONE;
        for (int i = 0; i < votes.length; i++) {
            if (votes[i] == UNKNOWN) continue;
            if (winner == UNKNOWN) {
                winner = votes[i];
                source = Source.values()[i];
            } else if (winner != votes[i]) {
                return new BlazeDirection(winner, source, true);
            }
        }
        return new BlazeDirection(winner, source, false);
    }

    /** The way up starts with the lowest health, the way down with the highest. Source: Skyblocker, Odin. */
    static Direction room(String name) {
        return switch (name) {
            case HIGHER -> LOWEST_FIRST;
            case LOWER -> HIGHEST_FIRST;
            default -> UNKNOWN;
        };
    }

    static Direction height(List<BlazeRoster.Entry> entries, double door) {
        double[] y = entries.stream().mapToDouble(e -> e.lastSeen().y()).sorted().toArray();
        double median = (y[y.length / 2] + y[(y.length - 1) / 2]) / 2;
        if (Math.abs(median - door) <= 3) return UNKNOWN;
        return median > door ? LOWEST_FIRST : HIGHEST_FIRST;
    }

    static Direction chest(List<BlazeRoster.Entry> entries, List<BlockSeen> blocks) {
        var center = BlazeRoster.centroid(entries);
        var y = entries.stream().mapToDouble(e -> e.lastSeen().y()).summaryStatistics();
        for (var block : blocks) {
            if (block.holder() != BlockSeen.Holder.PLACED || !block.block().equals("minecraft:chest")
                    || !BlazeRoster.near(center, block.position())) continue;
            if (block.position().y() > y.getMax()) return HIGHEST_FIRST;
            if (block.position().y() < y.getMin()) return LOWEST_FIRST;
        }
        return UNKNOWN;
    }
}
