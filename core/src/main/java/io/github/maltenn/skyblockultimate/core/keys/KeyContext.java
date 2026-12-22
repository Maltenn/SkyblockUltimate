package io.github.maltenn.skyblockultimate.core.keys;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/** Short names over the same published values that rules and widgets see. */
public final class KeyContext {
    private static final Map<String, String> ALIASES = Map.of(
            "island", "skyblock.island", "area", "skyblock.area", "server", "skyblock.server",
            "class", "dungeon.team_my_class", "floor", "dungeon.floor", "mayor", "mayor.name",
            "minister", "minister.name", "plot", "garden.plot", "held", "skyblock.held_item");

    private KeyContext() {}

    public record Modifiers(boolean shift, boolean ctrl, boolean alt) {
        public static final Modifiers NONE = new Modifiers(false, false, false);
    }

    public static Function<String, Object> lookup(Function<String, Object> byName, Modifiers modifiers) {
        return name -> switch (name) {
            case "shift" -> modifiers.shift();
            case "ctrl" -> modifiers.ctrl();
            case "alt" -> modifiers.alt();
            default -> byName.apply(ALIASES.getOrDefault(name, name));
        };
    }

    public static List<String> names() {
        return Stream.concat(ALIASES.keySet().stream().sorted(), Stream.of("shift", "ctrl", "alt")).toList();
    }

    public static List<String> explain(KeyPlan plan, Function<String, Object> lookup) {
        List<String> lines = new ArrayList<>();
        boolean chosen = false;
        for (KeyVariant variant : plan.variants()) {
            boolean yes = variant.condition().test(lookup);
            lines.add((lines.size() + 1) + (yes ? " yes" : " no")
                    + (yes && !chosen ? " → /" + KeyTemplate.preview(variant.command(), lookup) : ""));
            chosen |= yes;
        }
        String fallback = plan.otherwise().isEmpty() ? "nothing" : "/" + KeyTemplate.preview(plan.otherwise(), lookup);
        lines.add("otherwise " + (chosen ? "" : "→ ") + fallback);
        return lines;
    }
}
