package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaGearPatterns.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.util.*;

final class DianaGearRead {
    static final List<String> SLOTS = List.of("helmet", "chestplate", "leggings", "boots",
            "necklace", "cloak", "belt", "gloves");

    record Piece(String id, String name, Double mf, Double tracking, int tiers, int looting,
                 int chain, int level, String held) {
        static Piece named(String id, String name) {
            return new Piece(id, name, null, null, -1, -1, -1, -1, "");
        }

        boolean mythos() {
            return id.equals("MYTHOS_BRACELET") || id.startsWith("MYTHOS_")
                    && SLOTS.subList(0, 7).contains(id.substring(7).toLowerCase(Locale.ROOT));
        }

        boolean blade() {
            return id.equals("DAEDALUS_AXE") || id.equals("STARRED_DAEDALUS_AXE");
        }

        String identity() {
            return id.startsWith("GRIFFIN;") ? id + ":" + held : id;
        }
    }

    static boolean equipment(Menu menu) {
        return menu.type().equals("equipment_and_stats") && !menu.title().contains("Equipment Sets");
    }

    static boolean panel(Menu menu) {
        return equipment(menu) || menu.type().equals("pets") || LineMatch.of(TITLE, menu.title()) != null;
    }

    static String slot(SkyblockItem item) {
        String type = item.type().toLowerCase(Locale.ROOT).replace("dungeon ", "");
        return type.equals("bracelet") ? "gloves" : type;
    }

    static boolean relevant(SkyblockItem item) {
        return lootingBook(item) || DianaGearTable.DATA.containsKey(item.id()) || item.id().startsWith("MYTHOS_")
                || DianaCrownReading.crown(item) || SpadeCheck.spade(item)
                || item.pet().filter(p -> p.type().equals("GRIFFIN")).isPresent();
    }

    private static boolean lootingBook(SkyblockItem item) {
        return item.id().equals("ENCHANTED_BOOK") && looting(item) >= 7;
    }

    /**
     * Its level of today's seven. An item keeps the old {@code looting} until Hypixel converts it, and the old top
     * level 5 is worth 7 now. Source: SBO AchievementManager.kt.
     */
    static int looting(SkyblockItem item) {
        int now = item.enchantments().getOrDefault("looting_new", 0), old = item.enchantments().getOrDefault("looting", 0);
        return Math.max(now, old == 5 ? 7 : old);
    }

    static Piece piece(SkyblockItem item) {
        if (lootingBook(item)) return Piece.named("ENCHANTMENT_LOOTING_7", item.name());
        var pet = item.pet().filter(p -> p.type().equals("GRIFFIN")).orElse(null);
        String id = pet != null ? "GRIFFIN;" + pet.tier().ordinal()
                : DianaCrownReading.crown(item) ? "CROWN_OF_AVARICE" : item.id();
        var text = new StringJoiner(" ");
        for (String line : item.lore()) text.add(line.strip());
        String joined = text.toString();
        var bonus = LineMatch.of(FIND, joined);
        Double mf = bonus != null ? number(bonus.group("amount")) : null;
        var burrow = LineMatch.of(BURROW, joined);
        Double tracking = burrow != null ? number(burrow.group("amount")) : null;
        boolean avarice = DianaCrownReading.crown(item);
        int tiers = -1;
        for (String line : item.lore()) {
            var tier = LineMatch.of(TIERS, line);
            if (tier != null) tiers = integer(tier.group(1));
            var total = tiers >= 0 || avarice ? LineMatch.of(DianaCrownPatterns.MAGIC_FIND, line) : null;
            if (total != null) {
                mf = number(total.group("mf"));
                break;
            }
            String plain = line.replace(": +", ": ");
            var m = DianaRatePatterns.read(DianaRatePatterns.TAB_MF, plain);
            if (mf == null && m.isPresent() && !id.endsWith("DAEDALUS_AXE")) mf = m.getAsDouble();
            var t = DianaRatePatterns.read(DianaRatePatterns.TAB_TRACKING, plain);
            if (t.isEmpty()) t = DianaRatePatterns.read(DianaRatePatterns.MENU_TRACKING, line);
            if (tracking == null && t.isPresent()) tracking = t.getAsDouble();
        }
        var crown = DianaCrownReading.read(item);
        if (crown.isPresent() && crown.get().magicFind().isPresent()) mf = crown.get().magicFind().getAsDouble();
        var set = LineMatch.of(SET, joined);
        int setPieces = set != null ? integer(set.group(1)) : -1;
        var chain = LineMatch.of(CHAIN, joined);
        int length = chain != null ? integer(chain.group(1)) : -1;
        if (length < 0 && SpadeCheck.spade(item) && item.reforge().filter("erudite"::equalsIgnoreCase).isPresent()) {
            Double base = DianaGearTable.amount(id, "chain");
            // Negative lengths distinguish estimates from a measured chain length.
            if (base != null) length = -base.intValue() - DianaGearTable.amount("ERUDITE", "extra chain").intValue();
        }
        return new Piece(id, item.name(), mf, tracking, tiers, looting(item),
                length, pet == null ? setPieces : pet.level().orElse(-1),
                pet == null ? "" : pet.heldItem().orElse(""));
    }

    private static int integer(String text) {
        try { return Integer.parseInt(text.replace(",", "")); }
        catch (NumberFormatException ignored) { return -1; }
    }

    private static double number(String text) {
        return Double.parseDouble(text.replace(",", ""));
    }

    static String sourceName(MenuItem item) {
        return item.name().equals("Magic Find") && !item.lore().isEmpty()
                ? item.name() + "/" + item.lore().getFirst() : item.name();
    }

    private static boolean ticked(String line) {
        int start = 0;
        while (start < line.length() && Character.isWhitespace(line.charAt(start))) start++;
        return start < line.length() && "✔✓✖✗".indexOf(line.charAt(start)) >= 0;
    }

    static Map<String, Double> facts(Menu menu) {
        var facts = new LinkedHashMap<String, Double>();
        var title = LineMatch.of(TITLE, menu.title());
        // Only "(3/3)" gives a perk a level. A corrected expression may write that differently.
        var perks = PERK.compiled();
        boolean builtIn = perks.pattern().equals(PERK.regex());
        String prefix = title != null ? title.group(1) + "/" : null;
        for (var item : menu.items()) {
            for (String line : item.lore()) {
                if (prefix != null) {
                    var value = FLAT.compiled().matcher(line);
                    var part = PART.compiled().matcher(line);
                    if (value.matches()) {
                        String name = sourceName(item);
                        facts.put(prefix + name, number(value.group("amount")));
                    } else if (part.matches()) facts.put(prefix + part.group("name"), number(part.group("amount")));
                }
                if (!ticked(line) || builtIn && line.indexOf('(') < 0) continue;
                var perk = perks.matcher(line);
                if (perk.matches() && perk.group(3) != null)
                    facts.put("perk/" + perk.group(2), (double) integer(perk.group(3)));
            }
        }
        return facts;
    }
}
