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
    private final Map<String, String> lastTab = new HashMap<>();
    private final Set<String> menuTotals = new HashSet<>();
    private boolean identified;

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
            lastTab.clear();
            menuTotals.clear();
        }
        identified = known;
        if (known) {
            Saved saved = read(tracker);
            saved.rates().forEach(rates::putIfAbsent);
            for (String crop : MilestoneTable.CROPS.keySet()) {
                if (saved.counts().containsKey(crop) && !menuTotals.contains(crop)) {
                    counts.merge(crop, saved.counts().get(crop), Math::max);
                }
                if (counts.containsKey(crop)) {
                    save(crop, counts.get(crop) + 1);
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

    private void update(String crop, long count) {
        MilestoneTable table = MilestoneTable.CROPS.get(crop);
        long capped = Math.min(count, table.total(MilestoneTable.MAX));
        Long old = counts.put(crop, capped);
        if (old != null && old == capped) {
            return;
        }
        save(crop, capped + 1);
        int tier = table.progress(capped).tier();
        if (old != null && tier > table.progress(old).tier()) {
            triggers.fire(Id.of("garden.milestone.tier_up"), Map.of("crop", crop, "tier", tier));
        }
    }

    void harvest(String crop, long delta, long perHour) {
        if (perHour > 0) {
            rates.put(crop, perHour);
            save(crop + ".rate", perHour);
        }
        if (counts.containsKey(crop) && delta > 0) {
            update(crop, counts.get(crop) + delta);
        }
    }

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

    void menu(String name, List<String> lore) {
        Matcher item = GardenPatterns.ICON.compiled().matcher(GardenTab.name(name));
        String crop = item.matches() ? canonical(item.group(1)) : canonical(name.strip());
        Long count = null;
        for (String line : lore) {
            Matcher harvest = GardenPatterns.HARVEST.compiled().matcher(line.strip());
            Matcher total = GardenPatterns.TOTAL.compiled().matcher(line.strip());
            if (harvest.matches()) {
                crop = canonical(harvest.group(1));
            } else if (total.matches()) {
                count = GardenTab.number(total.group(1)).orElseThrow();
            }
        }
        if (count != null && MilestoneTable.CROPS.containsKey(crop)) {
            menuTotals.add(crop);
            update(crop, count);
        }
    }

    Optional<MilestoneTable.Progress> progress(String crop) {
        return Optional.ofNullable(counts.get(crop)).map(n -> MilestoneTable.CROPS.get(crop).progress(n));
    }

    /** Compare fractional hours before rounding the display. Ties follow the sorted crop names. */
    String best() {
        double fastest = Double.POSITIVE_INFINITY;
        String winner = "";
        long seconds = 0;
        for (var entry : MilestoneTable.CROPS.entrySet()) {
            String crop = entry.getKey();
            if (!counts.containsKey(crop)) {
                continue;
            }
            var progress = entry.getValue().progress(counts.get(crop));
            long rate = rates.getOrDefault(crop, CropRanking.defaultRate(entry.getValue()));
            double hours = (double) progress.remaining() / rate;
            if (hours > 0 && hours < fastest) {
                fastest = hours;
                winner = crop;
                seconds = progress.seconds(rate);
            }
        }
        return winner.isEmpty() ? "" : winner + " " + SkyblockCalendar.countdown(Duration.ofSeconds(seconds))
                + (rates.containsKey(winner) ? "" : " (default)");
    }
}
