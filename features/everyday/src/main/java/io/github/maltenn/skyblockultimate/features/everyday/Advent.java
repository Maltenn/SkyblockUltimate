package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.Month;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * Marks the days of the Advent Calendar with no gift opened, and says once a day that there is a new one. The
 * second and third gift ask for gifts given and Skill Exp on that very day and expire after it (recorded 2026-12-17),
 * so a day with one gift opened counts as done.
 */
@RegisterFeature(id = "everyday.advent")
public final class Advent implements Feature {
    public static final Setting<Boolean> MARK = Setting.toggle("everyday.advent.mark", true);
    public static final Setting<Boolean> REMINDER = Setting.toggle("everyday.advent.reminder", false);
    /** The same tint as unfinished raffle tasks. */
    private static final SlotDecoration WAITING = SlotDecoration.highlight(0x60F7768E);
    /** Hypixel's dates: day 14 was the last open one while the sidebar said 12/14. */
    private static final ZoneId ZONE = ZoneId.of("America/New_York");
    private static final int DAYS = 25;
    /** Reminders without a look at the calendar before we stop asking this year. */
    private static final int PATIENCE = 3;

    /** What this profile saw. The bits of {@code opened} are days with a gift opened. */
    private record State(int year, long opened, int remindedDay, int ignored) {
        static State decode(String saved, int year) {
            String[] f = saved.split("\\|");
            try {
                if (f.length == 4 && Integer.parseInt(f[0]) == year) {
                    return new State(year, Long.parseLong(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]));
                }
            } catch (NumberFormatException ignored) {
                // A damaged note: start over, quiet until the calendar is opened again.
            }
            return new State(year, 0, 0, 0);
        }

        String encode() {
            return year + "|" + opened + "|" + remindedDay + "|" + ignored;
        }
    }

    private Settings settings;
    private Values values;
    private Alerts alerts;
    private SlotOverlays overlays;
    private InstantSource clock;
    private Tracker tracker;
    private FeatureContext context;
    private Menu open;
    private Subscription marks;

    public static void registerPatterns(BiConsumer<String, TextPattern> observed) {
        AdventPatterns.ALL.forEach(p -> observed.accept("SBU live recording 2026-12-14-menus", p));
    }

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        overlays = context.service(SlotOverlays.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        context.own(this::close);
        context.on(MenuChanged.class, e -> menu(e.menu().orElse(null)));
        context.own(settings.onChange(MARK, ignored -> {
            Menu current = open;
            close();
            menu(current);
        }));
        settings.get(REMINDER);
        menu(context.service(SkyblockState.class).menu().orElse(null));
        context.scheduler().every(200, this::remind);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(ignored -> remind())));
    }

    private void close() {
        if (marks != null) marks.close();
        marks = null;
        open = null;
    }

    private void menu(Menu menu) {
        if (menu == null || menu.items().isEmpty()) {
            if (open != null) close();
            return;
        }
        if (menu.equals(open)) return;
        var title = AdventPatterns.TITLE.compiled().matcher(menu.title());
        if (!title.matches()) {
            if (open != null) close();
            return;
        }
        close();
        open = menu;
        var waiting = new HashMap<Integer, SlotDecoration>();
        long opened = 0;
        for (var item : menu.items()) {
            var day = AdventPatterns.DAY.compiled().matcher(item.name().strip());
            if (!day.matches()) continue;
            boolean got = false;
            boolean openable = false;
            for (String line : item.lore()) {
                var gift = AdventPatterns.GIFT.compiled().matcher(line);
                got |= gift.matches() && gift.group("state").equals("✔");
                openable |= AdventPatterns.OPEN.compiled().matcher(line.strip()).matches();
            }
            if (got) opened |= 1L << Integer.parseInt(day.group("day"));
            else if (openable) waiting.put(item.slot(), WAITING);
        }
        int year = Integer.parseInt(title.group("year"));
        var before = State.decode(tracker.label("state").orElse(""), year);
        // Whoever just looked at the calendar needs no reminder today.
        LocalDate today = LocalDate.ofInstant(clock.instant(), ZONE);
        boolean now = today.getMonth() == Month.DECEMBER && today.getYear() == year;
        var after = new State(year, opened, now ? today.getDayOfMonth() : before.remindedDay(), 0);
        if (!after.equals(before)) tracker.setLabel("state", after.encode());
        if (settings.get(MARK) && !waiting.isEmpty()) mark(menu, waiting);
    }

    private void mark(Menu menu, Map<Integer, SlotDecoration> waiting) {
        marks = overlays.addMenuSlots(context.featureId(), (item, view) ->
                view.equals(menu) ? Optional.ofNullable(waiting.get(item.slot())) : Optional.empty());
    }

    /** Only for someone who opened a gift this December, and never for days they left alone before. */
    private void remind() {
        if (open != null || !settings.get(REMINDER) || values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        LocalDate today = LocalDate.ofInstant(clock.instant(), ZONE);
        if (today.getMonth() != Month.DECEMBER || today.getDayOfMonth() > DAYS) return;
        int day = today.getDayOfMonth();
        var state = State.decode(tracker.label("state").orElse(""), today.getYear());
        if (state.opened() == 0 || (state.opened() & 1L << day) != 0 || state.remindedDay() >= day
                || state.ignored() >= PATIENCE) return;
        tracker.setLabel("state", new State(state.year(), state.opened(), day, state.ignored() + 1).encode());
        alerts.asked("Advent Calendar: December " + day + " is ready to open", 4);
    }
}
