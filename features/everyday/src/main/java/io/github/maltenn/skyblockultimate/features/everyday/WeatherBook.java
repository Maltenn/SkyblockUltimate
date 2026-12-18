package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.features.everyday.WeatherPatterns.Reading;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Real-time estimates. Only transitions witnessed within a visit supply exact boundaries. */
final class WeatherBook {
    private static final long HOUR = 3_600_000;
    private static final long WET = HOUR / 3;
    private static final long CYCLE = 3 * HOUR;
    private static final String DEN = "spiders_den";
    private static final String PARK = "the_park";

    record Forecast(String type, String name, Optional<Integer> intensity, long startsAt,
                    Optional<Long> endsAt, String source) {
        long seconds(long now) {
            return Math.max(0, startsAt - now + 999) / 1000;
        }
    }

    record Window(String type, Optional<Integer> intensity, long start, long end,
                  boolean exactStart, boolean exactEnd) {}

    record Observation(Reading reading, long at, String source) {
        Optional<Long> left(long now) {
            return reading.secondsLeft().map(value -> Math.max(0, value - (now - at) / 1000));
        }

        boolean fresh(long now) {
            return now >= at && now - at <= 90_000 && left(now).orElse(1L) > 0;
        }
    }

    private static final class Page {
        final Map<String, List<Window>> history = new LinkedHashMap<>();
        final List<Forecast> tab = new ArrayList<>();
        Observation current;
        long offset = -1;

        void add(Window window) {
            var windows = history.computeIfAbsent(window.type(), key -> new ArrayList<>());
            if (windows.size() == 8) windows.removeFirst();
            windows.add(window);
        }

        void anchor(String type, long start) {
            boolean storm = type.equals("thunderstorm");
            if (!storm && !type.equals("rain")) return;
            // Preserve the storm phase when correcting small clock drift on the second rain.
            long index = Math.round((start - offset) / (double) HOUR);
            long phase = Math.floorMod(index, 3);
            boolean consistent = offset >= 0 && storm == (phase == 2);
            if (consistent && Math.abs(start - offset - index * HOUR) <= 90_000) return;
            offset = Math.floorMod(start - (consistent ? phase : storm ? 2 : 0) * HOUR, CYCLE);
        }
    }

    private final Map<String, Page> pages = new LinkedHashMap<>();

    Set<String> islands() {
        return Set.copyOf(pages.keySet());
    }

    List<Window> history(String island, String type) {
        Page page = pages.get(island);
        return page == null ? List.of() : List.copyOf(page.history.getOrDefault(type, List.of()));
    }

    Optional<Observation> current(String island, long now) {
        Page page = pages.get(island);
        return page == null ? Optional.empty() : Optional.ofNullable(page.current).filter(o -> o.fresh(now));
    }

    void forgetCurrent(String island) {
        Page page = pages.get(island);
        if (page != null) page.current = null;
    }

    void observe(String island, Reading reading, String source, long now, boolean arrival) {
        Page page = pages.computeIfAbsent(island, key -> new Page());
        if (pages.size() > 12) pages.remove(pages.keySet().iterator().next());
        Observation previous = page.current;
        boolean changed = !arrival && previous != null && !previous.reading.type().equals(reading.type());
        if (previous != null && !arrival) {
            String type = previous.reading.type();
            var windows = page.history.get(type);
            Window last = windows.removeLast();
            windows.add(new Window(type, changed ? last.intensity : reading.intensity(), last.start, now,
                    last.exactStart, changed));
            if (changed && island.equals(DEN)) page.anchor(type, now - WET);
        }
        if (arrival || previous == null || changed) {
            page.add(new Window(reading.type(), reading.intensity(), now, now, changed, false));
            if (changed && island.equals(DEN)) page.anchor(reading.type(), now);
        }
        page.current = new Observation(reading, now, source);
        if (source.equals("tab")) {
            page.tab.clear();
            if (!island.equals(PARK)) {
                for (var next : reading.forecasts()) {
                    page.tab.add(new Forecast(next.type(), next.name(), next.intensity(),
                            now + next.seconds() * 1000, Optional.empty(), "tab"));
                }
            }
        }
    }

    Optional<Forecast> next(String island, long now) {
        return forecasts(island, now).stream().findFirst();
    }

    List<Forecast> upcoming(String island, long now, int count) {
        return forecasts(island, now).stream().filter(f -> !f.source.equals("learned"))
                .limit(Math.clamp(count, 0, 3)).toList();
    }

    List<Forecast> forecasts(String island, long now) {
        Page page = pages.get(island);
        if (page == null || island.equals(PARK)) return List.of();
        List<Forecast> tab = page.tab.stream().filter(f -> f.startsAt > now).toList();
        if (!tab.isEmpty()) return tab;
        List<Forecast> result = new ArrayList<>();
        if (island.equals(DEN)) {
            if (page.offset < 0) return List.of();
            long first = Math.floorDiv(now - page.offset, HOUR) + 1;
            for (long i = first; i < first + 3; i++) {
                long start = page.offset + i * HOUR;
                String type = Math.floorMod(i, 3) == 2 ? "thunderstorm" : "rain";
                result.add(new Forecast(type, WeatherPatterns.display(type), Optional.empty(), start,
                        Optional.of(start + WET), "rule"));
            }
        } else {
            page.history.forEach((type, windows) -> learned(type, windows, now).ifPresent(result::add));
            result.sort(Comparator.comparingLong(Forecast::startsAt));
        }
        return result;
    }

    private static Optional<Forecast> learned(String type, List<Window> windows, long now) {
        List<Long> gaps = new ArrayList<>();
        List<Long> lengths = new ArrayList<>();
        Long previous = null;
        for (Window window : windows) {
            if (!window.exactStart) continue;
            if (previous != null) {
                long gap = window.start - previous;
                if (gap >= 300_000 && gap <= 24 * HOUR) gaps.add(gap);
            }
            previous = window.start;
            if (window.exactEnd && window.end > window.start) lengths.add(window.end - window.start);
        }
        if (gaps.isEmpty()) return Optional.empty();
        long start = previous + median(gaps);
        if (start <= now) return Optional.empty();
        return Optional.of(new Forecast(type, WeatherPatterns.display(type), Optional.empty(), start,
                lengths.isEmpty() ? Optional.empty() : Optional.of(start + median(lengths)), "learned"));
    }

    private static long median(List<Long> samples) {
        samples.sort(null);
        return (samples.get((samples.size() - 1) / 2) + samples.get(samples.size() / 2)) / 2;
    }

    // Each page begins with its island and cycle offset. Live readings never survive a restart.
    String encode() {
        StringBuilder out = new StringBuilder();
        pages.forEach((id, page) -> {
            out.append("I ").append(id).append(' ').append(page.offset).append('\n');
            for (var windows : page.history.values()) {
                for (var w : windows) {
                    out.append("W ").append(w.type).append(' ').append(w.intensity.orElse(0))
                            .append(' ').append(w.start).append(' ').append(w.end).append(' ')
                            .append(w.exactStart ? 1 : 0).append(w.exactEnd ? 1 : 0).append('\n');
                }
            }
            for (var f : page.tab) {
                out.append("F ").append(f.type).append(' ').append(f.intensity.orElse(0))
                        .append(' ').append(f.startsAt).append('\n');
            }
        });
        return out.toString();
    }

    static WeatherBook decode(String text) {
        WeatherBook book = new WeatherBook();
        if (text == null || text.length() > 100_000) return book;
        Page page = null;
        try {
            for (String line : text.lines().toList()) {
                String[] fields = line.split(" ");
                String id = Islands.id(fields[1]);
                if (!id.matches("[a-z][a-z0-9_]{0,63}")) return new WeatherBook();
                if (fields[0].equals("I")) {
                    page = new Page();
                    page.offset = Long.parseLong(fields[2]);
                    book.pages.put(id, page);
                    if (fields.length != 3 || book.pages.size() > 12 || page.offset < -1 || page.offset >= CYCLE)
                        return new WeatherBook();
                    continue;
                }
                if (page == null) return new WeatherBook();
                int level = Integer.parseInt(fields[2]);
                long start = Long.parseLong(fields[3]);
                if (level < 0 || level > 5 || start < 0 || start > 253402300799999L) return new WeatherBook();
                Optional<Integer> intensity = level == 0 ? Optional.empty() : Optional.of(level);
                if (fields[0].equals("W") && fields.length == 6 && fields[5].matches("[01]{2}")) {
                    long end = Long.parseLong(fields[4]);
                    if (end < start || end > 253402300799999L) return new WeatherBook();
                    page.add(new Window(id, intensity, start, end, fields[5].startsWith("1"), fields[5].endsWith("1")));
                    if (page.history.size() > 12) return new WeatherBook();
                } else if (fields[0].equals("F") && fields.length == 4 && page.tab.size() < 3) {
                    page.tab.add(new Forecast(id, WeatherPatterns.display(id), intensity, start, Optional.empty(), "tab"));
                } else return new WeatherBook();
            }
        } catch (NumberFormatException | IndexOutOfBoundsException invalid) {
            return new WeatherBook();
        }
        return book;
    }
}
