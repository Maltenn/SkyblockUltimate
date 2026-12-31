package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Owner;
import io.github.maltenn.skyblockultimate.features.world.TimerBook.Ended;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.diana_times", islands = {"hub"})
public final class DianaTimes implements Feature {
    private static final String PREFIX = "world.diana_times.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", true);
    public static final Setting<Boolean> RECORD_ALERT = Setting.toggle(PREFIX + "record_alert", false);
    public static final Setting<Boolean> OTHERS = Setting.toggle(PREFIX + "others", false);
    public static final Setting<String> SCOPE = Setting.choice(PREFIX + "scope", "profile", "term", "profile");
    public static final Setting<Boolean> SHARE = Setting.toggle(PREFIX + "share", true);
    public static final Setting<String> SHARE_CHANNEL = Setting.choice(PREFIX + "share_channel", "party",
            "party", "guild", "co-op", "all").onlyIf(SHARE);
    private static final Setting<Boolean> RARE = Setting.toggle("world.diana_rare.enabled", true);
    private static final ValueKey<Boolean> RITUAL = ValueKey.of("mayor.perk.mythological_ritual.active", Boolean.class);
    private static final ValueKey<Card> CARD = ValueKey.of("diana.time_card", Card.class);
    static final ValueKey<String> KIND = ValueKey.of("diana.time_kind", String.class);
    static final ValueKey<String> STATE = ValueKey.of("diana.time_state", String.class);
    static final ValueKey<Long> TIME = ValueKey.of("diana.time_tenths", Long.class);
    static final ValueKey<Long> BEST = ValueKey.of("diana.time_best_tenths", Long.class);
    static final ValueKey<String> LAST = ValueKey.of("diana.time_last_kind", String.class);
    static final ValueKey<Long> LAST_TIME = ValueKey.of("diana.time_last_tenths", Long.class);
    static final Id STARTED = Id.of("diana.time_started");
    static final Id ENDED = Id.of("diana.time_ended");

    private final RareNames names = new RareNames();
    private final RareBook rare = new RareBook(names::kind);
    private final TimerBook timers = new TimerBook();
    private final List<Mob> visible = new ArrayList<>();
    private Set<String> extras;
    private FeatureContext context;
    private Mobs mobs;
    private PlayerPosition position;
    private Vec3 player;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private TimeRecords records;
    private Alerts alerts;
    private Triggers triggers;
    private Subscription demand, digs, catches, maintenance, display;
    private Output<String> kind, state, last;
    private Output<Long> time, best, lastTime;
    private Output<Card> card;
    private Ended recent;
    private long until;
    private String recordScope;
    private ShareOffers.Handle offers;

    private record Output<T>(ValuePublisher<T> publisher, ValueKey<T> key, Values values) {
        void set(T value) {
            if (Objects.equals(value, values.get(key).orElse(null))) return;
            if (value == null) publisher.clear();
            else publisher.set(value);
        }
    }

    private <T> Output<T> output(ValueKey<T> key) {
        return new Output<>(context.own(values.publish(key)), key, values);
    }

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        position = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        records = new TimeRecords(context.service(Trackers.class).tracker(Id.of("diana_times")));
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        kind = output(KIND);
        state = output(STATE);
        time = output(TIME);
        best = output(BEST);
        last = output(LAST);
        lastTime = output(LAST_TIME);
        card = output(CARD);
        offers = context.own(context.service(ShareOffers.class).open(context.featureId(), sent -> {}));
        for (var setting : List.of(SHARE, SHARE_CHANNEL))
            context.own(settings.onChange(setting, ignored -> offers.clear()));
        context.own(context.service(Hud.class).add(HudWidget.builder("world.diana_times").hiddenByDefault()
                .name("Diana kill times").placement(Placement.below(Id.of("world.diana_rare"), 4))
                .rows(2).happening(r -> r.get(CARD).isPresent())
                .content(r -> r.get(CARD).map(Card::render).orElse(Element.EMPTY))
                .preview(CARD, new Card(RareKind.INQUISITOR, 12300, true, false, false, 38000, 44100, 12, 0))
                .build()));
        context.own(this::stop);
        context.on(MobsUpdated.class, event -> {
            if (demand != null) mobs.player().ifPresent(p -> scan(event.mobs(), p));
        });
        context.on(MobDied.class, event -> {
            if (demand == null || (!timers.tracks(event.id()) && rare.get(event.id()) == null)) return;
            long now = clock.millis();
            rare.died(event.id(), now);
            results(timers.died(event.id(), now), now);
            refresh();
        });
        for (var key : List.of(SkyblockValues.PROFILE, SkyblockValues.PROFILE_ID, SkyblockValues.SERVER))
            context.own(values.observe(key, ignored -> {
                stop();
                if (key != SkyblockValues.SERVER) {
                    last.set(null);
                    lastTime.set(null);
                }
                refresh();
            }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.own(values.observe(RITUAL, ignored -> refresh()));
        for (var setting : List.of(HUD, OTHERS, SCOPE))
            context.own(settings.onChange(setting, ignored -> refresh()));
        extras = RareKind.extras(settings.get(DianaRare.EXTRA_NAMES));
        context.own(settings.onChange(DianaRare.EXTRA_NAMES, ignored -> {
            extras = RareKind.extras(settings.get(DianaRare.EXTRA_NAMES));
            if (demand == null) return;
            names.begin(extras);
            long now = clock.millis();
            timers.removeExtras(names::removed);
            apply(rare.removeExtras(names::removed, now), List.of(), now);
            mobs.player().ifPresent(p -> scan(mobs.nearby(), p));
        }));
        refresh();
    }

    private void scan(List<Mob> read, Vec3 feet) {
        boolean first = player == null;
        player = feet;
        visible.clear();
        names.begin(extras);
        names.retain(id -> timers.tracks(id) || rare.remembers(id));
        for (Mob mob : read)
            if (names.visible(mob) && (rare.get(mob.id()) != null || !mobs.leftOver(mob))) visible.add(mob);
        // RareBook needs the initial snapshot even when the Hub is empty.
        if (!first && visible.isEmpty() && !rare.busy() && !timers.busy()) return;
        long now = clock.millis();
        apply(rare.seen(visible, player, now), visible, now);
    }

    private void apply(List<RareBook.Transition> changes, List<Mob> read, long now) {
        var ends = timers.apply(changes, read, now);
        for (var f : timers.starts())
            triggers.fire(STARTED, Map.of("kind", f.kind.value, "owner", lower(f.owner)));
        results(ends, now);
        refresh();
    }

    private void stop() {
        if (demand == null) return;
        demand.close();
        digs.close();
        catches.close();
        if (maintenance != null) maintenance.close();
        if (display != null) display.close();
        demand = digs = catches = maintenance = display = null;
        rare.reset(clock.millis());
        timers.reset();
        names.clear();
        visible.clear();
        player = null;
        recent = null;
        clearFocus();
        card.set(null);
    }

    private void tick() {
        long now = clock.millis();
        if (player != null) player = position.feet().orElse(player);
        apply(rare.tick(player, now), List.of(), now);
    }

    private void refresh() {
        if (!values.get(SkyblockValues.ISLAND).filter("hub"::equals).isPresent()
                || !values.get(RITUAL).orElse(true)) {
            stop();
            return;
        }
        if (demand == null) {
            demand = mobs.need();
            var chat = context.service(ChatPatterns.class);
            digs = chat.on(context.featureId(), RarePatterns.DUG, match ->
                    RareKind.match(match.group("name"), extras).ifPresent(type -> {
                        rare.dug(type, position.feet().orElse(player), clock.millis());
                        refresh();
                    }));
            catches = chat.on(context.featureId(), TimePatterns.CAUGHT, match ->
                    RareKind.match(match.group("name"), extras).ifPresent(type -> {
                        if (player != null) timers.caught(type, position.feet().orElse(player), clock.millis());
                    }));
        }
        timers.others(settings.get(OTHERS));
        long now = clock.millis();
        if (now >= until || (recent != null && recent.owner() == Owner.OTHER && !settings.get(OTHERS)))
            recent = null;
        boolean busy = rare.busy() || timers.busy() || recent != null;
        if (busy && maintenance == null) maintenance = context.scheduler().every(10, this::tick);
        if (!busy && maintenance != null) {
            maintenance.close();
            maintenance = null;
        }
        var focus = timers.focus(player).orElse(null);
        boolean running = settings.get(HUD) && focus != null && focus.started();
        if (running && display == null) display = context.scheduler().every(2, this::refresh);
        if (!running && display != null) {
            display.close();
            display = null;
        }
        publish(focus, now);
    }

    private void clearFocus() {
        kind.set(null);
        time.set(null);
        state.set(null);
        best.set(null);
    }

    private String scope(long now) {
        return settings.get(SCOPE).equals("term") ? StreakBook.term(now) : "";
    }

    private void publish(FightTimer f, long now) {
        if (f == null) clearFocus();
        if (f == null && recent == null) {
            card.set(null);
            return;
        }
        RareKind type = f == null ? recent.kind() : f.kind;
        String prefix = scope(now);
        long pb = records.best(type, prefix);
        long ms = f == null ? recent.fightMillis() : f.started() ? f.millis(now) : -1;
        if (f != null) {
            kind.set(type.value);
            time.set(Math.max(0, ms) / 100);
            state.set(f.suspended >= 0 ? "suspended" : f.started() ? "fight" : "ready");
            best.set(pb < 0 ? null : pb / 100);
        }
        boolean helped = (f == null ? recent.owner() : f.owner) == Owner.OTHER;
        card.set(!settings.get(HUD) ? null : new Card(type, f == null || ms < 0 ? ms : ms / 100 * 100,
                f == null ? recent.full() : f.full(), f == null && recent.oneHit(),
                f == null && prefix.equals(recordScope), pb, records.average(type, prefix),
                records.kills(type, prefix, helped), timers.count() - 1));
    }

    private static String lower(Enum<?> value) { return value.name().toLowerCase(Locale.ROOT); }
    private static long tenths(long ms) { return ms < 0 ? -1 : ms / 100; }

    private void results(List<Ended> ends, long now) {
        for (var e : ends) {
            String prefix = scope(now);
            var outcome = records.record(e, now, prefix);
            boolean record = outcome.status() == TimeRecords.Status.RECORD;
            recent = e;
            recordScope = record ? prefix : null;
            until = now + 10_000;
            offer(e, now);
            last.set(e.kind().value);
            lastTime.set(e.oneHit() ? null : e.fightMillis() / 100);
            if (settings.get(LINE) && e.owner() != Owner.OTHER) alerts.line(line(e, outcome), 4);
            if (record && settings.get(RECORD_ALERT) && records.timed(e.kind(), prefix) >= 3) {
                alerts.asked("minecraft:clock", "New best " + TimeText.duration(e.fightMillis()), 2);
                alerts.sound(Alerts.Sound.LEVEL_UP);
            }
            var fields = new HashMap<String, Object>();
            fields.put("kind", e.kind().value);
            fields.put("owner", lower(e.owner()));
            fields.put("tenths", e.oneHit() ? -1L : tenths(e.fightMillis()));
            fields.put("alive_tenths", tenths(e.aliveMillis()));
            fields.put("full", e.full());
            fields.put("one_hit", e.oneHit());
            fields.put("cocoon", e.hatchMillis() >= 0 || e.outcome() == TimerBook.Finish.COCOONED);
            fields.put("outcome", lower(e.outcome()));
            fields.put("record", record);
            fields.put("best_tenths", tenths(records.best(e.kind(), prefix)));
            fields.put("average_tenths", tenths(records.average(e.kind(), prefix)));
            fields.put("kills", records.kills(e.kind(), prefix, e.owner() == Owner.OTHER));
            triggers.fire(ENDED, fields);
        }
    }

    /** Only a time that is yours and measured from the first hit is worth telling anyone. */
    private void offer(Ended e, long now) {
        if (!settings.get(SHARE) || e.owner() != Owner.OWN || !e.full() || e.oneHit()
                || e.outcome() != TimerBook.Finish.KILLED || e.kind() == RareKind.OTHER_RARE) return;
        offers.set(new ShareOffers.Offer(e.kind().value + "@" + now, "Kill time",
                ShareOffers.Channel.of(settings.get(SHARE_CHANNEL)).orElse(ShareOffers.Channel.PARTY),
                e.kind().word + " killed in " + TimeText.spoken(e.fightMillis()), 20_000, false));
    }

    private String line(Ended e, TimeRecords.Outcome outcome) {
        String name = settings.get(RARE) && settings.get(DianaRare.ALERT_END) ? "" : TimeText.name(e.kind()) + " ";
        String text = name + TimeText.time(e.fightMillis(), e.full(), e.oneHit());
        text += switch (outcome.status()) {
            case FIRST -> " · first time";
            case RECORD -> " · new best, was " + TimeText.duration(outcome.previous());
            case SLOWER -> " · best " + TimeText.duration(outcome.previous());
            case COUNTED -> "";
        };
        if (e.owner() == Owner.MAYBE) text += " · maybe yours";
        if (e.outcome() == TimerBook.Finish.COCOONED) text += " · cocooned";
        if (e.hatchMillis() >= 0) text += " · hatched in " + TimeText.duration(e.hatchMillis());
        if (e.aliveMillis() - e.fightMillis() >= 3000) text += " · alive " + TimeText.duration(e.aliveMillis());
        return text;
    }

    private record Card(RareKind kind, long ms, boolean full, boolean oneHit, boolean record,
                        long best, long average, long kills, long more) {
        Element render() {
            Tone tone = record ? Tone.SUCCESS : Tone.ACCENT;
            String chip = ms < 0 ? "Ready" : TimeText.time(ms, full, oneHit);
            var rows = new ArrayList<Element>();
            if (ms >= 0) rows.add(Ui.row("Fight time", chip + (record ? " · new best" : ""), TimeText.plain(tone)));
            if (best >= 0) rows.add(Ui.meter(Math.clamp((float) ms / Math.max(1, best), 0f, 1f), tone));
            rows.add(Ui.row("Best time", best < 0 ? "None yet" : TimeText.duration(best)));
            String avg = average < 0 ? "None yet" : TimeText.duration(average);
            rows.add(more > 0 ? Ui.hint("+" + more + " more")
                    : Ui.row("Average", avg + " · " + kills + (kills == 1 ? " kill" : " kills")));
            return Ui.card(ms < 0 ? Ui.header(TimeText.name(kind), Ui.chip(chip, tone)) : Ui.header(TimeText.name(kind)), rows);
        }
    }
}
