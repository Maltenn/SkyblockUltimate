package io.github.maltenn.skyblockultimate.features.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;

/** Only lore observations survive a profile change. */
final class CruxBook {
    record Kind(String name, int tier, long current, long needed, boolean maxed, long estimated) {}
    record Change(String kind, int oldTier, int newTier) {}
    record Update(List<Change> changes, boolean allMaxed) {}

    private static final List<String> MARKS = List.of("-", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");
    private final Map<String, Kind> kinds = new LinkedHashMap<>();
    private final Map<String, String> areas = new LinkedHashMap<>();
    private long synced = -1;

    static boolean candidate(String name, String id) {
        return CruxPatterns.ITEM.compiled().matcher(name).matches() || id.toLowerCase(Locale.ROOT).contains("crux");
    }

    static Optional<List<Kind>> read(String name, String skyblockId, List<String> lore) {
        if (!candidate(name, skyblockId)) return Optional.empty();
        List<Kind> result = new ArrayList<>();
        for (String line : lore) {
            if (CruxPatterns.BONUS_HEADING.compiled().matcher(line).matches()) break;
            var match = CruxPatterns.PROGRESS.compiled().matcher(line);
            boolean maxed = !match.matches();
            if (maxed) {
                match = CruxPatterns.MAXED.compiled().matcher(line);
                if (!match.matches()) continue;
            }
            try {
                String mark = match.group("tier");
                int tier = mark == null ? 0 : MARKS.indexOf(mark.toUpperCase(Locale.ROOT));
                if (tier < 0) tier = Integer.parseInt(mark);
                long current = maxed ? 0 : Long.parseLong(match.group("current").replace(",", ""));
                long needed = maxed ? 0 : Long.parseLong(match.group("needed").replace(",", ""));
                if (maxed || needed > 0)
                    result.add(new Kind(match.group("kind"), tier, Math.min(current, needed), needed, maxed, 0));
            } catch (NumberFormatException ignored) {
                // One oversized count should not hide other kinds.
            }
        }
        return result.isEmpty() ? Optional.empty() : Optional.of(List.copyOf(result));
    }

    Update update(List<Kind> fresh, long now) {
        List<Change> changes = new ArrayList<>();
        for (Kind k : fresh) {
            Kind old = kinds.get(k.name());
            if (old != null && k.tier() > old.tier()) changes.add(new Change(k.name(), old.tier(), k.tier()));
        }
        kinds.clear();
        for (Kind k : fresh) kinds.put(k.name(), new Kind(k.name(), k.tier(), k.current(), k.needed(), k.maxed(), 0));
        synced = now;
        return new Update(List.copyOf(changes), !kinds.isEmpty() && maxed() == kinds.size());
    }

    void resetEstimates() {
        kinds.replaceAll((name, k) -> k.estimated() == 0 ? k :
                new Kind(name, k.tier(), k.current(), k.needed(), k.maxed(), 0));
    }

    boolean kill(String mobName) {
        return estimate(mobName).isPresent();
    }

    /** Return the pre-kill row so reaching the threshold is an edge, even on repeated deaths. */
    Optional<Kind> estimate(String mobName) {
        var words = CruxPatterns.WORD.compiled().matcher(mobName);
        var before = kinds.values().stream().filter(k -> {
            words.reset();
            while (words.find()) {
                int end = words.start() + k.name().length();
                if (mobName.regionMatches(true, words.start(), k.name(), 0, k.name().length())
                        && (end == mobName.length() || !Character.isLetterOrDigit(mobName.charAt(end))
                            && mobName.charAt(end) != '_')) return true;
            }
            return false;
        })
                .max(Comparator.comparingInt(k -> k.name().length()));
        before.filter(k -> !k.maxed() && left(k) > 0).ifPresent(k ->
                kinds.put(k.name(), new Kind(k.name(), k.tier(), k.current(), k.needed(), false, k.estimated() + 1)));
        return before;
    }

    static long left(Kind k) { return Math.max(0, k.needed() - k.current() - k.estimated()); }

    static double fraction(Kind k) {
        return k.maxed() ? 1 : Math.min(1, (k.current() + (double) k.estimated()) / k.needed());
    }

    double overall() { return kinds.values().stream().mapToDouble(CruxBook::fraction).average().orElse(0); }
    long maxed() { return kinds.values().stream().filter(Kind::maxed).count(); }
    int size() { return kinds.size(); }
    long synced() { return synced; }
    Kind kind(String name) { return kinds.get(name); }
    Optional<Kind> here(String area) { return Optional.ofNullable(kinds.get(areas.get(area))); }

    List<Kind> sorted() {
        return kinds.values().stream().sorted(Comparator.comparing(Kind::maxed).thenComparingLong(CruxBook::left)).toList();
    }

    Optional<Kind> next(Optional<String> preferredKind) {
        return preferredKind.map(kinds::get).filter(k -> !k.maxed())
                .or(() -> sorted().stream().filter(k -> !k.maxed()).findFirst());
    }

    boolean learnArea(String area, String kind) {
        return !area.isBlank() && !area.contains(";") && !area.contains("=") && !kind.equals(areas.put(area, kind));
    }

    Map<String, String> labels() {
        var rows = new StringJoiner(";");
        for (Kind k : kinds.values())
            rows.add(k.name() + "|" + k.tier() + "|" + k.current() + "|" + k.needed() + "|" + k.maxed());
        var zones = new StringJoiner(";");
        areas.forEach((area, name) -> zones.add(area + "=" + name));
        return Map.of("kinds", rows.toString(), "areas", zones.toString(), "synced", Long.toString(synced));
    }

    static CruxBook restore(Map<String, String> labels) {
        var book = new CruxBook();
        for (String row : labels.getOrDefault("kinds", "").split(";")) {
            String[] f = row.split("\\|");
            if (f.length != 5 || !f[0].matches("[a-zA-Z ]+")) continue;
            try {
                int tier = Integer.parseInt(f[1]);
                long current = Long.parseLong(f[2]), needed = Long.parseLong(f[3]);
                boolean maxed = Boolean.parseBoolean(f[4]);
                if (tier >= 0 && current >= 0 && current <= needed && (maxed || needed > 0))
                    book.kinds.put(f[0], new Kind(f[0], tier, current, needed, maxed, 0));
            } catch (NumberFormatException ignored) {
                // Ignore damaged rows independently.
            }
        }
        for (String row : labels.getOrDefault("areas", "").split(";")) {
            String[] f = row.split("=");
            if (f.length == 2) book.learnArea(f[0], f[1]);
        }
        try {
            book.synced = Long.parseLong(labels.getOrDefault("synced", "-1"));
        } catch (NumberFormatException ignored) {
            // Unknown age.
        }
        return book;
    }
}
