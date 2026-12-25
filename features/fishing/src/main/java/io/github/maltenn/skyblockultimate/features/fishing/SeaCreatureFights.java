package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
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
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.features.fishing.KillTimes.Measured;
import io.github.maltenn.skyblockultimate.features.fishing.RareCreatures.Ended;
import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

/** Local health list and per-profile kill times for fished creatures (#449). */
@RegisterFeature(id = "fishing.fights")
public final class SeaCreatureFights implements Feature {
    private static final String PREFIX = "fishing.fights.";
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 4, 1, 8);
    public static final Setting<Boolean> OTHERS = Setting.toggle(PREFIX + "others", false);
    public static final Setting<String> MIN_RARITY = Setting.text(PREFIX + "min_rarity", "common");
    public static final Setting<String> CREATURES = Setting.text(PREFIX + "creatures", "").more();
    public static final Setting<Long> FORGET_MINUTES = Setting.wholeNumber(PREFIX + "forget_minutes", 6, 1, 15);
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", false);
    public static final Setting<Boolean> RECORD_ALERT = Setting.toggle(PREFIX + "record_alert", false);

    public static final ValueKey<Long> OWN = ValueKey.of("fishing.fights_own", Long.class);
    public static final ValueKey<Long> NEARBY = ValueKey.of("fishing.fights_nearby", Long.class);
    public static final ValueKey<String> TARGET = ValueKey.of("fishing.fight_target", String.class);
    public static final ValueKey<Long> HEALTH = ValueKey.of("fishing.fight_health", Long.class);
    public static final ValueKey<Long> MAX_HEALTH = ValueKey.of("fishing.fight_max_health", Long.class);
    public static final ValueKey<Double> PERCENT = ValueKey.of("fishing.fight_percent", Double.class);
    public static final ValueKey<Long> SECONDS = ValueKey.of("fishing.fight_seconds", Long.class);
    public static final ValueKey<Long> POOL_HEALTH = ValueKey.of("fishing.fights_pool_health", Long.class);
    public static final ValueKey<String> KILL_LAST = ValueKey.of("fishing.kill_last", String.class);
    public static final ValueKey<Long> KILL_LAST_TENTHS = ValueKey.of("fishing.kill_last_tenths", Long.class);
    public static final ValueKey<Long> KILL_AVG_TENTHS = ValueKey.of("fishing.kill_avg_tenths", Long.class);
    public static final ValueKey<Long> KILL_BEST_TENTHS = ValueKey.of("fishing.kill_best_tenths", Long.class);
    public static final ValueKey<Long> KILLS_SESSION = ValueKey.of("fishing.kills_session", Long.class);
    public static final ValueKey<Long> KILLS_PER_HOUR = ValueKey.of("fishing.kills_per_hour", Long.class);
    public static final ValueKey<Long> FIGHTS_UNSURE = ValueKey.of("fishing.fights_unsure", Long.class);
    private static final ValueKey<Rows> CARD = ValueKey.of("fishing.fight_rows", Rows.class);
    private final RareCreatures fights = new RareCreatures();
    private final SpeciesCounter counter = new SpeciesCounter();
    private Settings settings;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private Mobs mobs;
    private InstantSource clock;
    private Subscription need;
    private Tracker tracker;
    private int limit;
    private boolean others;
    private boolean line;
    private boolean recordAlert;
    private List<Summary> leaders = List.of();
    private String hint = "";
    private ValuePublisher<Long> fightsOwn;
    private ValuePublisher<Long> fightsNearby;
    private ValuePublisher<String> fightTarget;
    private ValuePublisher<Long> fightHealth;
    private ValuePublisher<Long> fightMaxHealth;
    private ValuePublisher<Double> fightPercent;
    private ValuePublisher<Long> fightSeconds;
    private ValuePublisher<Long> fightsPoolHealth;
    private ValuePublisher<String> killLast;
    private ValuePublisher<Long> killLastTenths;
    private ValuePublisher<Long> killAvgTenths;
    private ValuePublisher<Long> killBestTenths;
    private ValuePublisher<Long> killsSession;
    private ValuePublisher<Long> killsPerHour;
    private ValuePublisher<Long> fightsUnsure;
    private ValuePublisher<Rows> card;

    @Override
    public void activate(FeatureContext context) {
        FishingActivity.READING.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        mobs = context.service(Mobs.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("sea_creature_fights"));
        fightsOwn = context.own(values.publish(OWN));
        fightsNearby = context.own(values.publish(NEARBY));
        fightTarget = context.own(values.publish(TARGET));
        fightHealth = context.own(values.publish(HEALTH));
        fightMaxHealth = context.own(values.publish(MAX_HEALTH));
        fightPercent = context.own(values.publish(PERCENT));
        fightSeconds = context.own(values.publish(SECONDS));
        fightsPoolHealth = context.own(values.publish(POOL_HEALTH));
        killLast = context.own(values.publish(KILL_LAST));
        killLastTenths = context.own(values.publish(KILL_LAST_TENTHS));
        killAvgTenths = context.own(values.publish(KILL_AVG_TENTHS));
        killBestTenths = context.own(values.publish(KILL_BEST_TENTHS));
        killsSession = context.own(values.publish(KILLS_SESSION));
        killsPerHour = context.own(values.publish(KILLS_PER_HOUR));
        fightsUnsure = context.own(values.publish(FIGHTS_UNSURE));
        card = context.own(values.publish(CARD));
        fights.keepEnds();
        context.own((Subscription) this::release);
        context.own(values.observe(FishingTracker.ACTIVE, ignored -> demand()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        SeaCreatureSpecies.listen(context, counter, clock, (species, inline) -> {
            Instant now = clock.instant();
            int count = counter.count(now, inline, true);
            if (allowed()) fights.caught(species, count, now);
        });
        SeaCreatureSpecies.cocoons(context, species -> {
            if (allowed()) fights.cocooned(species, clock.instant());
        });
        context.on(MobsUpdated.class, event -> {
            if (need == null) return;
            Instant now = clock.instant();
            fights.snapshot(event.mobs(), mobs.player(), now);
            publish(now);
        });
        context.on(MobDied.class, event -> {
            if (need == null || !fights.tracking()) return;
            Instant now = clock.instant();
            fights.died(event.id(), now);
            publish(now);
        });
        context.scheduler().every(20, this::tick);
        for (Setting<?> setting : List.of(ROWS, OTHERS, LINE, RECORD_ALERT)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(settings.onChange(MIN_RARITY, ignored -> configure()));
        context.own(settings.onChange(CREATURES, ignored -> configure()));
        context.own(settings.onChange(FORGET_MINUTES, ignored -> configure()));
        configure();
        refresh();
        context.own(context.service(Hud.class).add(widget()));
    }

    private void configure() {
        fights.configure(settings.get(MIN_RARITY), settings.get(FORGET_MINUTES), settings.get(CREATURES));
        tick();
    }

    private void refresh() {
        limit = settings.get(ROWS).intValue();
        others = settings.get(OTHERS);
        line = settings.get(LINE);
        recordAlert = settings.get(RECORD_ALERT);
        history();
        publish(clock.instant());
    }

    private boolean allowed() {
        return switch (values.get(SkyblockValues.ISLAND).orElse("")) {
            case "dungeon", "kuudra", "kuudras_hollow" -> false;
            default -> true;
        };
    }

    private void reset() {
        fights.clear();
        counter.cancel();
        history();
        publish(clock.instant());
    }

    private void release() {
        Subscription old = need;
        need = null;
        if (old != null) old.close();
    }

    private void demand() {
        if (!allowed() || !(fights.tracking() || values.get(FishingTracker.ACTIVE).orElse(false))) release();
        else if (need == null) need = mobs.need();
    }

    private void tick() {
        Instant now = clock.instant();
        fights.advance(now);
        // Session resets have no event.
        boolean changed = tracker.session("kills") != values.get(KILLS_SESSION).orElse(0L)
                || tracker.session("unsure") != values.get(FIGHTS_UNSURE).orElse(0L);
        if (changed) history();
        if (changed || need != null) publish(now);
        else if (!hint.isEmpty()) killsPerHour.set(Math.round(tracker.perHour("kills")));
    }

    private void publish(Instant now) {
        List<Fight> live = fights.fights(now);
        fightsNearby.set((long) live.size());
        fightsOwn.set(live.stream().filter(Fight::own).count());
        fightsPoolHealth.set(live.stream().filter(Fight::own).mapToLong(f -> f.health().orElse(0)).sum());
        Fight target = !live.isEmpty() && live.getFirst().own() ? live.getFirst() : null;
        if (target == null) {
            fightTarget.clear();
            fightHealth.clear();
            fightMaxHealth.clear();
            fightPercent.clear();
            fightSeconds.clear();
        } else {
            fightTarget.set(target.species().name());
            target.health().ifPresentOrElse(fightHealth::set, fightHealth::clear);
            target.maximum().ifPresentOrElse(fightMaxHealth::set, fightMaxHealth::clear);
            if (target.percent() < 0) fightPercent.clear();
            else fightPercent.set(target.percent());
            fightSeconds.set(target.seconds(now));
        }
        demand();
        fights.drain();
        fights.drainEnded().forEach(this::finish);
        killsPerHour.set(Math.round(tracker.perHour("kills")));
        List<Row> rows = live.stream().filter(f -> f.own() || others).limit(limit)
                .map(f -> Row.of(f, now, f == target)).toList();
        if (!allowed() || rows.isEmpty() && hint.isEmpty()) card.clear();
        else card.set(new Rows(rows, leaders, hint));
    }

    private void finish(Ended end) {
        Species species = end.species();
        String key = species.key();
        long alive = KillTimes.elapsed(end.first(), end.end()) / 100;
        if (!end.reason().equals("killed")) {
            if (!end.own()) return;
            if (end.reason().equals("gone")) {
                tracker.add("unsure", 1);
                fightsUnsure.set(Math.round(tracker.session("unsure")));
            }
            triggers.fire(Id.of("fishing.creature_lost"), Map.of("species", key, "name", species.name(),
                    "reason", end.reason(), "alive_tenths", alive));
            return;
        }

        Measured time = KillTimes.measure(end).orElse(new Measured(0, alive * 100, false, false));
        boolean record = end.own() && save(species, time);
        triggers.fire(Id.of("fishing.creature_killed"), Map.ofEntries(
                Map.entry("species", key), Map.entry("name", species.name()), Map.entry("rarity", species.rarity()),
                Map.entry("own", end.own()), Map.entry("tenths", time.clean() ? time.fightMillis() / 100 : -1L),
                Map.entry("alive_tenths", alive), Map.entry("one_hit", time.oneHit()), Map.entry("clean", time.clean()),
                Map.entry("record", record), Map.entry("avg_tenths", tenths(average(key))),
                Map.entry("best_tenths", tenths(best(key))), Map.entry("count", Math.round(tracker.total("kills." + key)))));
    }

    private boolean save(Species species, Measured time) {
        String key = species.key();
        tracker.add("kills", 1);
        tracker.add("kills." + key, 1);
        boolean record = false;
        String result = species.name() + " killed";
        if (time.clean()) {
            long previous = best(key);
            if (previous < 0 || time.fightMillis() < previous) {
                record = previous >= 0 && tracker.total("clean." + key) >= 3;
                tracker.setLabel("best." + key, Long.toString(time.fightMillis()));
            }
            tracker.add("fight_ms." + key, time.fightMillis());
            tracker.add("clean." + key, 1);
            result = species.name() + " " + (time.oneHit() ? "one hit" : KillTimes.format(time.fightMillis()));
        }
        tracker.setLabel("last", key);
        tracker.setLabel("last_tenths", Long.toString(time.clean() ? time.fightMillis() / 100 : -1L));
        tracker.setLabel("last_hint", "Last " + result + (record ? " · record" : ""));
        history();
        if (line) alerts.line(result + (time.clean() ? " · avg " + KillTimes.format(average(key)) : ""), 2);
        if (record && recordAlert) {
            alerts.notice("minecraft:nautilus_shell", species.name() + " record " + KillTimes.format(time.fightMillis()), 2);
            alerts.sound(Alerts.Sound.LEVEL_UP);
        }
        return record;
    }

    private static long tenths(long millis) {
        return millis < 0 ? -1 : millis / 100;
    }

    private long average(String key) {
        return KillTimes.average(tracker.total("fight_ms." + key), tracker.total("clean." + key));
    }

    private long best(String key) {
        return tracker.label("best." + key).flatMap(SavedNumbers::whole).orElse(-1L);
    }

    // Rank only when history or settings change, never on movement.
    private void history() {
        long session = Math.round(tracker.session("kills"));
        killsSession.set(session);
        fightsUnsure.set(Math.round(tracker.session("unsure")));
        Species last = session == 0 ? null : tracker.label("last").flatMap(SeaCreatureCatalog::byKey).orElse(null);
        if (last == null) {
            hint = "";
            leaders = List.of();
            killLast.clear();
            killLastTenths.clear();
            killAvgTenths.clear();
            killBestTenths.clear();
            return;
        }
        killLast.set(last.name());
        killLastTenths.set(tracker.label("last_tenths").flatMap(SavedNumbers::whole).orElse(-1L));
        killAvgTenths.set(tenths(average(last.key())));
        killBestTenths.set(tenths(best(last.key())));
        hint = tracker.label("last_hint").orElse("");
        leaders = SeaCreatureCatalog.all().stream().filter(s -> tracker.session("clean." + s.key()) > 0)
                .map(s -> new Summary(s.name(), Math.round(tracker.session("kills." + s.key())),
                        "avg " + KillTimes.format(average(s.key())) + " · best " + KillTimes.format(best(s.key()))))
                .sorted(Comparator.comparingLong(Summary::count).reversed()).limit(limit).toList();
    }

    private record Rows(List<Row> live, List<Summary> leaders, String hint) {}
    private record Summary(String name, long count, String times) {}
    private record Row(String name, String detail, Tone tone, long meter) {
        static Row of(Fight fight, Instant now, boolean target) {
            double pct = fight.percent();
            Tone tone = !fight.own() ? Tone.INFO : pct < 0 || pct >= 50 ? Tone.NEUTRAL
                    : pct < 25 ? Tone.DANGER : Tone.WARNING;
            String detail = fight.health().isEmpty() ? "health unknown" : compact(fight.health())
                    + (fight.maximum().isPresent() ? "/" + compact(fight.maximum()) : "") + "❤";
            if (!fight.own()) detail += " · other player";
            if (fight.immune() > 0) detail += " · immune " + fight.immune() + "s";
            if (!fight.shield().isEmpty()) detail += " · " + fight.shield();
            if (fight.firstHit().isPresent()) detail += " · " + fight.seconds(now) + "s in";
            return new Row(fight.species().name(), detail, tone, target ? Math.round(pct) : -1);
        }

        private static String compact(OptionalLong hp) {
            return FishingProfit.compact(hp.orElseThrow()).replace(".0k", "k").replace(".0M", "M");
        }
    }

    private static HudWidget widget() {
        return HudWidget.builder("fishing.fights").name("hud.fishing.fights").hiddenByDefault()
                .placement(new Placement(new Placement.Target.Widget(Id.of("fishing.rare_highlight")),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, 0, 4, 1f))
                .content(SeaCreatureFights::content).activity(OWN, KILL_LAST_TENTHS)
                .preview(OWN, 1L).preview(KILL_LAST_TENTHS, 29L)
                .preview(CARD, new Rows(List.of(new Row("Thunder", "8M/20M❤ · 7s in", Tone.WARNING, 40)),
                        List.of(new Summary("Sea Walker", 12, "avg 3.1s · best 2.4s")), "Last Sea Walker 2.9s"))
                .build();
    }

    static Element content(ValueReader values) {
        Rows rows = values.get(CARD).orElse(null);
        if (rows == null) return Element.EMPTY;
        List<Element> body = new ArrayList<>();
        for (Row row : rows.live()) {
            body.add(Ui.row(row.name(), row.detail(), row.tone()));
            if (row.meter() >= 0) body.add(Ui.meter(row.meter() / 100f, row.tone()));
        }
        for (Summary s : rows.leaders()) body.add(Ui.row(s.name() + " ×" + s.count(), s.times()));
        if (!rows.hint().isEmpty()) body.add(Ui.hint(rows.hint()));
        return Ui.card(Ui.header("Fights"), body);
    }
}
