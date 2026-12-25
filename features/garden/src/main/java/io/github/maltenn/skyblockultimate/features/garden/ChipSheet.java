package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.OptionalLong;

/** What the open Manage Chips menu says about each chip. */
record ChipSheet(List<Chip> chips) {
    private static final int FIRST = 18, LAST = 35;
    private static final String SUFFIX = " Chip";
    static final int TOP = 20;

    /**
     * @param cap highest level at this rarity: 10, 15 or 20
     * @param price Sowdust for the next level, when the menu shows it
     * @param redeem copies the menu still asks for the next rarity
     */
    record Chip(int slot, String name, int level, int cap, OptionalLong price, OptionalInt redeem) {
        /** The chip as an item, a Bazaar product. */
        String itemId() {
            return name.toUpperCase(Locale.ROOT).replace(' ', '_') + "_GARDEN_CHIP";
        }

        boolean done() {
            return level >= TOP;
        }

        /** No further level at this rarity: only more copies of the chip help. */
        boolean capped() {
            return !done() && level >= cap;
        }

        /** Copies to the next rarity. A whole step (1, then 4, then 16) when the menu does not say how many are in. */
        int copies() {
            return cap >= TOP ? 0 : redeem.orElse(cap >= 15 ? 16 : 4);
        }

        /** Whether {@link #copies()} may be too many. */
        boolean atMost() {
            return redeem.isEmpty();
        }

        String nextRarity() {
            return cap >= 15 ? "Legendary" : "Epic";
        }

        /** Sowdust from the cap to the next one, from docs/game/guides/greenhouse.md: 5.25M, 13.25M and 25M in total. */
        long sowdustAfterCap() {
            return cap >= 15 ? 11_750_000 : 8_000_000;
        }

        /** What the Garden's own shops ask for one, empty when none sells it. */
        String shop(int count) {
            return switch (name) {
                case "Cropshot" -> count * 500 + " Brass";
                case "Sowledge" -> count * 200 + " Brass";
                case "Mechamind" -> count + " Gold medals";
                case "Overdrive" -> count * 2 + " Gold medals";
                default -> "";
            };
        }
    }

    static ChipSheet read(Menu menu) {
        var chips = new ArrayList<Chip>();
        for (MenuItem item : menu.items()) {
            // Gray dye is a chip that was never redeemed.
            if (item.slot() < FIRST || item.slot() > LAST || !item.name().endsWith(SUFFIX) || item.lore().isEmpty()
                    || item.itemId().equals("minecraft:gray_dye")) continue;
            var level = ChipPatterns.LEVEL.compiled().matcher(item.lore().getFirst());
            if (!level.matches()) continue;
            int at = Integer.parseInt(level.group("level"));
            var copies = OptionalInt.empty();
            var price = OptionalLong.empty();
            String rarity = "";
            for (String line : item.lore()) {
                var redeem = ChipPatterns.COPIES.compiled().matcher(line);
                if (redeem.matches()) {
                    copies = OptionalInt.of(Integer.parseInt(redeem.group("count")));
                    rarity = redeem.group("rarity");
                }
                var cost = ChipPatterns.PRICE.compiled().matcher(line.strip());
                if (cost.matches()) price = OptionalLong.of(Long.parseLong(cost.group("amount").replace(",", "")));
            }
            int cap = level.group("max") != null ? Integer.parseInt(level.group("max"))
                    : rarity.equals("EPIC") ? 10 : rarity.equals("LEGENDARY") ? 15 : at > 15 ? TOP : 0;
            // Neither the line nor the rarity says how far it goes.
            if (cap == 0) continue;
            String name = item.name().substring(0, item.name().length() - SUFFIX.length());
            chips.add(new Chip(item.slot(), name, at, cap, at < cap ? price : OptionalLong.empty(), copies));
        }
        return new ChipSheet(List.copyOf(chips));
    }
}
