package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SlotLabelPatterns.*;
import static io.github.maltenn.skyblockultimate.features.items.SlotText.AQUA;
import static io.github.maltenn.skyblockultimate.features.items.SlotText.GOLD;
import static io.github.maltenn.skyblockultimate.features.items.SlotText.GREEN;
import static io.github.maltenn.skyblockultimate.features.items.SlotText.PINK;
import static io.github.maltenn.skyblockultimate.features.items.SlotText.RED;
import static io.github.maltenn.skyblockultimate.features.items.SlotText.WHITE;

import io.github.maltenn.skyblockultimate.api.item.EssencePatterns;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Map;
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
        if (settings.get(SlotText.EVOLVING) && EVOLVING_IDS.contains(id)) return evolving(item);
        if (settings.get(SlotText.DUNGEON_HEAD) && id.endsWith("_HEAD")) {
            int floor = headFloor(id);
            if (floor > 0) return number(floor, id.startsWith("DIAMOND_") ? AQUA : GOLD);
        }
        if (COUNTERS.containsKey(id) && settings.get(SlotText.COUNTERS)) return counter(item);
        return settings.get(SlotText.EDITION) ? edition(item) : Optional.empty();
    }

    /** The top left corner: which enchantment a book holds, or that a tool sits in the Hunting Toolkit. */
    static Optional<SlotDecoration> corner(SkyblockItem item, Settings settings) {
        if (item.id().equals("ENCHANTED_BOOK")) {
            if (item.enchantments().size() != 1 || !settings.get(SlotText.BOOK_NAME)) return Optional.empty();
            String enchant = item.enchantments().keySet().iterator().next();
            return Optional.of(SlotDecoration.corner(EnchantShort.of(enchant),
                    enchant.startsWith("ultimate_") ? PINK : WHITE));
        }
        String sack = settings.get(SlotText.SACK_NAME) ? sackName(item.id()) : "";
        if (!sack.isEmpty()) {
            return Optional.of(SlotDecoration.corner(sack, item.id().contains("ENCHANTED_") ? PINK : WHITE));
        }
        return settings.get(SlotText.TOOLKIT_MARK) && lore(TOOLKIT, item.lore()) != null
                ? Optional.of(SlotDecoration.corner("\u2752", RED)) : Optional.empty();
    }

    /** Two letters for a sack, different for every kind: {@code LARGE_ENCHANTED_FISHING_SACK} is {@code Fi}. */
    static String sackName(String id) {
        if (!id.endsWith("_SACK") || id.endsWith("INK_SACK") || id.equals("POCKET_SACK_IN_A_SACK")) return "";
        String kind = id.substring(0, id.length() - 5)
                .replaceFirst("^(?:BEGINNER|SMALL|MEDIUM|EXTRA_LARGE|LARGE)_", "").replaceFirst("^ENCHANTED_", "");
        return switch (kind) {
            case "LAVA_FISHING" -> "La";
            case "BRONZE_TROPHY_FISHING", "SILVER_TROPHY_FISHING" -> "TF";
            case "BRONZE_TROPHY_FROG", "SILVER_TROPHY_FROG" -> "Fr";
            case "WITCH" -> "Wt";
            default -> kind.length() < 2 ? "" : kind.charAt(0) + kind.substring(1, 2).toLowerCase(java.util.Locale.ROOT);
        };
    }

    // SkyHanni ItemDisplayOverlayFeatures.kt: a gold or diamond boss head shows its floor.
    private static int headFloor(String id) {
        return switch (id) {
            case "GOLD_BONZO_HEAD", "DIAMOND_BONZO_HEAD" -> 1;
            case "GOLD_SCARF_HEAD", "DIAMOND_SCARF_HEAD" -> 2;
            case "GOLD_PROFESSOR_HEAD", "DIAMOND_PROFESSOR_HEAD" -> 3;
            case "GOLD_THORN_HEAD", "DIAMOND_THORN_HEAD" -> 4;
            case "GOLD_LIVID_HEAD", "DIAMOND_LIVID_HEAD" -> 5;
            case "GOLD_SADAN_HEAD", "DIAMOND_SADAN_HEAD" -> 6;
            case "GOLD_NECRON_HEAD", "DIAMOND_NECRON_HEAD" -> 7;
            default -> 0;
        };
    }

    /** Low numbers are the ones collectors look for; never rounded, so five digits stay out. */
    private static Optional<SlotDecoration> edition(SkyblockItem item) {
        long edition = item.number("edition").map(Number::longValue).orElse(0L);
        return edition < 1 || edition > 9_999 ? Optional.empty()
                : text(Long.toString(edition), edition < 1_000 ? GOLD : WHITE);
    }

    // The items Skyblocker EvolvingItemAdder.java labels; other items may carry a "Current Bonus:" line too.
    private static final Set<String> EVOLVING_IDS = Set.of("NEW_BOTTLE_OF_JYRRE",
            "DARK_CACAO_TRUFFLE", "DISCRITE", "MOBY_DUCK", "ROSEWATER_FLASK", "NOT_VERY_MOLDY_BREAD",
            "TRAINING_WEIGHTS", "BOTTLE_OF_JYRRE");

    /** Accessories that count something, with the count their bonus stops growing at (0: it never does). */
    private static final Map<String, Integer> COUNTERS = Map.ofEntries(
            Map.entry("BLOOD_GOD_CREST", 1_000_000), Map.entry("BLOOD_GOD_SIGIL", 1_000_000),
            Map.entry("RUNEBOOK", 1_000), Map.entry("GENERAL_MEDALLION", 10_000), Map.entry("PULSE_RING", 0),
            Map.entry("SOULFLOW_PILE", 0), Map.entry("SOULFLOW_BATTERY", 0), Map.entry("SOULFLOW_SUPERCELL", 0),
            Map.entry("ARCHAEOLOGIST_COMPASS", 0), Map.entry("BEASTMASTER_CREST_COMMON", 0),
            Map.entry("BEASTMASTER_CREST_UNCOMMON", 0), Map.entry("BEASTMASTER_CREST_RARE", 0),
            Map.entry("BEASTMASTER_CREST_EPIC", 0), Map.entry("BEASTMASTER_CREST_LEGENDARY", 0));

    /** Finished counters have nothing left to say. A long way to a goal is a percentage. */
    private static Optional<SlotDecoration> counter(SkyblockItem item) {
        Matcher line = lore(ACCESSORY_COUNTER, item.lore());
        if (line == null) return Optional.empty();
        int count = count(line, "count");
        int goal = line.group("goal") == null ? COUNTERS.get(item.id()) : count(line, "goal");
        if (goal > 0 && count >= goal) return Optional.empty();
        if (line.group("goal") != null && goal >= 100) return text(count * 100L / goal + "%", WHITE);
        return number(count, item.id().startsWith("SOULFLOW_") ? AQUA : WHITE);
    }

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
                    book(slot, settings));
            case "brewing_stand" -> settings.get(SlotText.BREWING) ? BrewingStand.label(slot) : Optional.empty();
            case "bazaar_category" -> book(slot, settings);
            case Menu.UNKNOWN, "bestiary", "xp_task" -> byTitle(slot, menu.title(), settings);
            default -> Optional.empty();
        };
    }

    // Asked for every slot of every unknown menu.
    private static final TitleMatch BESTIARY_FAMILY_TITLE = new TitleMatch(BESTIARY_FAMILY);
    private static final TitleMatch UPGRADE_MENU_TITLE = new TitleMatch(UPGRADE_MENU);
    private static final TitleMatch DUNGEON_MENU_TITLE = new TitleMatch(DUNGEON_MENU);
    private static final TitleMatch CHIP_MENU_TITLE = new TitleMatch(CHIP_MENU);
    private static final TitleMatch ESSENCE_MENU_TITLE = new TitleMatch(ESSENCE_MENU);
    private static final TitleMatch ESSENCE_SHOP_TITLE = new TitleMatch(EssencePatterns.TITLE);
    private static final TitleMatch CHOOSE_PET_TITLE = new TitleMatch(CHOOSE_PET);
    private static final TitleMatch BINGO_CARD_TITLE = new TitleMatch(BINGO_CARD);
    private static final TitleMatch GUIDE_TITLE = new TitleMatch(GUIDE);
    private static final TitleMatch TAB_TITLE = new TitleMatch(TAB_MENU);
    private static final TitleMatch TAB_PAGE_TITLE = new TitleMatch(TAB_PAGE);

    private static final IconLabels FAMILIES = new IconLabels(
            List.of(BESTIARY_KILLS, LEVEL_SUFFIX, BESTIARY_COMPLETE), SlotLabels::family);

    private static Optional<SlotDecoration> byTitle(MenuItem slot, String title, Settings settings) {
        if (settings.get(SlotText.BESTIARY_TIER)
                && BESTIARY_FAMILY_TITLE.anchored(title)) return FAMILIES.get(slot);
        if (settings.get(SlotText.UPGRADE_TIER)
                && UPGRADE_MENU_TITLE.anchored(title)) return upgrade(slot);
        if (settings.get(SlotText.GUIDE_MARKS)) {
            Matcher guide = GUIDE_TITLE.anchored(title) ? match(GUIDE, title) : null;
            if (guide != null) return guide(slot, guide.start("stones") >= 0);
        }
        if (settings.get(SlotText.TAB_WIDGETS)) {
            if (TAB_TITLE.anchored(title)) return widget(lore(TAB_STATE, slot.lore()));
            if (TAB_PAGE_TITLE.anchored(title)) {
                return widget(slot.lore().isEmpty() ? null : match(TAB_CLICK, slot.lore().getLast()));
            }
        }
        if (settings.get(SlotText.DUNGEON_LEVELS)
                && DUNGEON_MENU_TITLE.anchored(title)) return dungeon(slot);
        if (settings.get(SlotText.CHIP_LEVELS) && CHIP_MENU_TITLE.anchored(title)) return chip(slot);
        if (settings.get(SlotText.ESSENCE_AMOUNT) && ESSENCE_MENU_TITLE.anchored(title)) {
            return slot.name().contains("Essence") ? essence(slot) : Optional.empty();
        }
        if ((settings.get(SlotText.ESSENCE_PERKS) || settings.get(SlotText.ESSENCE_AMOUNT))
                && ESSENCE_SHOP_TITLE.anchored(title)) return perk(slot, settings);
        if (settings.get(SlotText.AUTOPET_LEVEL) && CHOOSE_PET_TITLE.anchored(title)) return pet(slot);
        if (settings.get(SlotText.BINGO_PLACE) && BINGO_CARD_TITLE.anchored(title)) return bingo(slot);
        return Optional.empty();
    }

    // Skyblocker ChipLevelAdder.java: chips sit in slots 18 to 35, a grey dye is one not found yet.
    private static Optional<SlotDecoration> chip(MenuItem slot) {
        if (slot.slot() < 18 || slot.slot() > 35 || slot.itemId().equals("minecraft:gray_dye")
                || slot.lore().isEmpty()) return Optional.empty();
        Matcher line = match(CHIP_LEVEL, slot.lore().getFirst());
        if (line == null) return Optional.empty();
        int level = count(line, "level");
        int max = line.group("max") == null ? 0 : count(line, "max");
        // The rarity sets the maximum (10, 15, 20): gold when nothing is left, aqua when a higher rarity is next.
        return number(level, max == 0 || level < max ? WHITE : max >= 20 ? GOLD : AQUA);
    }

    private static Optional<SlotDecoration> essence(MenuItem slot) {
        Matcher line = lore(ESSENCE_OWNED, slot.lore());
        if (line == null) line = lore(EssencePatterns.HEADER, slot.lore());
        return line == null ? Optional.empty()
                : number(Long.parseLong(line.group("amount").replace(",", "")), AQUA);
    }

    // Skyblocker EssenceShopAdder.java: the name carries the next level until the perk is finished.
    private static Optional<SlotDecoration> perk(MenuItem slot, Settings settings) {
        Matcher name = match(LEVEL_SUFFIX, slot.name());
        if (name == null || Character.isDigit(name.group("level").charAt(0))) {
            return settings.get(SlotText.ESSENCE_AMOUNT) ? essence(slot) : Optional.empty();
        }
        if (!settings.get(SlotText.ESSENCE_PERKS)) return Optional.empty();
        int next = SlotText.level(name.group("level"));
        if (lore(EssencePatterns.DONE, slot.lore()) != null) return number(next, GOLD);
        return next <= 1 ? Optional.empty() : number(next - 1, WHITE);
    }

    // Skyblocker ChoosePetLevelAdder.java: pets sit in slots 9 to 44.
    private static Optional<SlotDecoration> pet(MenuItem slot) {
        if (slot.slot() < 9 || slot.slot() > 44 || !slot.itemId().equals("minecraft:player_head")
                || lore(PET_EXCEPTION, slot.lore()) != null) return Optional.empty();
        Matcher pet = null;
        for (String line : slot.lore()) {
            Matcher rule = match(PET_LEVEL, line);
            if (rule != null && rule.start("rule") >= 0) {
                pet = rule;
                break;
            }
        }
        if (pet == null) pet = match(PET_LEVEL, slot.name());
        if (pet == null) return Optional.empty();
        return SlotText.petLevel(pet.group("name").strip().toUpperCase(java.util.Locale.ROOT).replace(' ', '_'), count(pet, "level"));
    }

    private static Optional<SlotDecoration> bingo(MenuItem slot) {
        if (slot.lore().isEmpty() || match(BINGO_DONE, slot.lore().getLast()) == null) return Optional.empty();
        Matcher line = lore(BINGO_RANK, slot.lore());
        if (line == null) return Optional.empty();
        int rank = count(line, "rank");
        return rank < 1 || rank > 9_999 ? Optional.empty() : text(Integer.toString(rank), GOLD);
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

    private static Optional<SlotDecoration> widget(Matcher state) {
        return state == null ? Optional.empty() : mark(state.start("on") >= 0);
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

    private static Optional<SlotDecoration> book(MenuItem slot, Settings settings) {
        if (!settings.get(SlotText.BOOK_LEVEL) && !settings.get(SlotText.BOOK_NAME)
                || !slot.itemId().equals("minecraft:enchanted_book")) return Optional.empty();
        Matcher name = match(BAZAAR_BOOK, slot.name());
        if (name == null) return Optional.empty();
        var level = settings.get(SlotText.BOOK_LEVEL)
                ? text(Format.roman(SlotText.level(name.group("level"))), AQUA) : Optional.<SlotDecoration>empty();
        if (!settings.get(SlotText.BOOK_NAME)) return level;
        String enchant = slot.name().strip();
        String corner = EnchantShort.of(enchant.substring(0, enchant.lastIndexOf(' ')));
        int colour = enchant.startsWith("Ultimate ") ? PINK : WHITE;
        return Optional.of(level.map(mark -> mark.withCorner(corner, colour))
                .orElseGet(() -> SlotDecoration.corner(corner, colour)));
    }

    private static Matcher lore(TextPattern pattern, List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            Matcher line = match(pattern, lines.get(i));
            if (line != null) return line;
        }
        return null;
    }

    static Matcher match(TextPattern pattern, String input) {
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
