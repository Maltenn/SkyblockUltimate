package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;

/** @param petRarity a pet's rarity, which Hypixel only tells by the colour of its name */
record DropLine(String kind, String rarity, String item, long count, OptionalLong magicFind,
                OptionalDouble bonus, String raw, Optional<Rarity> petRarity) {
    static final String DYE = "dye";

    static DropLine of(TextMatch match) {
        String kind = match.group("kind");
        String rarity = kind.substring(0, kind.length() - " DROP!".length()).toLowerCase(Locale.ROOT).replace(' ', '_');
        String group = match.group("item") == null ? "ditem" : "item";
        String item = match.group(group).strip();
        var groups = match.result().namedGroups();
        long count = 1;
        for (String name : new String[]{"count", "xcount", "dcount"}) {
            if (groups.containsKey(name) && match.group(name) != null) count = match.number(name);
        }
        var mf = match.group("mf") == null ? OptionalLong.empty() : OptionalLong.of(match.number("mf"));
        var bonus = groups.containsKey("bonus") && match.group("bonus") != null
                ? OptionalDouble.of(Double.parseDouble(match.group("bonus").replace(",", ""))) : OptionalDouble.empty();
        var pet = rarity.equals("pet") || item.endsWith(" Pet") ? Rarity.ofColour(match.colour(group))
                : Optional.<Rarity>empty();
        return new DropLine(kind, rarity, item, count, mf, bonus, match.text(), pet);
    }

    static DropLine dye(TextMatch match) {
        return new DropLine("DYE DROP!", DYE, match.group("dye"), 1, OptionalLong.empty(), OptionalDouble.empty(),
                match.text(), Optional.empty());
    }

    DropLine as(String newItem, long newCount) {
        return new DropLine(kind, rarity, newItem, newCount, magicFind, bonus, raw, petRarity);
    }

    /** {@code RARE DROP! You dug out a Griffin Feather!}: the player's own find, never a share. */
    boolean dug() {
        return raw.contains(" DROP! You dug out ");
    }

    /** {@code PET DROP! Slug} and today's {@code RARE DROP! Baby Yeti Pet}. */
    boolean pet() {
        return rarity.equals("pet") || item.endsWith(" Pet");
    }

    String petName() {
        return item.endsWith(" Pet") ? item.substring(0, item.length() - " Pet".length()) : item;
    }

    /** The name that says what it is: {@code EPIC Slug}, {@code Smite VI}, else the item. */
    String name() {
        return petRarity.map(r -> r.display() + " " + item)
                .or(() -> DropNames.bookTitle(item)).orElse(item);
    }
}
