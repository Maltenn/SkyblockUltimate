package io.github.maltenn.skyblockultimate.features.social;

import io.github.maltenn.skyblockultimate.api.presence.PresenceActivity;
import io.github.maltenn.skyblockultimate.api.presence.RichPresence;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.HashSet;
import java.util.Set;

final class PresenceText {
    record Snapshot(String islandId, String area, String floor, String slayerBoss, String profileMode,
            String crop, String stacking, String held, int awayMinutes) {
        Snapshot(String islandId, String area, String floor, String slayerBoss, String profileMode) {
            this(islandId, area, floor, slayerBoss, profileMode, "", "", "", 0);
        }

        Snapshot {
            islandId = Islands.id(islandId);
            if (islandId.equals("private_island") || islandId.equals("garden")) area = "";
        }
    }

    record Options(String details, String state, String customDetails, String customState, String privacy, String timer) {}

    private static final Set<String> MONEY = Set.of("skyblock.purse", "skyblock.bits", "skyblock.bank",
            "skyblock.gems", "coins.", "prices.");
    private static final Set<String> LOCATION = Set.of("skyblock.island", "skyblock.area", "skyblock.tab.area",
            "dungeon.", "slayer.", "garden.");

    private PresenceText() {}

    static PresenceActivity build(Snapshot s, Options o, long arrival, long session) {
        boolean streamer = o.privacy().equals("streamer");
        Set<String> hidden = new HashSet<>();
        hidden.add("skyblock.server");
        if (streamer || o.privacy().equals("no_coins")) hidden.addAll(MONEY);
        if (streamer || o.privacy().equals("no_location")) hidden.addAll(LOCATION);
        if (streamer) return new PresenceActivity("Playing SkyBlock", "", "", "", 0, hidden);
        long start = switch (o.timer()) {
            case "session" -> session;
            case "island" -> arrival;
            default -> 0;
        };
        String caption = hidden.contains("skyblock.island") ? "" : RichPresence.literal(IslandNames.name(s.islandId()));
        return new PresenceActivity(line(s, o.details(), o.customDetails(), hidden),
                line(s, o.state(), o.customState(), hidden), caption, "", start, hidden);
    }

    /** The most telling thing first. Without a location only what does not give it away. */
    private static String activity(Snapshot s, boolean location, boolean floor) {
        if (s.awayMinutes() > 0) return "Away for " + away(s.awayMinutes());
        if (location) {
            if (floor) return RichPresence.literal("In " + s.floor());
            if (!s.slayerBoss().isBlank()) return RichPresence.literal("Slayer: " + s.slayerBoss());
            if (!s.crop().isBlank()) return RichPresence.literal("Farming " + s.crop()) + " · milestone {garden.milestone.tier}";
        }
        if (!s.stacking().isBlank()) return RichPresence.literal(s.stacking()) + " · {items.held_stacking_count:short}";
        return location ? RichPresence.literal(s.area()) : "";
    }

    static String away(int minutes) {
        return minutes < 60 ? minutes + " min" : minutes / 60 + " h";
    }

    private static String line(Snapshot s, String choice, String custom, Set<String> hidden) {
        boolean location = !hidden.contains("skyblock.island");
        boolean floor = s.islandId().equals("dungeon") && !s.floor().isBlank();
        return switch (choice) {
            case "island" -> location ? RichPresence.literal(floor ? "Catacombs " + s.floor()
                    : IslandNames.name(s.islandId())) : "SkyBlock";
            case "area" -> location ? RichPresence.literal(s.area()) : "";
            case "activity" -> activity(s, location, floor);
            case "held" -> RichPresence.literal(s.held());
            case "purse" -> hidden.contains("skyblock.purse") ? "" : "{skyblock.purse:short} coins";
            case "bits" -> hidden.contains("skyblock.bits") ? "" : "{skyblock.bits:short} bits";
            case "level" -> "Level {skyblock.level}";
            case "custom" -> custom.length() <= 500 ? custom : "";
            default -> "";
        };
    }
}
