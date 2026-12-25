package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.regex.Matcher;

record FameReading(String rank, long total, String next, long need, double mult, long votes, long cookie,
                   List<String> lore) {
    static FameReading read(Menu menu) {
        if (menu == null || menu.items().isEmpty()) return null;
        if (menu.type().equals("community_shop")) {
            for (var item : menu.items()) {
                String rank = field(item.lore(), FamePatterns.SHOP, "rank");
                if (!rank.isEmpty()) return rankOnly(rank, item.lore());
            }
        }
        if (!menu.type().equals("booster_cookie")) return null;
        var fame = ItemMatches.named(menu, FamePatterns.BUTTON).orElse(null);
        if (fame == null) return null;
        var lore = fame.lore();
        var bits = ItemMatches.named(menu, FamePatterns.BITS).map(item -> item.lore()).orElse(List.of());
        String rank = field(lore, FamePatterns.RANK, "rank");
        if (rank.isEmpty()) return null;
        String next = "";
        long bar = 0;
        for (int i = 0; i < lore.size(); i++) {
            Matcher match = FamePatterns.NEXT.compiled().matcher(lore.get(i).strip());
            if (!match.matches()) continue;
            next = match.group("rank");
            if (i + 1 < lore.size()) {
                var progress = FamePatterns.BAR.compiled().matcher(lore.get(i + 1).strip());
                if (progress.matches()) bar = compact(progress.group("need"));
            }
            break;
        }
        var target = FameLadder.find(next);
        if (target != null && FameLadder.find(rank) != null
                && (bar == 0 || Math.abs(bar - target.fame()) <= target.fame() / 100)) bar = target.fame();
        String mult = field(lore, FamePatterns.MULT, "mult");
        if (mult.isEmpty()) mult = field(bits, FamePatterns.MULT, "mult");
        double multiplier = mult.isEmpty() ? 0 : Double.parseDouble(mult);
        return new FameReading(rank, number(lore, FamePatterns.TOTAL, "fame", -1), next, bar,
                Double.isFinite(multiplier) ? multiplier : 0, number(lore, FamePatterns.VOTES, "votes", 0),
                number(bits, FamePatterns.COOKIE, "bits", 0), lore);
    }

    static FameReading rankOnly(String rank, List<String> lore) {
        var next = FameLadder.next(rank);
        return new FameReading(rank, -1, next == null ? "" : next.name(), next == null ? 0 : next.fame(),
                0, 0, 0, lore);
    }

    private static String field(List<String> lore, TextPattern pattern, String key) {
        for (String line : lore) {
            var match = pattern.compiled().matcher(line.strip());
            if (match.matches()) return match.group(key);
        }
        return "";
    }

    private static long number(List<String> lore, TextPattern pattern, String key, long fallback) {
        try {
            String raw = field(lore, pattern, key);
            return raw.isEmpty() ? fallback : Long.parseLong(raw.replace(",", ""));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static long compact(String text) {
        long scale = switch (text.charAt(text.length() - 1)) {
            case 'k' -> 1000;
            case 'M' -> 1000000;
            case 'B' -> 1000000000;
            default -> 1;
        };
        return Math.round(Double.parseDouble(scale == 1 ? text : text.substring(0, text.length() - 1)) * scale);
    }
}
