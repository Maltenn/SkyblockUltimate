package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

final class DyeColours {
    private static final List<String> WORDS = List.of("white", "orange", "magenta", "light_blue",
            "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");
    private static final Set<String> FAMILIES = Set.of("dye", "wool", "stained_glass", "stained_glass_pane",
            "terracotta", "concrete", "concrete_powder", "carpet", "candle", "bed", "banner", "shulker_box");
    private static final String VANILLA = "minecraft:";

    private DyeColours() {}

    static Optional<String> fromTitle(String words) {
        if (words == null) return Optional.empty();
        String colour = words.strip().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (colour.equals("silver")) colour = "light_gray";
        return WORDS.contains(colour) ? Optional.of(colour) : Optional.empty();
    }

    static Optional<String> ofItem(String itemId) {
        if (itemId == null || !itemId.startsWith(VANILLA)) return Optional.empty();
        String path = itemId.substring(VANILLA.length());
        return switch (path) {
            case "bone_meal" -> Optional.of("white");
            case "lapis_lazuli" -> Optional.of("blue");
            case "cocoa_beans" -> Optional.of("brown");
            case "ink_sac" -> Optional.of("black");
            default -> colouredFamily(path);
        };
    }

    private static Optional<String> colouredFamily(String path) {
        // Try the longest possible colour prefix first, keeping the whole family name.
        for (int split = path.lastIndexOf('_'); split > 0; split = path.lastIndexOf('_', split - 1)) {
            String colour = path.substring(0, split);
            if (WORDS.contains(colour) && FAMILIES.contains(path.substring(split + 1))) return Optional.of(colour);
        }
        return Optional.empty();
    }
}
