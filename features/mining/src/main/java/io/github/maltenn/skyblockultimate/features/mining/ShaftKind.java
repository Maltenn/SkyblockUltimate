package io.github.maltenn.skyblockultimate.features.mining;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Which of the 34 mineshaft layouts this is, from the code in the sidebar.
 *
 * @param code as the game writes it, such as {@code TOPA_1}
 * @param name for the player, such as {@code Topaz 1}
 */
record ShaftKind(String code, String name) {
    private static final Map<String, String> LAYOUTS = Map.ofEntries(
            Map.entry("TOPA", "Topaz 12"), Map.entry("SAPP", "Sapphire 12"), Map.entry("AMET", "Amethyst 12"),
            Map.entry("AMBE", "Amber 12"), Map.entry("JADE", "Jade 12"), Map.entry("TITA", "Titanium 1"),
            Map.entry("UMBE", "Umber 1"), Map.entry("TUNG", "Tungsten 1"), Map.entry("FAIR", "Vanguard 1"),
            Map.entry("RUBY", "Ruby 12C"), Map.entry("ONYX", "Onyx 12C"), Map.entry("AQUA", "Aquamarine 12C"),
            Map.entry("CITR", "Citrine 12C"), Map.entry("PERI", "Peridot 12C"), Map.entry("JASP", "Jasper 1C"),
            Map.entry("OPAL", "Opal 1C"), Map.entry("LITT", "Littlefoot's Den L"));
    static final List<ShaftKind> ALL = all();

    private static List<ShaftKind> all() {
        var result = new ArrayList<ShaftKind>();
        LAYOUTS.entrySet().stream().sorted(Map.Entry.comparingByValue()).forEach(entry -> {
            int space = entry.getValue().lastIndexOf(' ');
            String name = entry.getValue().substring(0, space);
            String layouts = entry.getValue().substring(space + 1);
            for (char layout : layouts.toCharArray()) {
                String suffix = switch (layout) {
                    case 'C' -> " Crystal";
                    case 'L' -> "";
                    default -> layouts.contains("2") ? " " + layout : "";
                };
                result.add(new ShaftKind(entry.getKey() + "_" + layout, name + suffix));
            }
        });
        return List.copyOf(result);
    }

    static Optional<ShaftKind> read(List<String> sidebar, Pattern line) {
        for (String text : sidebar) {
            var match = line.matcher(text.strip());
            if (match.matches()) return ALL.stream().filter(kind -> kind.code().equals(match.group("code"))).findFirst();
        }
        return Optional.empty();
    }
}
