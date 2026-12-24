package io.github.maltenn.skyblockultimate.features.items;

import java.util.Locale;
import java.util.Map;

/**
 * An enchantment in at most three letters for the corner of its book. One word gives its first three
 * letters ({@code Sha}), more give their initials ({@code FS}), Turbo books a T and the crop. The table
 * holds only the enchantments whose short form would be another one's.
 */
final class EnchantShort {
    private EnchantShort() {
    }

    private static final Map<String, String> CLASHES = Map.ofEntries(
            Map.entry("chance", "Chc"), Map.entry("charm", "Chm"), Map.entry("expertise", "Xpt"),
            Map.entry("luck_of_the_sea", "Lot"), Map.entry("magmarizer", "Mgm"), Map.entry("prosecute", "Psc"),
            Map.entry("prosperity", "Psp"), Map.entry("respite", "Rst"), Map.entry("thunderbolt", "Thb"),
            Map.entry("turbo_cactus", "TCt"), Map.entry("turbo_cacti", "TCt"), Map.entry("turbo_cane", "TCn"),
            Map.entry("wise", "Wse"), Map.entry("refrigerate", "Rfg"), Map.entry("last_stand", "LSt"),
            Map.entry("flash", "Fsh"), Map.entry("combo", "Cmb"),
            Map.entry("looting_new", "Loo"),
            // The game shows these two under other names (Skyblocker EnchantmentAbbreviationAdder.java).
            Map.entry("aiming", "DT"), Map.entry("arcane", "WS"), Map.entry("woodsplitter", "WS"));

    /** @param enchant an id such as {@code ultimate_wise}, or the name in the menu such as {@code Ultimate Wise} */
    static String of(String enchant) {
        String id = enchant.strip().toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        if (id.startsWith("ultimate_")) id = id.substring("ultimate_".length());
        String known = CLASHES.get(id);
        if (known != null) return known;
        String[] words = id.split("_+");
        if (words.length == 1) return start(id, 3);
        if (words[0].equals("turbo")) return "T" + start(words[1], 2);
        StringBuilder initials = new StringBuilder(3);
        for (String word : words) {
            if (!word.isEmpty() && initials.length() < 3) initials.append(Character.toUpperCase(word.charAt(0)));
        }
        return initials.toString();
    }

    private static String start(String word, int letters) {
        String cut = word.substring(0, Math.min(letters, word.length()));
        return cut.isEmpty() ? cut : Character.toUpperCase(cut.charAt(0)) + cut.substring(1);
    }
}
