package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;

/** The displayed amounts already include Fann's bonuses and discounts. Zero means unavailable. */
record FannOffer(String type, Optional<Pet> pet, double earned, double daily, double coins, double bits) {
    record Pet(PetInfo info, Optional<String> uuid) {}

    static Optional<FannOffer> read(MenuContents contents) {
        var menu = contents.menu().orElse(null);
        if (menu == null || !FannPatterns.matches(menu.title())) return Optional.empty();
        List<String> begin = List.of();
        String type = "";
        boolean untilLevel = false;
        double days = 0;
        for (var button : menu.items()) {
            var lore = button.lore();
            switch (button.slot()) {
                case 15 -> untilLevel = selection(lore, FannPatterns.MODE, "mode").equals("Until Specific Level");
                case 22 -> begin = lore;
                case 24 -> days = amount(lore, FannPatterns.DAYS);
                case 33 -> type = selection(lore, FannPatterns.TYPE, "type");
                default -> { }
            }
        }
        double daily = amount(begin, FannPatterns.DAILY);
        double earned = amount(begin, FannPatterns.TOTAL);
        if (untilLevel) {
            var time = match(begin, FannPatterns.TIME);
            if (time != null) {
                days = (Double.parseDouble(time.group("d")) * 86400 + Double.parseDouble(time.group("h")) * 3600
                        + Double.parseDouble(time.group("m")) * 60 + Double.parseDouble(time.group("s"))) / 86400;
            }
            earned = daily * days;
        } else if (earned == 0) {
            earned = daily * days;
        }
        if (!Double.isFinite(earned) || earned <= 0) return Optional.empty();
        boolean free = type.equals("Free");
        return Optional.of(new FannOffer(type, singlePet(contents), earned, daily,
                free ? 0 : amount(begin, FannPatterns.COINS), free ? 0 : amount(begin, FannPatterns.BITS)));
    }

    static Optional<Pet> singlePet(MenuContents contents) {
        Pet found = null;
        for (var item : contents.items()) {
            if (item.pet().isEmpty()) continue;
            var info = item.pet().orElseThrow();
            if (found != null || info.type().isBlank() || !Double.isFinite(info.exp()) || info.exp() < 0) {
                return Optional.empty();
            }
            found = new Pet(info, item.uuid());
        }
        return Optional.ofNullable(found);
    }

    private static Matcher match(List<String> lines, TextPattern pattern) {
        var matcher = pattern.compiled().matcher("");
        for (String line : lines) if (matcher.reset(line).matches()) return matcher;
        return null;
    }

    private static String selection(List<String> lines, TextPattern pattern, String group) {
        var matcher = match(lines, pattern);
        return matcher == null ? "" : matcher.group(group);
    }

    private static double amount(List<String> lines, TextPattern pattern) {
        return OrderPatterns.number(selection(lines, pattern, "amount"));
    }
}
