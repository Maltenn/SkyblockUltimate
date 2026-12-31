package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;

/** One profile's known crop totals. A missing baseline is different from a known zero. */
final class CropMilestones {
    private final Tracker tracker;
    private final Triggers triggers;
    private final Map<String, Long> counts = new HashMap<>();
    private final Map<String, Long> rates = new HashMap<>();
    /** Crops whose rate comes from the first seconds of farming: any measured one is better. */
    private final Set<String> rough = new HashSet<>();
    private final Map<String, String> lastTab = new HashMap<>();
    private final Set<String> menuTotals = new HashSet<>();
    private final Map<String, Known> progress = new HashMap<>();
    private Hint hint;
    private boolean identified;

    private record Known(long count, MilestoneTable.Progress progress) {}
    private record Hint(String crop, long seconds, boolean measured, String text) {}

    CropMilestones(Tracker tracker, Triggers triggers) {
        this.tracker = tracker;
        this.triggers = triggers;
    }

    record Saved(Map<String, Long> counts, Map<String, Long> rates) {}

    static Saved read(Tracker tracker) {
        Map<String, Long> counts = new HashMap<>();
        Map<String, Long> rates = new HashMap<>();
        for (String crop : MilestoneTable.CROPS.keySet()) {
            // Offset by one so that untouched counters (zero) mean unknown.
            long saved = Math.round(tracker.total(crop));
            if (saved > 0) {
                counts.put(crop, saved - 1);
            }
            long speed = Math.round(tracker.total(crop + ".rate"));
            if (speed > 0) {
                rates.put(crop, speed);
            }
        }
        return new Saved(counts, rates);
    }

    void profile(boolean known) {
        // The profile id can arrive after the first Garden widget. Keep that session's
        // observations when attaching it, never across two identified profiles.
        boolean attach = known && !identified;
        if (!attach) {
            counts.clear();
            rates.clear();
            rough.clear();
            lastTab.clear();
            menuTotals.clear();
        }
        identified = known;
        if (known) {
            Saved saved = read(tracker);
            saved.rates().forEach((crop, rate) -> {
                if (rough.remove(crop)) rates.put(crop, rate);
                else rates.putIfAbsent(crop, rate);
            });
            for (String crop : MilestoneTable.CROPS.keySet()) {
                if (saved.counts().containsKey(crop) && !menuTotals.contains(crop)) {
                    counts.merge(crop, saved.counts().get(crop), Math::max);
                }
                if (counts.containsKey(crop)) {
                    save(crop, counts.get(crop) + 1);
                    saveTier(crop, known(crop, counts.get(crop)).tier());
                }
                if (rates.containsKey(crop)) {
                    save(crop + ".rate", rates.get(crop));
                }
            }
        }
    }

    private void save(String key, long value) {
        if (identified) {
            tracker.add(key, value - tracker.total(key));
        }
    }

    /** For the profile viewer, which has no milestone table. One more, as zero means unknown. */
    private void saveTier(String crop, int tier) {
        if (identified && tracker.total(crop + ".tier") != tier + 1) save(crop + ".tier", tier + 1);
    }

    private void update(String crop, long count) {
        MilestoneTable table = MilestoneTable.CROPS.get(crop);
        long capped = Math.min(count, table.total(MilestoneTable.MAX));
        Long old = counts.put(crop, capped);
        if (old != null && old == capped) {
            return;
        }
        save(crop, capped + 1);
        int tier = table.progress(capped).tier();
        saveTier(crop, tier);
        if (old != null && tier > table.progress(old).tier()) {
            triggers.fire(Id.of("garden.milestone.tier_up"), Map.of("crop", crop, "tier", tier));
        }
    }

    void harvest(String crop, long delta, long perHour) {
        harvest(crop, delta, perHour, true);
    }

    /** {@code steady}: farmed long enough for a pace. Before that it only fills in for a crop without one. */
    void harvest(String crop, long delta, long perHour, boolean steady) {
        if (perHour > 0 && (steady || rough.contains(crop) || !rates.containsKey(crop))) {
            if (steady) rough.remove(crop);
            else rough.add(crop);
            rates.put(crop, perHour);
            save(crop + ".rate", perHour);
        }
        if (counts.containsKey(crop) && delta > 0) {
            update(crop, counts.get(crop) + delta);
        }
    }

    /** The last pace of every crop farmed so far. */
    Map<String, Long> rates() { return rates; }

    private static String canonical(String name) {
        return name.equals("Melon Slice") ? "Melon" : name;
    }

    void tab(String line) {
        Matcher m = GardenPatterns.TAB.compiled().matcher(line.strip());
        if (!m.matches()) {
            return;
        }
        String crop = canonical(m.group(1));
        MilestoneTable table = MilestoneTable.CROPS.get(crop);
        int tier = Integer.parseInt(m.group(2));
        if (table == null || tier > MilestoneTable.MAX) {
            return;
        }
        if (line.equals(lastTab.put(crop, line))) {
            return; // another row changed, don't replay this one over a menu correction
        }
        String text = m.group(3);
        if (text.equals("MAX")) {
            if (tier == MilestoneTable.MAX) {
                update(crop, table.total(tier));
            }
            return;
        }
        double percent = Double.parseDouble(text.substring(0, text.length() - 1));
        if (tier == MilestoneTable.MAX || percent > 100) {
            return;
        }
        long start = table.total(tier);
        long end = table.total(tier + 1);
        long estimate = Math.min(end - 1, start + Math.round((end - start) * percent / 100));
        // A rounded or delayed widget must not rewind live progress or erase menu precision.
        long tolerance = Math.round((end - start) * (text.contains(".") ? 0.0005 : 0.005));
        long current = counts.getOrDefault(crop, -1L);
        if (current < start || estimate > current + tolerance) {
            update(crop, estimate);
        }
    }

    static Optional<SlotDecoration> icon(String name, Menu menu) {
        if (!menu.type().equals("crop_milestones")) {
            return Optional.empty();
        }
        Matcher m = GardenPatterns.ICON.compiled().matcher(GardenTab.name(name));
        if (!m.matches() || !MilestoneTable.CROPS.containsKey(canonical(m.group(1)))) {
            return Optional.empty();
        }
        int tier = tier(m.group(2));
        return tier >= 0 && tier <= MilestoneTable.MAX
                ? Optional.of(SlotDecoration.text(Integer.toString(tier), tier == MilestoneTable.MAX ? 0xFFAA00 : 0xFFFFFF))
                : Optional.empty();
    }

    /** {@code 23} or {@code XXIII} as 23; -1 when it is not a valid number. */
    static int tier(String text) {
        if (text.chars().allMatch(Character::isDigit)) return Integer.parseInt(text);
        int total = 0;
        int previous = 0;
        for (int i = text.length() - 1; i >= 0; i--) {
            int value = switch (text.charAt(i)) {
                case 'I' -> 1;
                case 'V' -> 5;
                case 'X' -> 10;
                case 'L' -> 50;
                default -> -1;
            };
            if (value < 0) return -1;
            total += value < previous ? -value : value;
            previous = Math.max(previous, value);
        }
        return total;
    }

    /** The lines of one milestones page. */
    static final class Page {
        private final LineMatcher harvest = new LineMatcher(GardenPatterns.HARVEST);
        private final LineMatcher total = new LineMatcher(GardenPatterns.TOTAL);
    }

    void menu(String name, List<String> lore) {
        menu(name, lore, new Page());
    }

    void menu(String name, List<String> lore, Page page) {
        Matcher item = GardenPatterns.ICON.compiled().matcher(GardenTab.name(name));
        String crop = item.matches() ? canonical(item.group(1)) : canonical(name.strip());
        Long count = null;
        for (String line : lore) {
            String text = line.strip();
            Matcher harvest = page.harvest.of(text);
            Matcher total = harvest != null ? null : page.total.of(text);
            if (harvest != null) {
                crop = canonical(harvest.group(1));
            } else if (total != null) {
                count = GardenTab.number(total.group(1)).orElseThrow();
            }
        }
        if (count != null && MilestoneTable.CROPS.containsKey(crop)) {
            menuTotals.add(crop);
            update(crop, count);
        }
    }

    /** The crop a milestone icon stands for, without its tier. */
    static Optional<String> crop(String icon) {
        Matcher m = GardenPatterns.ICON.compiled().matcher(GardenTab.name(icon));
        String crop = m.matches() ? canonical(m.group(1)) : canonical(icon.strip());
        return MilestoneTable.CROPS.containsKey(crop) ? Optional.of(crop) : Optional.empty();
    }

    long count(String crop) {
        return counts.getOrDefault(crop, -1L);
    }

    Optional<MilestoneTable.Progress> progress(String crop) {
        Long count = counts.get(crop);
        return count == null ? Optional.empty() : Optional.of(known(crop, count));
    }

    /** One crop is farmed at a time: the others keep what was worked out for their count. */
    private MilestoneTable.Progress known(String crop, long count) {
        Known last = progress.get(crop);
        if (last == null || last.count != count) {
            last = new Known(count, MilestoneTable.CROPS.get(crop).progress(count));
            progress.put(crop, last);
        }
        return last.progress;
    }

    /** Compare fractional hours before rounding the display. Ties follow the sorted crop names. */
    String best() { return best(CropPace.FLAT); }

    /** @param pace how fast a crop is that was never farmed */
    String best(CropPace pace) {
        double fastest = Double.POSITIVE_INFINITY;
        String winner = "";
        long seconds = 0;
        for (var entry : MilestoneTable.CROPS.entrySet()) {
            String crop = entry.getKey();
            if (!counts.containsKey(crop)) {
                continue;
            }
            var progress = known(crop, counts.get(crop));
            long rate = rates.containsKey(crop) ? rates.get(crop) : pace.guess(crop);
            double hours = (double) progress.remaining() / rate;
            if (hours > 0 && hours < fastest) {
                fastest = hours;
                winner = crop;
                seconds = progress.seconds(rate);
            }
        }
        if (winner.isEmpty()) return "";
        boolean measured = rates.containsKey(winner);
        if (hint == null || !hint.crop.equals(winner) || hint.seconds != seconds || hint.measured != measured) {
            hint = new Hint(winner, seconds, measured, winner + (measured ? " in " : " in ~")
                    + SkyblockCalendar.countdown(Duration.ofSeconds(seconds)));
        }
        return hint.text;
    }
}
