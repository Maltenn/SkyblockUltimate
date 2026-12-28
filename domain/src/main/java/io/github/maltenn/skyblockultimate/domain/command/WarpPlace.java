package io.github.maltenn.skyblockultimate.domain.command;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * An island as the place a warp leads to: its name and the colour it stands for on the way.
 *
 * @param rgb a colour of ours, light enough to be darkened
 */
public record WarpPlace(String island, String name, int rgb) {
    private static final List<WarpCatalog> WARPS = WarpCatalog.merge(List.of());
    private static final Map<String, Integer> COLORS = Map.ofEntries(
            Map.entry("private_island", 0x8FD98A), Map.entry("hub", 0x8FB4FF), Map.entry("dungeon_hub", 0xFF8A94),
            Map.entry("dungeon", 0xFF8A94), Map.entry("farming_islands", 0xF2D16B), Map.entry("the_park", 0x6FCF7A),
            Map.entry("galatea", 0x5FD8C0), Map.entry("gold_mine", 0xFFC95E), Map.entry("deep_caverns", 0x6FB0E8),
            Map.entry("dwarven_mines", 0x6FE0D0), Map.entry("crystal_hollows", 0xC79BFF), Map.entry("glacite_mineshafts", 0x9FDDFF),
            Map.entry("spiders_den", 0xD08A8A), Map.entry("the_end", 0xB08CFF), Map.entry("crimson_isle", 0xFF9F6B),
            Map.entry("kuudras_hollow", 0xFF7A4A), Map.entry("garden", 0x7BE88F), Map.entry("jerrys_workshop", 0x8FE6FF),
            Map.entry("the_rift", 0xD77BFF), Map.entry("backwater_bayou", 0x7FCFA0), Map.entry("torrhus_canyon", 0xE8A56B),
            Map.entry("lotus_atoll", 0xFF9EC4));
    /** Islands no warp word leads to. */
    private static final Map<String, String> NAMES = Map.of("dungeon", "The Catacombs", "kuudras_hollow", "Kuudra's Hollow",
            "glacite_mineshafts", "Glacite Mineshaft");

    /** The island with this Hypixel mode or id of ours; empty for one we do not know. */
    public static Optional<WarpPlace> at(String mode) {
        String id = Islands.id(mode);
        Integer color = COLORS.get(id);
        if (color == null) {
            return Optional.empty();
        }
        String name = NAMES.get(id);
        for (int i = 0; name == null && i < WARPS.size(); i++) {
            name = WARPS.get(i).island().equals(id) ? WARPS.get(i).name() : null;
        }
        return name == null ? Optional.empty() : Optional.of(new WarpPlace(id, name, color));
    }

    /** Where a command the player sent leads, without its slash; empty when it is no warp or could go anywhere. */
    public static Optional<WarpPlace> of(String command) {
        String[] words = command.strip().toLowerCase(Locale.ROOT).split("\\s+");
        if (words.length == 1) {
            return switch (words[0]) {
                case "is", "island" -> at("private_island");
                case "hub" -> at("hub");
                default -> Optional.empty();
            };
        }
        if (words.length != 2 || !words[0].equals("warp")) {
            return Optional.empty();
        }
        if (words[1].equals("home") || words[1].equals("island")) {
            return at("private_island");
        }
        return WARPS.stream().filter(warp -> warp.warp().equals(words[1]) || warp.aliases().contains(words[1])).findFirst()
                .flatMap(warp -> at(warp.island()));
    }
}
