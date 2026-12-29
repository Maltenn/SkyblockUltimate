package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;

@RegisterFeature(id = "everyday.spooky")
public final class Spooky implements Feature {
    private static final String ID = "everyday.spooky";
    public static final Setting<Boolean> TITLE = Setting.toggle(ID + ".title", true);
    public static final Setting<String> SOUND = Setting.choice(ID + ".sound", "bell", "off", "ping", "bell", "rare");
    public static final Setting<Boolean> PARTY_ONLY = Setting.toggle(ID + ".party_only", false);
    public static final Setting<Long> WINDOW = Setting.wholeNumber(ID + ".window_seconds", 30, 5, 120);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> CANDY = Setting.toggle(ID + ".candy", true).onlyIf(HUD);

    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("spooky.active", Boolean.class);
    public static final ValueKey<Long> SECONDS_LEFT = ValueKey.of("spooky.seconds_left", Long.class);
    public static final ValueKey<Boolean> CHEST_UP = ValueKey.of("spooky.chest_up", Boolean.class);
    public static final ValueKey<Long> SINCE_CHEST = ValueKey.of("spooky.since_chest", Long.class);
    public static final ValueKey<String> LAST_CHEST = ValueKey.of("spooky.last_chest", String.class);
    public static final ValueKey<Long> CHESTS = ValueKey.of("spooky.chests", Long.class);
    public static final ValueKey<Long> CHESTS_TOTAL = ValueKey.of("spooky.chests_total", Long.class);
    public static final ValueKey<Long> PARTY_CHESTS = ValueKey.of("spooky.party_chests", Long.class);
    public static final ValueKey<Long> CANDY_GREEN = ValueKey.of("spooky.candy_green", Long.class);
    public static final ValueKey<Long> CANDY_PURPLE = ValueKey.of("spooky.candy_purple", Long.class);
    public static final ValueKey<Long> CANDY_POINTS = ValueKey.of("spooky.candy_points", Long.class);
    public static final ValueKey<Long> FINAL_CANDY = ValueKey.of("spooky.final_candy", Long.class);
    public static final ValueKey<Long> FINAL_POSITION = ValueKey.of("spooky.final_position", Long.class);
    static final ValueKey<Long> GAP = ValueKey.of("spooky.gap", Long.class);
    static final ValueKey<Long> GAIN = ValueKey.of("spooky.gain", Long.class);
    /** Seconds until the next night, or below zero how many of this night are left. Absent when no night comes anymore. */
    static final ValueKey<Long> NIGHT = ValueKey.of("spooky.night", Long.class);
    static final ValueKey<Boolean> SHOW = ValueKey.of("spooky.show", Boolean.class);
    static final ValueKey<Boolean> SHOW_CANDY = ValueKey.of("spooky.show_candy", Boolean.class);

    /** The festival goes on after a warp; so do its times, its chests and the result on the card. */
    private static final class Kept {
        SpookyBook book;
        String profile;
    }

    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    private Kept kept;
    private Settings settings;
    private Tracker tracker;
    private InstantSource clock;
    private Election election;
    private SkyblockState sky;
    private Alerts alerts;
    private Triggers triggers;
    private SpookyBook book;
    private List<String> footer;
    private boolean identified;
    private boolean visible;
    private long pending;
    private long pendingParty;
    private Output<Boolean> active;
    private Output<Long> secondsLeft;
    private Output<Boolean> chestUp;
    private Output<Long> sinceChest;
    private Output<String> lastChest;
    private Output<Long> chests;
    private Output<Long> chestsTotal;
    private Output<Long> partyChests;
    private Output<Long> candyGreen;
    private Output<Long> candyPurple;
    private Output<Long> candyPoints;
    private Output<Long> finalCandy;
    private Output<Long> finalPosition;
    private Output<Long> gap;
    private Output<Long> gain;
    private Output<Long> night;
    private Output<Boolean> show;
    private Output<Boolean> showCandy;

    private static final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T previous;

        Output(FeatureContext context, ValueKey<T> key) {
            publisher = context.own(context.service(Values.class).publish(key));
        }

        void update(T value) {
            if (Objects.equals(previous, value)) return;
            previous = value;
            if (value == null) publisher.clear();
            else publisher.set(value);
        }
    }

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        clock = context.service(InstantSource.class);
        election = context.service(Election.class);
        sky = context.service(SkyblockState.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        active = new Output<>(context, ACTIVE);
        secondsLeft = new Output<>(context, SECONDS_LEFT);
        chestUp = new Output<>(context, CHEST_UP);
        sinceChest = new Output<>(context, SINCE_CHEST);
        lastChest = new Output<>(context, LAST_CHEST);
        chests = new Output<>(context, CHESTS);
        chestsTotal = new Output<>(context, CHESTS_TOTAL);
        partyChests = new Output<>(context, PARTY_CHESTS);
        candyGreen = new Output<>(context, CANDY_GREEN);
        candyPurple = new Output<>(context, CANDY_PURPLE);
        candyPoints = new Output<>(context, CANDY_POINTS);
        finalCandy = new Output<>(context, FINAL_CANDY);
        finalPosition = new Output<>(context, FINAL_POSITION);
        gap = new Output<>(context, GAP);
        gain = new Output<>(context, GAIN);
        night = new Output<>(context, NIGHT);
        show = new Output<>(context, SHOW);
        showCandy = new Output<>(context, SHOW_CANDY);
        var values = context.service(Values.class);
        kept = KEPT.of(values);
        if (kept.book == null) kept.book = new SpookyBook();
        kept.book.arrive(clock.millis());
        reset();
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::load);
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isEmpty()) return;
            kept.book = new SpookyBook();
            kept.profile = null;
            reset();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(this::load)));
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar().lines()));
        sidebar(sky.sidebar().lines());
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SpookyPatterns.CHEST, match -> found(SpookyPatterns.kind(match))));
        context.own(chat.on(context.featureId(), SpookyPatterns.RESULT,
                match -> result(match.number("candy"), match.number("position"))));
        context.own(settings.onChange(HUD, ignored -> refresh()));
        context.own(settings.onChange(CANDY, ignored -> refresh()));
        context.own(settings.onChange(WINDOW, ignored -> refresh()));
        context.scheduler().every(20, this::refresh);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Spooky Festival")
                .placement(Placement.below(Id.of("everyday.jerry"), 4)).rows(2).show(Show.WHEN_ACTIVE)
                .activity(ACTIVE, FINAL_CANDY).happening(Spooky::takingPart)
                .content(SpookyCard::content).preview(ACTIVE, true).preview(SECONDS_LEFT, 2530L)
                .preview(CHEST_UP, true).preview(SINCE_CHEST, 12L).preview(LAST_CHEST, "trick")
                .preview(CHESTS, 3L).preview(GAP, 360L).preview(CANDY_GREEN, 12L)
                .preview(CANDY_PURPLE, 3L).preview(CANDY_POINTS, 27L).preview(GAIN, 15L).preview(NIGHT, 190L).build()));
    }

    /** The festival comes round every few hours for everyone; the card is for who hunts it. */
    static boolean takingPart(ValueReader values) {
        return values.get(FINAL_CANDY).isPresent() || values.get(CHEST_UP).orElse(false)
                || values.get(CHESTS).orElse(0L) > 0 || values.get(CANDY_POINTS).orElse(0L) > 0;
    }

    private void reset() {
        identified = false;
        pending = pendingParty = 0;
        book = kept.book;
        footer = null;
        chestsTotal.update(null);
        refresh();
    }

    private void load(String id) {
        identified = true;
        boolean other = kept.profile != null && !kept.profile.equals(id);
        kept.profile = id;
        if (other) {
            book = kept.book = new SpookyBook();
            footer = null;
            readSidebar(sky.sidebar().lines());
        }
        if (pending > 0) tracker.add("chests", pending);
        if (pendingParty > 0) tracker.add("party_chests", pendingParty);
        pending = pendingParty = 0;
        chestsTotal.update((long) tracker.total("chests"));
        refresh();
    }

    private Matcher festival;

    private void sidebar(List<String> lines) {
        readSidebar(lines);
        refresh();
    }

    private void readSidebar(List<String> lines) {
        var pattern = SpookyPatterns.FESTIVAL.compiled();
        if (festival == null || festival.pattern() != pattern) festival = pattern.matcher("");
        long left = 0;
        for (String line : lines) {
            if (festival.reset(line).matches()) {
                left = SpookyPatterns.seconds(festival.group("time"));
                break;
            }
        }
        festival.reset("");
        book.sidebar(left, clock.millis());
    }

    private long count() {
        return identified ? (long) tracker.session("chests") : pending;
    }

    private void found(String kind) {
        long now = clock.millis();
        long since = book.since(now);
        if (!book.chest(kind, now)) return;
        boolean party = "party".equals(kind);
        if (identified) {
            tracker.add("chests", 1);
            if (party) tracker.add("party_chests", 1);
            chestsTotal.update((long) tracker.total("chests"));
        } else {
            pending++;
            if (party) pendingParty++;
        }
        long left = refresh();
        triggers.fire(Id.of("spooky.chest"), Map.of("kind", kind, "session", count(),
                "total", identified ? (long) tracker.total("chests") : count(),
                "seconds_since", since, "seconds_left", left));
        if (!party && settings.get(PARTY_ONLY)) return;
        if (settings.get(TITLE)) alerts.notice("minecraft:jack_o_lantern", party ? "Party chest" : "Trick or Treat chest", 2);
        switch (settings.get(SOUND)) {
            case "bell" -> alerts.sound(Alerts.Sound.BELL);
            case "ping" -> alerts.sound(Alerts.Sound.PING);
            case "rare" -> alerts.sound(Alerts.Sound.RARE);
        }
    }

    private void result(long score, long position) {
        book.result(score, position, clock.millis());
        if (identified) {
            tracker.setLabel("last_candy", Long.toString(score));
            tracker.setLabel("last_position", Long.toString(position));
        }
        refresh();
        triggers.fire(Id.of("spooky.result"), Map.of("candy", score, "position", position));
    }

    private long refresh() {
        long now = clock.millis();
        long left = book.refresh(now, at -> election.window(SkyblockEvent.SPOOKY_FESTIVAL, at).orElseThrow());
        boolean on = book.active(now);
        boolean result = book.finished(now);
        if (!on && !result && !visible) return left;
        visible = on || result;
        if (on) {
            var lines = sky.tabList().footer();
            if (!lines.equals(footer)) {
                footer = lines;
                book.read(SpookyPatterns.candy(lines));
            }
        }
        var reading = on ? book.candy() : null;
        long count = on ? count() : 0;
        active.update(on ? true : null);
        secondsLeft.update(left < 0 ? null : left);
        chestUp.update(on ? book.up(now, settings.get(WINDOW)) : null);
        sinceChest.update(on && book.kind() != null ? book.since(now) : null);
        lastChest.update(on ? book.kind() : null);
        chests.update(on ? count : null);
        partyChests.update(on ? (identified ? (long) tracker.session("party_chests") : pendingParty) : null);
        candyGreen.update(reading == null ? null : reading.green());
        candyPurple.update(reading == null ? null : reading.purple());
        candyPoints.update(reading == null ? null : reading.points());
        finalCandy.update(result ? book.score() : null);
        finalPosition.update(result ? book.position() : null);
        gap.update(!on || book.chests() < 2 ? null : book.average(book.chests()));
        gain.update(reading == null ? null : book.gained());
        // The card needs it only for who has candy.
        night.update(reading == null || left <= 0 ? null : SpookyBracket.night(now / 1000, left));
        show.update(visible ? settings.get(HUD) : null);
        showCandy.update(on ? settings.get(CANDY) : null);
        return left;
    }
}
