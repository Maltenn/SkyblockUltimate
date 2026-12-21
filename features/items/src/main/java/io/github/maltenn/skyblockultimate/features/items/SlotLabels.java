package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SlotLabelPatterns.*;
import static io.github.maltenn.skyblockultimate.features.items.SlotText.AQUA;
import static io.github.maltenn.skyblockultimate.features.items.SlotText.GOLD;
import static io.github.maltenn.skyblockultimate.features.items.SlotText.GREEN;
import static io.github.maltenn.skyblockultimate.features.items.SlotText.RED;
import static io.github.maltenn.skyblockultimate.features.items.SlotText.WHITE;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;

/** Read only this stack or this menu snapshot. No selection or player state survives a call. */
final class SlotLabels {
    private SlotLabels() {
    }

    static Optional<SlotDecoration> item(SkyblockItem item, Settings settings) {
        String id = item.id();
        if (settings.get(SlotText.MASTER_STAR) && id.endsWith("_MASTER_STAR")) return star(id);
        if (settings.get(SlotText.MASTER_SKULL) && id.startsWith("MASTER_SKULL_TIER_")) return skull(id);
        if (settings.get(SlotText.KUUDRA_KEY) && item.name().endsWith(KUUDRA_KEY.anchor().orElseThrow())) {
            return key(item.name());
        }
        if (settings.get(SlotText.DUNGEON_POTION) && item.name().startsWith(DUNGEON_POTION.anchor().orElseThrow())) {
            var potion = potion(item.name());
            if (potion.isPresent()) return potion;
        }
        if (settings.get(SlotText.RANCHERS_SPEED) && id.equals("RANCHERS_BOOTS")) return speed(item, settings);
        if (settings.get(SlotText.PREHISTORIC_EGG) && id.equals("PREHISTORIC_EGG")) return egg(item);
        if (settings.get(SlotText.LARVA_HOOK) && id.equals("LARVA_HOOK")) return harvests(item);
        if (settings.get(SlotText.VACUUM_PESTS) && (id.contains("VACUUM") || id.equals("HOOVERIUS"))) {
            return pests(item);
        }
        return settings.get(SlotText.EVOLVING) && EVOLVING_IDS.contains(id) ? evolving(item) : Optional.empty();
    }

    // The items Skyblocker EvolvingItemAdder.java labels; other items may carry a "Current Bonus:" line too.
    private static final Set<String> EVOLVING_IDS = Set.of("NEW_BOTTLE_OF_JYRRE",
            "DARK_CACAO_TRUFFLE", "DISCRITE", "MOBY_DUCK", "ROSEWATER_FLASK", "NOT_VERY_MOLDY_BREAD",
            "TRAINING_WEIGHTS", "BOTTLE_OF_JYRRE");

    private static Optional<SlotDecoration> star(String id) {
        int tier = switch (id) {
            case "FIRST_MASTER_STAR" -> 1;
            case "SECOND_MASTER_STAR" -> 2;
            case "THIRD_MASTER_STAR" -> 3;
            case "FOURTH_MASTER_STAR" -> 4;
            case "FIFTH_MASTER_STAR" -> 5;
            default -> 0;
        };
        return tier == 0 ? Optional.empty() : number(tier, RED);
    }

    private static Optional<SlotDecoration> skull(String id) {
        int start = "MASTER_SKULL_TIER_".length();
        if (id.length() <= start || id.length() > start + 3) return Optional.empty();
        for (int i = start; i < id.length(); i++) {
            if (id.charAt(i) < '0' || id.charAt(i) > '9') return Optional.empty();
        }
        return text(id.substring(start), AQUA);
    }

    private static Optional<SlotDecoration> key(String name) {
        Matcher key = match(KUUDRA_KEY, name);
        if (key == null) return Optional.empty();
        return switch (key.group("tier")) {
            case null -> text("1", WHITE);
            case "Basic" -> text("1", WHITE);
            case "Hot" -> text("2", AQUA);
            case "Burning" -> text("3", GREEN);
            case "Fiery" -> text("4", GOLD);
            case "Infernal" -> text("5", RED);
            default -> Optional.empty();
        };
    }

    private static Optional<SlotDecoration> potion(String name) {
        Matcher potion = match(DUNGEON_POTION, name);
        if (potion == null) return Optional.empty();
        int level = SlotText.level(potion.group("level"));
        return number(level, level >= 6 ? GOLD : level >= 3 ? AQUA : WHITE);
    }

    private static Optional<SlotDecoration> speed(SkyblockItem item, Settings settings) {
        int speed = attributeOrLore(item, "ranchers_speed", RANCHER_SPEED, "speed");
        return number(speed, speed > settings.get(SlotText.RANCHERS_CAP) ? RED : GREEN);
    }

    private static Optional<SlotDecoration> egg(SkyblockItem item) {
        return number(attributeOrLore(item, "blocks_walked", EGG_DISTANCE, "blocks"), WHITE);
    }

    private static int attributeOrLore(SkyblockItem item, String key, TextPattern pattern, String group) {
        Number raw = item.number(key).orElse(null);
        if (raw != null && raw.doubleValue() >= 0 && raw.doubleValue() == raw.intValue()) return raw.intValue();
        Matcher line = lore(pattern, item.lore());
        return line == null ? -1 : count(line, group);
    }

    private static Optional<SlotDecoration> evolving(SkyblockItem item) {
        Matcher line = lore(EVOLVING_BONUS, item.lore());
        return line == null ? Optional.empty() : number(Double.parseDouble(line.group("bonus")), GREEN);
    }

    private static Optional<SlotDecoration> harvests(SkyblockItem item) {
        Matcher line = lore(LARVA_HARVESTS, item.lore());
        if (line == null) return Optional.empty();
        int left = count(line, "left");
        return number(left, left <= 1 ? RED : left <= 3 ? GOLD : GREEN);
    }

    private static Optional<SlotDecoration> pests(SkyblockItem item) {
        Matcher line = lore(VACUUM_PESTS, item.lore());
        if (line == null || lore(LISTED, item.lore()) != null) return Optional.empty();
        int pests = count(line, "pests");
        if (pests >= 1000) return number(pests, GOLD);
        return pests >= 40 ? text("40+", GOLD) : number(pests, WHITE);
    }

    static Optional<SlotDecoration> menu(MenuItem slot, Menu menu, Settings settings) {
        return switch (menu.type()) {
            case "skyblock_menu" -> settings.get(SlotText.SKYBLOCK_LEVEL) ? skyblock(slot) : Optional.empty();
            case "garden_upgrades" -> settings.get(SlotText.UPGRADE_TIER) ? upgrade(slot) : Optional.empty();
            case "stats_tuning" -> settings.get(SlotText.STATS_TUNING) ? tuning(slot) : Optional.empty();
            case "community_shop" -> settings.get(SlotText.COMMUNITY_UPGRADES)
                    ? community(slot, menu) : Optional.empty();
            case "bazaar_item" -> byTitle(slot, menu.title(), settings).or(() ->
                    settings.get(SlotText.BOOK_LEVEL) ? book(slot) : Optional.empty());
            case "bazaar_category" -> settings.get(SlotText.BOOK_LEVEL) ? book(slot) : Optional.empty();
            case Menu.UNKNOWN, "bestiary" -> byTitle(slot, menu.title(), settings);
            default -> Optional.empty();
        };
    }

    private static Optional<SlotDecoration> byTitle(MenuItem slot, String title, Settings settings) {
        if (settings.get(SlotText.BESTIARY_TIER)
                && match(BESTIARY_FAMILY, title) != null) return family(slot);
        if (settings.get(SlotText.UPGRADE_TIER)
                && match(UPGRADE_MENU, title) != null) return upgrade(slot);
        if (settings.get(SlotText.GUIDE_MARKS)) {
            Matcher guide = match(GUIDE, title);
            if (guide != null) return guide(slot, guide.start("stones") >= 0);
        }
        if (settings.get(SlotText.DUNGEON_LEVELS)
                && match(DUNGEON_MENU, title) != null) return dungeon(slot);
        return Optional.empty();
    }

    private static Optional<SlotDecoration> skyblock(MenuItem slot) {
        Matcher line = lore(SKYBLOCK_LEVEL, slot.lore());
        return line == null ? Optional.empty() : text(line.group("level"), AQUA);
    }

    private static Optional<SlotDecoration> family(MenuItem slot) {
        if (slot.itemId().equals("minecraft:gray_dye") || lore(BESTIARY_KILLS, slot.lore()) == null) {
            return Optional.empty();
        }
        Matcher name = match(LEVEL_SUFFIX, slot.name());
        if (name == null) return Optional.empty();
        int tier = SlotText.level(name.group("level"));
        return number(tier, lore(BESTIARY_COMPLETE, slot.lore()) != null ? GOLD : WHITE);
    }

    private static Optional<SlotDecoration> upgrade(MenuItem slot) {
        Matcher line = lore(UPGRADE_TIER, slot.lore());
        if (line == null) return Optional.empty();
        int tier = count(line, "tier");
        int max = count(line, "max");
        return tier > max ? Optional.empty() : number(tier, tier == max ? GOLD : WHITE);
    }

    private static Optional<SlotDecoration> tuning(MenuItem slot) {
        Matcher line = lore(TUNING_UNASSIGNED, slot.lore());
        boolean summary = line != null;
        if (!summary) line = lore(TUNING_STAT, slot.lore());
        if (line == null) return Optional.empty();
        int points = count(line, "points");
        return points == 0 ? Optional.empty() : number(points, summary ? GOLD : WHITE);
    }

    private static Optional<SlotDecoration> guide(MenuItem slot, boolean stones) {
        Matcher name = match(GUIDE_MARK, slot.name());
        if (name != null) return mark("✔✓".contains(name.group("mark")));
        if (!stones) return Optional.empty();
        Matcher line = lore(STONE_LEARNED, slot.lore());
        return line == null ? Optional.empty() : mark(line.start("yes") >= 0);
    }

    private static Optional<SlotDecoration> mark(boolean done) {
        return done ? text("✔", GREEN) : text("✖", RED);
    }

    private static Optional<SlotDecoration> community(MenuItem slot, Menu menu) {
        // Skyblocker CommunityShopAdder.java: upgrades sit in slots 18 to 44, below the tab rows.
        if (slot.slot() < 18 || slot.slot() > 44) return Optional.empty();
        Matcher name = match(LEVEL_SUFFIX, slot.name());
        if (name == null || Character.isDigit(name.group("level").charAt(0)) || !selected(menu)) {
            return Optional.empty();
        }
        Matcher state = slot.lore().isEmpty() ? null : match(UPGRADE_STATE, slot.lore().getLast());
        if (state == null) return number(SlotText.level(name.group("level")), WHITE);
        if (state.start("maxed") >= 0) return text("Max", GOLD);
        return state.start("upgrading") >= 0 ? text("...", AQUA) : mark(true);
    }

    // Skyblocker CommunityShopAdder.java: the tab marks are panes in slots 10 to 14, lime under the open tab;
    // slot 11 is the second tab, Account and Profile Upgrades.
    private static boolean selected(Menu menu) {
        MenuItem marker = menu.item(UPGRADES_MARK).orElse(null);
        return marker != null && marker.itemId().equals("minecraft:lime_stained_glass_pane");
    }

    private static final int UPGRADES_MARK = 11;

    private static Optional<SlotDecoration> dungeon(MenuItem slot) {
        Matcher level = match(CLASS_LEVEL, slot.name());
        if (level == null) level = match(CATACOMBS, slot.name());
        return level == null ? Optional.empty() : number(SlotText.level(level.group("level")), WHITE);
    }

    private static Optional<SlotDecoration> book(MenuItem slot) {
        if (!slot.itemId().equals("minecraft:enchanted_book")) return Optional.empty();
        Matcher name = match(BAZAAR_BOOK, slot.name());
        return name == null ? Optional.empty() : text(Format.roman(SlotText.level(name.group("level"))), AQUA);
    }

    private static Matcher lore(TextPattern pattern, List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            Matcher line = match(pattern, lines.get(i));
            if (line != null) return line;
        }
        return null;
    }

    private static Matcher match(TextPattern pattern, String input) {
        if (pattern.anchor().isPresent() && !input.contains(pattern.anchor().get())) return null;
        Matcher matcher = pattern.compiled().matcher(input.strip());
        return matcher.matches() ? matcher : null;
    }

    // All number groups are bounded to at most nine digits by the patterns.
    private static int count(Matcher line, String group) {
        return Integer.parseInt(line.group(group).replace(",", ""));
    }

    private static Optional<SlotDecoration> number(double value, int colour) {
        if (value < 0) return Optional.empty();
        if (value < 1000 && value == (int) value) return text(Integer.toString((int) value), colour);
        String label = Format.shortNumber(value);
        if (label.length() > 4) {
            double unit = value >= 1e9 ? 1e9 : value >= 1e6 ? 1e6 : value >= 1000 ? 1000 : 1;
            label = Format.shortNumber(Math.round(value / unit) * unit);
        }
        return text(label, colour);
    }

    private static Optional<SlotDecoration> text(String value, int colour) {
        return Optional.of(SlotDecoration.text(value, colour));
    }
}
