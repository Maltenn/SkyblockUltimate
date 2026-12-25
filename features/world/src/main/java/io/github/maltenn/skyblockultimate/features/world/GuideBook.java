package io.github.maltenn.skyblockultimate.features.world;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.StringJoiner;

/** A profile's Guide in menu order. A percentage has no implied objective count. */
final class GuideBook {
    static final List<String> ZONES = List.of("Wyld Woods", "Black Lagoon", "West Village",
            "Dreadfarm", "Mirrorverse", "Village Plaza", "Living Cave", "Colosseum",
            "Stillgore Château", "Mountaintop", "Wizard Tower", "Rift Gallery");
    static final List<String> FOLDED_ZONES = ZONES.stream().map(GuideBook::fold).toList();

    record Objective(String category, String name, boolean done, Optional<String> zone) {}
    record Progress(int done, int total, double percent) {
        Progress(int done, int total) { this(done, total, -1); }
        Progress {
            if (done < 0 || total < done || percent != -1 && !(total == 0 && percent >= 0 && percent <= 100))
                throw new IllegalArgumentException();
        }
        int left() { return total - done; }
        boolean unfinished() { return percent >= 0 ? percent < 100 : left() > 0; }
        String remaining() {
            return percent >= 0 ? (int) Math.ceil(100 - percent) + "%" : Integer.toString(left());
        }
        String encode() { return percent >= 0 ? percent + "%" : done + "/" + total; }

        static Progress parse(String text) {
            if (text.endsWith("%")) return new Progress(0, 0, Double.parseDouble(text.substring(0, text.length() - 1)));
            String[] pair = text.split("/", -1);
            if (pair.length != 2) throw new IllegalArgumentException();
            return new Progress(Integer.parseInt(pair[0]), Integer.parseInt(pair[1]));
        }
    }

    private final Map<String, Progress> counts = new LinkedHashMap<>();
    private final Map<String, List<Objective>> pages = new LinkedHashMap<>();
    private long lastSync = -1;

    static String fold(String text) {
        int plain = 0;
        while (plain < text.length() && text.charAt(plain) < 128) plain++;
        if (plain == text.length()) return text.toLowerCase(Locale.ROOT); // nothing to take apart
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    static Optional<String> zone(String text) {
        return zone(text, false);
    }

    static Optional<String> zone(String text, boolean suffixOnly) {
        String plain = fold(text);
        var match = RiftGuidePatterns.ZONE.compiled().matcher(plain);
        while (match.find()) {
            if (!suffixOnly || match.end() == plain.length()) {
                return Optional.of(ZONES.get(FOLDED_ZONES.indexOf(match.group())));
            }
        }
        return Optional.empty();
    }

    void overview(Map<String, Progress> progress, long now) {
        Map<String, Progress> ordered = new LinkedHashMap<>();
        progress.forEach((name, count) -> {
            Progress known = counts.get(name);
            boolean keepCount = count.percent() >= 0 && known != null && known.total() > 0;
            ordered.put(name, pages.containsKey(name) || keepCount ? known : count);
        });
        counts.forEach(ordered::putIfAbsent);
        counts.clear();
        counts.putAll(ordered);
        lastSync = now;
    }

    List<Objective> page(String category, List<Objective> items, long now) {
        var previous = pages.put(category, List.copyOf(items));
        int done = (int) items.stream().filter(Objective::done).count();
        counts.put(category, new Progress(done, items.size()));
        lastSync = now;
        if (previous == null) return List.of();
        var missing = previous.stream().filter(o -> !o.done()).map(Objective::name).toList();
        return items.stream().filter(o -> o.done() && missing.contains(o.name())).toList();
    }

    long lastSync() { return lastSync; }
    long done() { return counts.values().stream().mapToLong(Progress::done).sum(); }
    long total() { return counts.values().stream().mapToLong(Progress::total).sum(); }
    long left() { return total() - done(); }
    Progress progress(String category) { return counts.get(category); }

    List<String> categoriesByLeft() {
        return counts.keySet().stream().filter(c -> progress(c).unfinished())
                .sorted(Comparator.comparingInt((String c) -> progress(c).left()).reversed()).toList();
    }

    OptionalLong leftIn(String area) {
        var here = zone(area);
        if (here.isEmpty()) return OptionalLong.empty();
        var known = pages.values().stream().flatMap(List::stream).filter(o -> o.zone().equals(here)).toList();
        return known.isEmpty() ? OptionalLong.empty() : OptionalLong.of(known.stream().filter(o -> !o.done()).count());
    }

    Optional<Objective> next(String area) {
        var here = zone(area);
        return counts.keySet().stream().flatMap(c -> pages.getOrDefault(c, List.of()).stream())
                .filter(o -> !o.done()).min(Comparator.comparingInt(o ->
                        here.isPresent() && here.equals(o.zone()) ? 0 : progress(o.category()).left()));
    }

    private static String escape(String text) {
        return text.replace("%", "%25").replace("|", "%7C").replace("\n", "%0A")
                .replace("\r", "%0D").replace("=", "%3D").replace("/", "%2F");
    }

    private static String decode(String text) {
        String value = text.replace("%7C", "|").replace("%0A", "\n").replace("%0D", "\r")
                .replace("%3D", "=").replace("%2F", "/").replace("%25", "%");
        if (value.isBlank() || !escape(value).equals(text)) throw new IllegalArgumentException();
        return value;
    }

    Map<String, String> labels() {
        if (lastSync < 0) return Map.of();
        var categories = new StringJoiner("\n");
        var objectives = new StringJoiner("\n");
        counts.forEach((category, count) -> {
            categories.add(escape(category) + "=" + count.encode());
            for (Objective o : pages.getOrDefault(category, List.of())) {
                objectives.add(escape(category) + "|" + escape(o.name()) + "|" + (o.done() ? "1" : "0")
                        + "|" + o.zone().orElse(""));
            }
        });
        return Map.of("categories", categories.toString(), "objectives", objectives.toString(),
                "synced", Long.toString(lastSync));
    }

    static GuideBook restore(Map<String, String> labels) {
        var book = new GuideBook();
        try {
            book.lastSync = Long.parseLong(labels.get("synced"));
            if (book.lastSync < 0) return new GuideBook();
            for (String line : labels.getOrDefault("categories", "").split("\n", -1)) {
                String[] parts = line.split("=", -1);
                if (parts.length != 2) return new GuideBook();
                var count = Progress.parse(parts[1]);
                if (book.counts.put(decode(parts[0]), count) != null) return new GuideBook();
            }
            for (String line : labels.getOrDefault("objectives", "").lines().toList()) {
                String[] p = line.split("\\|", -1);
                if (p.length != 4 || !(p[2].equals("0") || p[2].equals("1"))) return new GuideBook();
                String category = decode(p[0]);
                if (!p[3].isEmpty() && !ZONES.contains(p[3])) return new GuideBook();
                var item = new Objective(category, decode(p[1]), p[2].equals("1"),
                        p[3].isEmpty() ? Optional.empty() : Optional.of(p[3]));
                book.pages.computeIfAbsent(category, ignored -> new ArrayList<>()).add(item);
            }
            for (var entry : book.pages.entrySet()) {
                var items = entry.getValue();
                var actual = new Progress((int) items.stream().filter(Objective::done).count(), items.size());
                if (!actual.equals(book.progress(entry.getKey()))) return new GuideBook();
            }
            return book;
        } catch (IllegalArgumentException corrupt) {
            return new GuideBook();
        }
    }
}
