package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.features.garden.ContestSchedule.Contest;
import java.time.*;
import java.util.*;

/**
 * The year's Jacob's contests, read from the calendar's month pages that the player opens: marks and lists the
 * contests with the crops chosen in {@link ContestWatch#WANTED}, and can remind on every island. The tab list only
 * knows the next contest, and only in the Garden.
 */
@RegisterFeature(id = "garden.contest_calendar")
public final class ContestCalendar implements Feature {
    private static final String PREFIX = "garden.contest_calendar.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> MARKS = Setting.toggle(PREFIX + "marks", true);
    public static final Setting<Boolean> REMIND = Setting.toggle(PREFIX + "remind", false);

    static final ValueKey<String> CROPS = ValueKey.of("garden.contest_planned_crops", String.class);
    static final ValueKey<Long> IN = ValueKey.of("garden.contest_planned_in", Long.class);
    static final ValueKey<String> BOOSTED = ValueKey.of("garden.contest_planned_boosted", String.class);
    static final ValueKey<Long> KNOWN = ValueKey.of("garden.contest_known", Long.class);

    private static final int GREEN = 0x8056DF94;
    /** The same for every profile, but Alpha has its own calendar. */
    private static final AcrossWarps<ContestSchedule> SEEN = new AcrossWarps<>(ContestSchedule::new);

    private FeatureContext ctx;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private InstantSource clock;
    private ContestSchedule schedule;
    private Set<String> chosen = Set.of();
    private Menu open;
    private Subscription marks;
    private Map<Integer, Contest> page = Map.of();
    private Element card = Element.EMPTY;
    private ValuePublisher<String> crops, boosted;
    private ValuePublisher<Long> in, known;

    @Override public void activate(FeatureContext context) {
        ctx = context;
        settings = ctx.service(Settings.class);
        values = ctx.service(Values.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        clock = ctx.service(InstantSource.class);
        crops = ctx.own(values.publish(CROPS));
        boosted = ctx.own(values.publish(BOOSTED));
        in = ctx.own(values.publish(IN));
        known = ctx.own(values.publish(KNOWN));
        open = null;
        page = Map.of();
        card = Element.EMPTY;
        ctx.own(ctx.service(Hud.class).add(HudWidget.builder("garden.contest_calendar")
                .name("Contest calendar").hiddenByDefault()
                .placement(Placement.below(Id.of("garden.hud"), 4))
                .show(Show.WHEN_ACTIVE).activity(CROPS).content(ContestCalendar::hud)
                .preview(CROPS, "Wheat, Melon").preview(IN, 7500L).build()));
        ctx.own(ctx.service(MenuPanels.class).add(ctx.featureId(), contents -> settings.get(PANEL) && !page.isEmpty()
                && contents.menu().filter(m -> m.title().equals(open.title())).isPresent() ? card : Element.EMPTY));
        marks = null;
        ctx.own(() -> marks.close());
        marks();
        for (Setting<?> setting : List.of(ContestWatch.WANTED, ContestWatch.MEDAL, PANEL, MARKS)) {
            settings.get(setting);
            ctx.own(settings.onChange(setting, ignored -> {
                chosen = ContestWatch.mine(settings, values);
                refresh();
                marks();
            }));
        }
        chosen = ContestWatch.mine(settings, values);
        load();
        ctx.own(values.observe(CropMedals.KEY, ignored -> {
            var mine = ContestWatch.mine(settings, values);
            if (mine.equals(chosen)) return;
            chosen = mine;
            refresh();
            marks();
        }));
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        ctx.on(MenuChanged.class, event -> menu(event.menu().orElse(null)));
        menu(ctx.service(SkyblockState.class).menu().orElse(null));
        ctx.scheduler().every(20, this::tick);
    }

    /** A mark is asked for once per page, so a changed setting has to register again. */
    private void marks() {
        if (marks != null) marks.close();
        marks = ctx.service(SlotOverlays.class).addMenuSlots(ctx.featureId(), this::mark);
    }

    private void load() {
        schedule = SEEN.of(values, values.get(SkyblockValues.ALPHA).orElse(false) ? "alpha" : "main");
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) {
            tracker.label("days").ifPresent(schedule::restore);
            save();
        }
        refresh();
    }

    private void save() {
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        schedule.prune(clock.instant());
        String text = schedule.encode();
        if (!tracker.label("days").orElse("").equals(text)) tracker.setLabel("days", text);
    }

    private void menu(Menu menu) {
        if (menu == null || !menu.type().equals("calendar_month")) {
            open = null;
            page = Map.of();
            return;
        }
        if (menu.equals(open)) return;
        open = menu;
        page = ContestSchedule.read(menu);
        boolean changed = false;
        Instant now = clock.instant();
        for (var contest : page.values()) {
            // A page still open when its day has passed must not bring the day back.
            if (contest.day() >= SkyblockCalendar.dayIndex(now)) changed |= schedule.put(contest);
        }
        if (changed) save();
        refresh();
    }

    private Optional<SlotDecoration> mark(MenuItem item, Menu menu) {
        // Without a choice every contest would be marked, which says nothing.
        if (page.isEmpty() || chosen.isEmpty() || !settings.get(MARKS) || !menu.title().equals(open.title())) {
            return Optional.empty();
        }
        var contest = page.get(item.slot());
        return contest == null || contest.mine(chosen).isEmpty()
                || contest.day() < SkyblockCalendar.dayIndex(clock.instant())
                ? Optional.empty() : Optional.of(SlotDecoration.highlight(GREEN));
    }

    private void tick() {
        refresh();
        if (chosen.isEmpty()) return;
        long warn = settings.get(ContestWatch.WARN_MINUTES) * 60;
        Instant now = clock.instant();
        var next = schedule.ahead(now).stream().findFirst().orElse(null);
        if (next == null) return;
        long seconds = Duration.between(now, next.start()).toSeconds();
        var own = next.mine(chosen);
        if (own.isEmpty()) {
            // Before the profile is known the medals are missing, and with them some of the player's crops.
            if (values.get(SkyblockValues.PROFILE_ID).isPresent()) ContestWatch.unwanted(ctx, seconds);
            return;
        }
        if (!settings.get(REMIND)) return;
        if (seconds > 0 && seconds <= warn) ContestWatch.remind(ctx, next.start().toEpochMilli(), seconds, next.crops(), own, true);
    }

    private void refresh() {
        Instant now = clock.instant();
        var ahead = schedule.ahead(now);
        var next = ahead.stream().filter(c -> !c.mine(chosen).isEmpty()).findFirst();
        set(CROPS, crops, next.map(c -> String.join(", ", c.mine(chosen))));
        set(BOOSTED, boosted, next.filter(c -> c.mine(chosen).contains(c.boosted())).map(Contest::boosted));
        // Whole minutes, so that the card is not drawn again every second.
        set(IN, in, next.map(c -> minutes(now, c) * 60));
        set(KNOWN, known, Optional.of((long) ahead.size()).filter(n -> n > 0));
        if (open != null) card = panel(now);
    }

    private <T> void set(ValueKey<T> key, ValuePublisher<T> out, Optional<T> next) {
        if (values.get(key).equals(next)) return;
        next.ifPresentOrElse(out::set, out::clear);
    }

    private static long minutes(Instant now, Contest contest) {
        return Math.max(1, Math.ceilDiv(Duration.between(now, contest.start()).toSeconds(), 60));
    }

    private static String in(long minutes) {
        if (minutes < 60) return "in " + minutes + "m";
        long hours = minutes / 60;
        return hours < 24 ? "in " + hours + "h " + minutes % 60 + "m" : "in " + hours / 24 + "d " + hours % 24 + "h";
    }

    private Element panel(Instant now) {
        var rows = new ArrayList<Element>();
        for (var contest : schedule.ahead(now)) {
            var mine = contest.mine(chosen);
            if (mine.isEmpty()) continue;
            boolean boost = mine.contains(contest.boosted());
            rows.add(Ui.row(String.join(", ", mine), (boost && mine.size() == 1 ? "boosted · " : "")
                    + in(minutes(now, contest)), boost && !chosen.isEmpty() ? Tone.SUCCESS : Tone.NEUTRAL));
            if (rows.size() == 3) break;
        }
        long read = schedule.knownThisYear(now), left = ContestSchedule.left(now);
        if (rows.isEmpty() && read > 0) rows.add(Ui.hint("None with your crops"));
        if (chosen.isEmpty() && !rows.isEmpty()) rows.add(Ui.hint("Choose your crops in /sbu settings contest"));
        if (read < left) rows.add(Ui.hint("Open other months to add them"));
        return Ui.card(read == 0 ? Ui.header("Your contests")
                : Ui.header("Your contests", Ui.chip(Math.min(read, left) + " of " + left + " read", Tone.NEUTRAL)), rows);
    }

    private static Element hud(ValueReader values) {
        return values.get(CROPS).map(names -> Ui.card(Ui.row(names, in(values.get(IN).orElse(60L) / 60),
                values.get(BOOSTED).isPresent() ? Tone.SUCCESS : Tone.NEUTRAL))).orElse(Element.EMPTY);
    }
}
