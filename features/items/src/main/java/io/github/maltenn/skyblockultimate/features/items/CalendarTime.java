package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneId;
import java.time.chrono.IsoChronology;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;

@RegisterFeature(id = "items.calendar_time")
public final class CalendarTime implements Feature {
    private Menu page;
    private Map<Integer, List<MenuLine>> notes = Map.of();

    @Override
    public void activate(FeatureContext context) {
        InstantSource clock = context.service(InstantSource.class);
        clear();
        context.own(context.service(Values.class).observe(SkyblockValues.PROFILE_ID, ignored -> clear()));
        context.on(MenuChanged.class, change -> {
            Menu next = change.menu().orElse(null);
            if (next == null || !(next.type().equals("calendar") || next.type().equals("calendar_month"))) {
                if (page != null) clear();
                return;
            }
            read(next, clock.instant(), ZoneId.systemDefault(), Locale.getDefault(Locale.Category.FORMAT));
        });
        context.own(context.service(Tooltips.class).addMenu(context.featureId(), (menu, item) ->
                page == menu ? notes.getOrDefault(item.slot(), List.of()) : List.of()));
    }

    private void clear() {
        page = null;
        notes = Map.of();
    }

    private void read(Menu next, Instant now, ZoneId zone, Locale locale) {
        var times = new LocalTimes(zone, locale);
        Map<Integer, List<MenuLine>> updated = new HashMap<>();
        for (var item : next.items()) {
            // An update to a different slot must not slide a rounded countdown forward.
            if (page != null && page.title().equals(next.title()) && page.item(item.slot()).filter(item::equals).isPresent()) {
                if (notes.containsKey(item.slot())) updated.put(item.slot(), notes.get(item.slot()));
                continue;
            }
            var lines = next.type().equals("calendar_month") ? times.day(next.title(), item) : times.events(item, now);
            if (!lines.isEmpty()) updated.put(item.slot(), lines);
        }
        page = next;
        notes = updated;
    }

    static final class LocalTimes {
        private final DateTimeFormatter precise;
        private final DateTimeFormatter hour;

        LocalTimes(ZoneId zone, Locale locale) {
            String shortTime = DateTimeFormatterBuilder.getLocalizedDateTimePattern(null, FormatStyle.SHORT,
                    IsoChronology.INSTANCE, locale);
            precise = DateTimeFormatter.ofPattern("EEE " + shortTime, locale).withZone(zone);
            boolean twelve = shortTime.contains("h") || shortTime.contains("K");
            hour = DateTimeFormatter.ofPattern(twelve ? "EEE h a" : "EEE HH", locale).withZone(zone);
        }

        List<MenuLine> day(String title, MenuItem item) {
            var month = MenuItemPatterns.CALENDAR_MONTH.compiled().matcher(title);
            var header = MenuItemPatterns.CALENDAR_DAY.compiled().matcher(item.name());
            if (!month.matches() || !header.matches()) return List.of();
            var season = SkyblockDate.Season.byName(month.group("month"));
            // Use the observed day header even when the icon has no count. Never guess on conflicting counts.
            int number = item.count();
            int day = Integer.parseInt(header.group("day"));
            if (number == 1) number = day;
            if (season.isEmpty() || number != day || number < 1 || number > 31) return List.of();
            var start = SkyblockCalendar.startOf(Integer.parseInt(month.group("year")),
                    new SkyblockDate(season.get(), number));
            return List.of(line(-1, precise.format(start)));
        }

        List<MenuLine> events(MenuItem item, Instant now) {
            var lines = new ArrayList<MenuLine>();
            for (int i = 0; i < item.lore().size(); i++) {
                Matcher m = MenuItemPatterns.CALENDAR_TIMER.compiled().matcher(item.lore().get(i).strip());
                if (!m.matches() || (m.group("kind") == null) != (m.group("close") != null)) continue;
                long seconds = units(m, "days") * 86400 + units(m, "hours") * 3600
                        + units(m, "minutes") * 60 + units(m, "seconds");
                if (seconds <= 0) continue;
                int resolution = m.group("seconds") != null ? 1 : m.group("minutes") != null ? 60
                        : m.group("hours") != null ? 3600 : 86400;
                Instant estimate = now.plusSeconds(seconds);
                Instant exact = scheduled(item.name(), "Ends".equals(m.group("kind")), now, estimate, resolution);
                String text = exact != null ? precise.format(exact)
                        : resolution >= 3600 ? "about " + hour.format(estimate) : precise.format(estimate);
                lines.add(line(i, text));
            }
            return List.copyOf(lines);
        }

        private static long units(Matcher m, String key) {
            return m.group(key) == null ? 0 : Long.parseLong(m.group(key));
        }

        private static MenuLine line(int after, String text) {
            return new MenuLine(after, new TooltipLine(text, TooltipLine.GRAY));
        }

        // Mayor changes and bonus events can invalidate a normal window. Require agreement with the timer.
        private static Instant scheduled(String name, boolean end, Instant now, Instant estimate, int resolution) {
            for (var event : SkyblockEvent.values()) {
                if (!event.displayName().equals(name)) continue;
                var window = event.current(now);
                if (!end && window.isActive(now)) window = event.following(now);
                if (end && !window.isActive(now)) return null;
                Instant target = end ? window.end() : window.start();
                if (Math.abs(target.getEpochSecond() - estimate.getEpochSecond()) <= resolution) return target;
            }
            return null;
        }
    }
}
