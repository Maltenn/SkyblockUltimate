package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

record ParkQuestChain(int index, String name, List<String> aliases, List<String> givers, String area,
                      String woodId, OptionalLong asks, String unlocks, int level) {
    // Wiki only (The_Park and Quests, 2026-12-22). Level applies to the destination.
    // Mole Problems asks for the logs first (wiki, Molbert and Quests, 2026-12-25), then for three traps to place.
    static final List<ParkQuestChain> ALL = List.of(
            new ParkQuestChain(1, "Foraging Tutorial", List.of(), List.of("Lumber Jack"),
                    "Hub, Foraging Camp", "LOG", OptionalLong.of(20), "The Park (Birch Park)", 1),
            new ParkQuestChain(2, "Into the Woods", List.of(), List.of("Charlie"),
                    "Birch Park", "LOG:2", OptionalLong.of(64), "Spruce Woods · Park Travel Scroll", 2),
            new ParkQuestChain(3, "A Helping Hand", List.of(), List.of("Kelly"),
                    "Spruce Woods", "LOG:1", OptionalLong.of(128), "Dark Thicket", 3),
            new ParkQuestChain(4, "The Campfire Cult", List.of("Trial of Fire", "Trials of Fire"), List.of("Ryan"),
                    "Dark Thicket", "LOG_2:1", OptionalLong.of(256), "Savanna Woodland", 4),
            new ParkQuestChain(5, "The Rebuild", List.of(), List.of("Worker Xavier", "Melody", "Xavier"),
                    "Savanna Woodland", "LOG_2", OptionalLong.of(512), "Jungle Island", 5),
            new ParkQuestChain(6, "Mole Problems", List.of(), List.of("Molbert"),
                    "Jungle Island", "LOG:3", OptionalLong.of(512), "Galatea", 12));

    static Optional<ParkQuestChain> lookup(String text) {
        String key = text.strip();
        return ALL.stream().filter(q -> q.name.equalsIgnoreCase(key)
                || q.aliases.stream().anyMatch(key::equalsIgnoreCase)).findFirst();
    }

    String npc() {
        return index == 5 ? "Worker Xavier then Melody" : givers.getFirst();
    }

    /** One name for an NPC whose tag has two. */
    static String giver(String name) {
        return name.equals("Xavier") ? "Worker Xavier" : name;
    }

    /** Whom to talk to first. The same as {@link #last} where one NPC does it all. */
    String first() {
        return givers.getFirst();
    }

    String last() {
        return index == 5 ? "Melody" : first();
    }

    String wood() {
        return Woods.byId(woodId).orElseThrow().wood().name();
    }

    String item() {
        return wood() + " Logs";
    }
}
