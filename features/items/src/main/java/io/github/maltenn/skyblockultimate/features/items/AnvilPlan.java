package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.Format.roman;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.*;
import java.util.function.Function;

final class AnvilPlan {
    private AnvilPlan() {}

    enum Kind { UPGRADE, RAISE, ADD, KEEP_WASTED, AT_CAP, REPLACES_ULTIMATE, CONFLICT, NOT_COMBINABLE, UNKNOWN }

    // Remember the displaced enchant for warnings even when several partners are possible.
    record Step(String id, int left, int right, int result, Kind kind, String partner) {
        Step(String id, int left, int right, int result, Kind kind) {
            this(id, left, right, result, kind, "");
        }

        boolean useful() {
            return kind == Kind.UPGRADE || kind == Kind.RAISE || kind == Kind.ADD;
        }

        boolean wasted() {
            return kind == Kind.KEEP_WASTED || kind == Kind.REPLACES_ULTIMATE || kind == Kind.NOT_COMBINABLE;
        }

        boolean warning() {
            return wasted() || kind == Kind.CONFLICT;
        }
    }

    record Plan(List<Step> steps, boolean fromPreview) {
        boolean useful() { return steps.stream().anyMatch(Step::useful); }
        boolean warning() { return steps.stream().anyMatch(Step::warning); }
    }

    // Unverified: wiki via docs/game/items-gear.md
    private static final List<Set<String>> CONFLICTS = List.of(
            Set.of("syphon", "life_steal"), Set.of("drain", "life_steal"), Set.of("drain", "mana_steal"),
            Set.of("first_strike", "triple_strike"), Set.of("execute", "prosecute"), Set.of("execute", "PROSECUTE"),
            Set.of("giant_killer", "titan_killer"));

    static Plan plan(SkyblockItem left, SkyblockItem right, Function<String, OptionalInt> bazaarTop) {
        return new Plan(right.enchantments().keySet().stream().sorted().map(id ->
                predict(left, id, right.enchantments().get(id), bazaarTop.apply(id))).toList(), false);
    }

    private static Step predict(SkyblockItem left, String id, int r, OptionalInt top) {
        var enchants = left.enchantments();
        int l = enchants.getOrDefault(id, 0);
        var rule = EnchantTable.rule(id, left.type(), top).orElse(null);
        if (rule != null && rule.kind() == EnchantTable.Kind.STACKING) {
            return new Step(id, l, r, l, Kind.NOT_COMBINABLE);
        }
        if (rule != null && rule.kind() == EnchantTable.Kind.ULTIMATE) {
            for (String old : enchants.keySet()) {
                if (old.startsWith("ultimate_") && !old.equals(id)) {
                    return new Step(id, enchants.get(old), r, r, Kind.REPLACES_ULTIMATE, old);
                }
            }
        }
        for (var pair : CONFLICTS) {
            if (!pair.contains(id)) continue;
            for (String other : pair) {
                if (!other.equals(id) && enchants.containsKey(other)) {
                    return new Step(id, l, r, r, Kind.CONFLICT, other);
                }
            }
        }
        if (l > r) return new Step(id, l, r, l, Kind.KEEP_WASTED);
        if (l < r) return new Step(id, l, r, r, l == 0 ? Kind.ADD : Kind.RAISE);
        if (rule == null) return new Step(id, l, r, -1, Kind.UNKNOWN);
        int cap = rule.kind() == EnchantTable.Kind.ULTIMATE ? rule.max() : rule.table();
        return r < cap ? new Step(id, l, r, r + 1, Kind.UPGRADE) : new Step(id, l, r, r, Kind.AT_CAP);
    }

    static Plan fromPreview(SkyblockItem left, SkyblockItem right, SkyblockItem preview) {
        var steps = new ArrayList<Step>();
        for (var entry : new TreeMap<>(preview.enchantments()).entrySet()) {
            String id = entry.getKey();
            int result = entry.getValue();
            int l = left.enchantments().getOrDefault(id, 0);
            int r = right.enchantments().getOrDefault(id, 0);
            if (l == result && r == 0) continue;
            Kind kind;
            if (l == 0) kind = Kind.ADD;
            else if (l == r && result > l) kind = Kind.UPGRADE;
            else if (result > l) kind = Kind.RAISE;
            else if (r < result) kind = Kind.KEEP_WASTED;
            else kind = Kind.AT_CAP;
            steps.add(new Step(id, l, r, result, kind));
        }
        return new Plan(List.copyOf(steps), true);
    }

    private static String name(String id) {
        String label = ProductNames.enchantmentName(id);
        return label.length() <= MenuValue.NAME_LIMIT ? label : label.substring(0, MenuValue.NAME_LIMIT - 1) + "…";
    }

    static String text(Step step) {
        String name = name(step.id());
        String left = roman(step.left());
        String right = roman(step.right());
        String result = step.result() < 0 ? "" : roman(step.result());
        return switch (step.kind()) {
            case UNKNOWN -> name + " " + left + " + " + right;
            case UPGRADE -> name + " " + left + " + " + right + " → " + result;
            case RAISE -> name + " " + left + " → " + result;
            case ADD -> name + " " + result + " added";
            case KEEP_WASTED -> name + " " + result + " kept · book " + right + " wasted";
            case AT_CAP -> name + " " + result + " at max for books";
            case REPLACES_ULTIMATE -> name(step.partner()) + " " + left + " replaced by " + name + " " + right;
            case CONFLICT -> name + " conflicts with " + name(step.partner());
            case NOT_COMBINABLE -> name + " can't be combined";
        };
    }
}
