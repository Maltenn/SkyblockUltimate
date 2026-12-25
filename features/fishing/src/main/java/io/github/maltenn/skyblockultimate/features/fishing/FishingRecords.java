package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.RecordBook.Record.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.fishing.RecordBook.Record;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Chat and the bite marker decide a catch. A known empty reel never breaks a streak.
 * Without a marker we count the reel as a catch to avoid inflating records.
 */
@RegisterFeature(id = "fishing.records")
public final class FishingRecords implements Feature {
    private static final String PREFIX = "fishing.records.";
    static final Id TRACKER = Id.of("fishing_records");
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Boolean> CHAT = Setting.toggle(PREFIX + "chat", false);
    public static final Setting<Boolean> FESTIVAL_SUMMARY = Setting.toggle(PREFIX + "festival_summary", true);
    public static final Setting<Long> MIN_ALERT = Setting.wholeNumber(PREFIX + "min_alert", 3, 0, 50);

    public static final ValueKey<Long> DOUBLE_HOOK_STREAK = ValueKey.of("fishing.double_hook_streak", Long.class);
    public static final ValueKey<Long> DOUBLE_HOOK_BEST = ValueKey.of("fishing.double_hook_best", Long.class);
    public static final ValueKey<Long> TREASURE_CATCH_STREAK = ValueKey.of("fishing.treasure_catch_streak", Long.class);
    public static final ValueKey<Long> TREASURE_CATCH_BEST = ValueKey.of("fishing.treasure_catch_best", Long.class);
    public static final ValueKey<Long> GREAT_STREAK = ValueKey.of("fishing.great_streak", Long.class);
    public static final ValueKey<Long> GREAT_BEST = ValueKey.of("fishing.great_best", Long.class);
    public static final ValueKey<Long> OUTSTANDING_STREAK = ValueKey.of("fishing.outstanding_streak", Long.class);
    public static final ValueKey<Long> OUTSTANDING_BEST = ValueKey.of("fishing.outstanding_best", Long.class);
    public static final ValueKey<Long> FESTIVAL_SHARKS = ValueKey.of("fishing.festival_sharks", Long.class);
    public static final ValueKey<Long> FESTIVAL_SHARKS_BEST = ValueKey.of("fishing.festival_sharks_best", Long.class);
    public static final ValueKey<Long> FESTIVAL_GREAT_WHITES = ValueKey.of("fishing.festival_great_whites", Long.class);
    public static final ValueKey<Long> FESTIVAL_GREAT_WHITES_BEST = ValueKey.of("fishing.festival_great_whites_best", Long.class);
    public static final ValueKey<Boolean> FESTIVAL_ACTIVE = ValueKey.of("fishing.festival_active", Boolean.class);
    public static final ValueKey<String> FESTIVAL_SHARKS_DETAIL = ValueKey.of("fishing.festival_sharks_detail", String.class);

    private record Row(Record record, long current, long best) {}
    private record Card(List<Row> rows, String detail) {}
    private static final ValueKey<Card> CARD = ValueKey.of("fishing.records_card", Card.class);
    private record Numbers(ValuePublisher<Long> current, ValuePublisher<Long> best) {}
    private final Map<Record, Numbers> numbers = new EnumMap<>(Record.class);
    private ValuePublisher<Card> card;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<String> detail;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private RecordBook book;
    private final CatchJoin join = new CatchJoin();
    private final SpeciesCounter counter = new SpeciesCounter();
    private boolean cast, markerSeen, biting;
    private Instant lastBite;

    @Override
    public void activate(FeatureContext context) {
        FishingActivity.READING.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        var tracker = context.service(Trackers.class).tracker(TRACKER);
        book = new RecordBook(new RecordBook.Store() {
            public String read(String key) { return tracker.label(key).orElse(null); }
            public void write(String key, String text) { tracker.setLabel(key, text); }
            public void remove(String key) { tracker.removeLabel(key); }
        });
        register(context, Record.DOUBLE_HOOK, DOUBLE_HOOK_STREAK, DOUBLE_HOOK_BEST);
        register(context, Record.TREASURE, TREASURE_CATCH_STREAK, TREASURE_CATCH_BEST);
        register(context, Record.GREAT, GREAT_STREAK, GREAT_BEST);
        register(context, Record.OUTSTANDING, OUTSTANDING_STREAK, OUTSTANDING_BEST);
        register(context, Record.FESTIVAL_SHARKS, FESTIVAL_SHARKS, FESTIVAL_SHARKS_BEST);
        register(context, Record.FESTIVAL_GREAT_WHITES, FESTIVAL_GREAT_WHITES, FESTIVAL_GREAT_WHITES_BEST);
        active = context.own(values.publish(FESTIVAL_ACTIVE));
        detail = context.own(values.publish(FESTIVAL_SHARKS_DETAIL));
        card = context.own(values.publish(CARD));
        settings.get(ALERT);
        settings.get(SOUND);
        settings.get(CHAT);
        settings.get(MIN_ALERT);
        settings.get(FESTIVAL_SUMMARY);
        context.own(settings.onChange(HUD, ignored -> publish()));
        context.own(values.observe(FishingTracker.ACTIVE, ignored -> publish()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            join.reset();
            counter.cancel();
            book.resetRuntime();
            cast = markerSeen = biting = false;
            lastBite = null;
            resume();
        }));
        listen(context);
        context.scheduler().every(10, () -> {
            Instant now = clock.instant();
            finish(join.poll(now));
            var expired = book.expire(now);
            if (!expired.isEmpty()) update(expired);
        });
        resume();
        context.own(context.service(Hud.class).add(widget()));
    }

    private void register(FeatureContext context, Record r, ValueKey<Long> current, ValueKey<Long> best) {
        numbers.put(r, new Numbers(context.own(values.publish(current)), context.own(values.publish(best))));
    }

    private void resume() {
        var expired = book.expire(clock.instant());
        publish();
        for (var event : expired) festival((RecordBook.FestivalEnded) event, true);
    }

    private void listen(FeatureContext context) {
        SeaCreatureSpecies.listen(context, counter, clock, (species, inline) -> {
            Instant now = clock.instant();
            finish(join.seaCreature(now));
            update(book.seaCreature(species.key(), species.category(), counter.count(now, inline, true), now));
        });
        var chat = context.service(ChatPatterns.class);
        var owner = context.featureId();
        context.own(chat.on(owner, TreasurePatterns.TREASURE,
                m -> finish(join.treasure(TreasureGrade.of(m.group("grade")), clock.instant()))));
        context.own(chat.on(owner, RecordPatterns.JUNK, m -> finish(join.junk(m.group("grade"), clock.instant()))));
        context.own(chat.on(owner, FishingTracker.TROPHY, m -> finish(join.trophy(clock.instant()))));
        context.own(chat.on(owner, FishingPatterns.CATCH, m -> {
            if (SeaCreatureCatalog.catchName(m.text()).isEmpty()
                    && !TreasurePatterns.TREASURE.compiled().matcher(m.text()).matches()
                    && !RecordPatterns.JUNK.compiled().matcher(m.text()).matches()) {
                finish(join.loot(clock.instant()));
            }
        }));
        context.own(chat.on(owner, RecordPatterns.FESTIVAL_ENDED,
                m -> update(book.festivalEnded(clock.instant(), "chat"))));

        if (values.get(SkyblockValues.BOBBER_TENTHS).isPresent()) startCast();
        context.own(values.observe(SkyblockValues.BITE_COUNTDOWN_TENTHS, next -> {
            if (cast && next.isPresent()) markerSeen = true;
        }));
        context.own(values.observe(SkyblockValues.BITE, next -> {
            // The publisher only reports transitions. A long bite was still true just before it cleared.
            if (cast && biting) lastBite = clock.instant();
            biting = next.orElse(false);
        }));
        context.own(values.observe(SkyblockValues.BOBBER_TENTHS, next -> {
            if (!cast && next.isPresent()) startCast();
            else if (cast && next.isEmpty()) {
                cast = false;
                Instant now = clock.instant();
                boolean bit = values.get(SkyblockValues.BITE).orElse(false)
                        || lastBite != null && !now.isAfter(lastBite.plus(CatchJoin.WINDOW));
                finish(join.reel(now, bit, markerSeen));
            }
        }));
    }

    private void startCast() {
        cast = true;
        markerSeen = values.get(SkyblockValues.BITE_COUNTDOWN_TENTHS).isPresent();
        biting = values.get(SkyblockValues.BITE).orElse(false);
        lastBite = null;
    }

    private void finish(Optional<CatchJoin.Catch> caught) {
        caught.ifPresent(c -> update(book.caught(c, clock.instant())));
    }

    private void update(List<RecordBook.Event> events) {
        publish();
        for (var event : events) {
            switch (event) {
                case RecordBook.NewBest e -> {
                    triggers.fire(Id.of("fishing.record"), Map.of("record", e.record().id(),
                            "value", e.value(), "previous", e.previous()));
                    if (settings.get(ALERT) && e.previous() >= settings.get(MIN_ALERT)) {
                        alerts.notice("minecraft:fishing_rod", "New best · " + e.record().label() + " " + e.value(), 3);
                        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.LEVEL_UP);
                    }
                }
                case RecordBook.StreakEnded e -> {
                    triggers.fire(Id.of("fishing.streak_ended"), Map.of("record", e.record().id(),
                            "length", e.length(), "best", book.best(e.record()), "new_best", e.wasBest()));
                    if (e.wasBest() && settings.get(CHAT)) {
                        alerts.chat(e.record().label() + " streak " + e.length() + " · new best",
                                "Previous best " + e.previous() + date(e.previousAt()));
                    }
                }
                case RecordBook.FestivalEnded e -> festival(e, false);
            }
        }
    }

    private static String date(Optional<Instant> at) {
        return at.map(t -> " · " + t.atZone(ZoneId.systemDefault()).toLocalDate()).orElse("");
    }

    private static String breakdown(Map<String, Long> counts) {
        return "Nurse " + counts.get("nurse_shark") + " · Blue " + counts.get("blue_shark")
                + " · Tiger " + counts.get("tiger_shark") + " · Great White " + counts.get("great_white_shark");
    }

    private void festival(RecordBook.FestivalEnded e, boolean silent) {
        var counts = e.counts();
        long best = Math.max(e.previousBest(), e.total());
        long whiteBest = Math.max(e.previousWhiteBest(), e.greatWhites());
        triggers.fire(Id.of("fishing.festival_ended"), Map.of("sharks", e.total(),
                "nurse", counts.get("nurse_shark"), "blue", counts.get("blue_shark"),
                "tiger", counts.get("tiger_shark"), "great_white", e.greatWhites(), "best", best,
                "great_white_best", whiteBest, "new_best", e.newBest(),
                "great_white_new_best", e.whiteNewBest(), "source", e.source()));
        if (silent || e.total() == 0 || !settings.get(FESTIVAL_SUMMARY)) return;
        boolean chat = e.source().equals("chat");
        String sharks = e.total() + (e.total() == 1 ? " shark" : " sharks");
        if (chat) alerts.notice("minecraft:fishing_rod", "Festival · " + sharks, 3);
        alerts.chat("Festival: " + sharks + " (" + breakdown(counts) + ")"
                        + (e.newBest() ? " · new best" : " · best " + best),
                "Sharks " + best + date(book.bestAt(Record.FESTIVAL_SHARKS))
                        + "\nGreat White best " + whiteBest + date(book.bestAt(Record.FESTIVAL_GREAT_WHITES)));
        if (chat && (e.newBest() || e.whiteNewBest()) && settings.get(SOUND)) alerts.sound(Alerts.Sound.LEVEL_UP);
    }

    private void publish() {
        boolean open = book.festivalOpen();
        active.set(open);
        String sharks = open ? breakdown(book.festivalCounts()) : null;
        if (open) detail.set(sharks);
        else detail.clear();
        var rows = new ArrayList<Row>();
        boolean visible = false;
        for (var r : Record.values()) {
            var publishers = numbers.get(r);
            long current = book.current(r), best = book.best(r);
            visible |= current > 0 || best > 0;
            publishers.best().set(best);
            if (!open && (r == Record.FESTIVAL_SHARKS || r == Record.FESTIVAL_GREAT_WHITES)) {
                publishers.current().clear();
                continue;
            }
            publishers.current().set(current);
            if (r != Record.FESTIVAL_GREAT_WHITES) rows.add(new Row(r, current, best));
        }
        if (visible && settings.get(HUD) && values.get(FishingTracker.ACTIVE).orElse(false)) {
            card.set(new Card(List.copyOf(rows), sharks));
        } else card.clear();
    }

    static HudWidget widget() {
        return HudWidget.builder("fishing.records").hiddenByDefault().name("hud.fishing.records")
                .placement(new Placement(new Placement.Target.Widget(Id.of("fishing.treasure")),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, 0, 4, 1f))
                .activity(FishingTracker.ACTIVE, CARD)
                .happening(reader -> reader.get(CARD).isPresent())
                .content(FishingRecords::content)
                .preview(FishingTracker.ACTIVE, true)
                .preview(CARD, new Card(List.of(new Row(DOUBLE_HOOK, 2, 6), new Row(TREASURE, 4, 11),
                        new Row(GREAT, 1, 3), new Row(OUTSTANDING, 0, 1), new Row(Record.FESTIVAL_SHARKS, 42, 140)),
                        "Nurse 30 · Blue 8 · Tiger 3 · Great White 1"))
                .build();
    }

    static Element content(ValueReader reader) {
        Card view = reader.get(CARD).orElse(null);
        if (view == null) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        for (var row : view.rows()) {
            rows.add(Ui.row(row.record().label(), row.current() + " · " + row.best(),
                    row.current() > 0 && row.current() == row.best() ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        if (view.detail() != null) rows.add(Ui.hint(view.detail()));
        return Ui.card(Ui.header("Fishing records", Ui.value("This session · Best")), rows);
    }
}
