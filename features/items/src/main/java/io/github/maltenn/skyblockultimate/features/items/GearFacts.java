package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.AbilityLore;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StatPatterns;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * What a piece of gear says about itself, read from its lore for {@link ItemCompare}.
 *
 * @param stats by name, in the order of the lore
 * @param bonuses set bonuses by name, with how many pieces they take (0 when the line does not say)
 */
record GearFacts(Map<String, Stat> stats, Map<String, Integer> bonuses, Set<String> abilities) {
    /**
     * @param value what the piece gives everywhere, with everything on it
     * @param dungeon what it gives in dungeons, the same as {@code value} for a piece without a dungeon bracket
     */
    record Stat(double value, double dungeon, String unit) {
        static final Stat NONE = new Stat(0, 0, "");
    }

    static final GearFacts EMPTY = new GearFacts(Map.of(), Map.of(), Set.of());

    static GearFacts of(SkyblockItem item) {
        var stats = new LinkedHashMap<String, Stat>();
        var bonuses = new LinkedHashMap<String, Integer>();
        var stat = StatPatterns.STAT.compiled().matcher("");
        var power = StatPatterns.BREAKING_POWER.compiled().matcher("");
        var bonus = StatPatterns.SET_BONUS.compiled().matcher("");
        for (String raw : item.lore()) {
            String line = raw.strip();
            if (line.indexOf(':') < 0) {
                if (power.reset(line).matches()) {
                    double value = Double.parseDouble(power.group("value"));
                    stats.putIfAbsent("Breaking Power", new Stat(value, value, ""));
                }
            } else if (stat.reset(line).matches()) {
                String text = stat.group("value");
                double value = number(text);
                char end = text.charAt(text.length() - 1);
                stats.putIfAbsent(stat.group("name"), new Stat(value,
                        item.isDungeonItem() ? dungeon(stat.group("bonus"), value) : value,
                        end == '%' || end == 's' ? String.valueOf(end) : ""));
            } else if (bonus.reset(line).matches()) {
                bonuses.putIfAbsent(bonus.group("name"), bonus.group("total") == null ? 0 : Integer.parseInt(bonus.group("total")));
            }
        }
        var abilities = new LinkedHashSet<String>();
        for (var ability : AbilityLore.read(item)) abilities.add(ability.name());
        return new GearFacts(stats, bonuses, abilities);
    }

    /** The last round bracket of a dungeon item is what it gives there. It is never smaller than the plain value. */
    private static double dungeon(String brackets, double value) {
        if (brackets == null || !brackets.endsWith(")")) return value;
        double last = number(brackets.substring(brackets.lastIndexOf('(') + 1, brackets.length() - 1));
        return Math.signum(last) == Math.signum(value) && Math.abs(last) >= Math.abs(value) ? last : value;
    }

    private static double number(String text) {
        var digits = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '0' && c <= '9' || c == '.' || c == '-') digits.append(c);
        }
        try {
            return Double.parseDouble(digits.toString());
        } catch (NumberFormatException odd) {
            return 0;
        }
    }

    /**
     * The place a piece takes: only pieces of the same kind stand in for each other. Empty for what is no gear.
     * A farming tool stands in for the lower tiers of its own crop only.
     */
    static String kind(SkyblockItem item) {
        if (item.pet().isPresent()) return "pet";
        String type = MissingUpgrades.plain(item.type());
        var worn = WornKind.ofType(type);
        if (worn.isPresent()) return worn.get().name();
        return switch (type) {
            case "HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS" -> type;
            case "SWORD", "LONGSWORD" -> "sword";
            case "BOW", "SHORTBOW" -> "bow";
            case "PICKAXE", "DRILL", "GAUNTLET" -> "pickaxe";
            case "HOE", "FARMING TOOL" -> "crop " + ReforgeJobs.plainId(item).replaceFirst("_[0-9]$", "");
            case "AXE", "SHOVEL", "FISHING ROD", "WAND", "VACUUM", "FISHING NET" -> type;
            case "ACCESSORY", "HATCESSORY" -> "accessory";
            default -> "";
        };
    }

    /** The inventory slot of a piece of armor. */
    static OptionalInt armorSlot(String kind) {
        return switch (kind) {
            case "BOOTS" -> OptionalInt.of(36);
            case "LEGGINGS" -> OptionalInt.of(37);
            case "CHESTPLATE" -> OptionalInt.of(38);
            case "HELMET" -> OptionalInt.of(39);
            default -> OptionalInt.empty();
        };
    }

    /** Equipment as it was last seen: the game sends its stack only while the Equipment menu is open. */
    static Optional<SkyblockItem> worn(WornSlot slot) {
        if (slot.state() != WornSlot.State.WORN || slot.tip().size() < 2) return Optional.empty();
        List<String> lore = new ArrayList<>();
        for (String line : slot.tip().subList(1, slot.tip().size())) lore.add(line.replaceAll("\u00a7.", ""));
        var known = WornFacts.read(slot);
        String type = slot.typeWord();
        // The dungeon mark decides how the brackets read.
        for (String line : lore) if (WornKind.typeLine(line).isPresent() && line.contains("DUNGEON ")) type = "DUNGEON " + type;
        return Optional.of(new SkyblockItem(slot.skyblockId().orElse(""), Optional.empty(), slot.name(), lore, 1,
                known.flatMap(SkyblockItem::rarity).or(slot::rarity), type,
                known.map(SkyblockItem::recombobulated).orElse(false), known.flatMap(SkyblockItem::reforge),
                known.map(SkyblockItem::stars).orElse(0), 0, false,
                known.map(SkyblockItem::enchantments).orElse(Map.of()), known.map(SkyblockItem::gems).orElse(Map.of()),
                known.map(SkyblockItem::unlockedGemSlots).orElse(List.of()), Optional.empty(), Map.of()));
    }

    /** Whether both are one and the same thing, or cannot be told apart. */
    static boolean same(SkyblockItem one, SkyblockItem other) {
        if (one == other) return true;
        if (one.uuid().isPresent() && other.uuid().isPresent()) return one.uuid().equals(other.uuid());
        return one.id().equals(other.id()) && one.name().equals(other.name()) && one.stars() == other.stars()
                && one.enchantments().equals(other.enchantments()) && of(one).equals(of(other));
    }

    static int color(SkyblockItem item) {
        return item.rarity().map(Rarity::rgb).orElse(0xFFFFFF);
    }
}
