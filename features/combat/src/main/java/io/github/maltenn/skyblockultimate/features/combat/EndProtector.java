package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.Told;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

@RegisterFeature(id = "combat.end_protector", islands = {"combat_3"})
public final class EndProtector implements Feature {
    public static final Setting<Boolean> RISE_ALERT = Setting.toggle("combat.end_protector.rise_alert", true);
    public static final Setting<Boolean> WAYPOINT = Setting.toggle("combat.end_protector.waypoint", true);
    public static final Setting<Boolean> RESULT = Setting.toggle("combat.end_protector.result", true);
    public static final Setting<Boolean> SHOW_LOCATION = Setting.toggle("combat.end_protector.location", true);

    public static final ValueKey<Long> STAGE = ValueKey.of("protector.stage", Long.class);
    public static final ValueKey<String> PHASE = ValueKey.of("protector.phase", String.class);
    public static final ValueKey<String> LOCATION = ValueKey.of("protector.location", String.class);
    public static final ValueKey<Long> X = ValueKey.of("protector.x", Long.class);
    public static final ValueKey<Long> Z = ValueKey.of("protector.z", Long.class);
    public static final ValueKey<Long> DISTANCE = ValueKey.of("protector.distance", Long.class);
    public static final ValueKey<Long> ZEALOTS = ValueKey.of("protector.zealots", Long.class);
    public static final ValueKey<Long> HP = ValueKey.of("protector.hp", Long.class);
    public static final ValueKey<Double> DAMAGE = ValueKey.of("protector.damage", Double.class);
    public static final ValueKey<Long> LAST_PLACE = ValueKey.of("protector.last_place", Long.class);
    public static final ValueKey<Long> LAST_WEIGHT = ValueKey.of("protector.last_weight", Long.class);
    public static final ValueKey<Double> LAST_DAMAGE = ValueKey.of("protector.last_damage", Double.class);
    public static final ValueKey<Long> FIGHTS_TOTAL = ValueKey.of("protector.fights_total", Long.class);
    public static final ValueKey<Long> TOP3_TOTAL = ValueKey.of("protector.top3_total", Long.class);
    public static final ValueKey<Long> BEST_PLACE = ValueKey.of("protector.best_place", Long.class);
    public static final ValueKey<Long> BEST_WEIGHT = ValueKey.of("protector.best_weight", Long.class);

    // Waypoint requires packed ARGB. Tone.ACCENT is a theme token.
    private static final int MARKER = 0xFF5599FF;
    private static final String END = "combat_3";
    private static final ValueKey<Card> CARD = ValueKey.of("combat.end_protector.card", Card.class);
    private record Card(Long hp, long max, Double damage, long zealots, ProtectorFight.Result result) {}

    private record History(Tracker tracker) implements ProtectorBook.Store {
        public long total(String key) { return Math.round(tracker.total(key)); }
        public void add(String key, long amount) { tracker.add(key, amount); }
        public Optional<String> label(String key) { return tracker.label(key); }
        public void setLabel(String key, String value) { tracker.setLabel(key, value); }
    }

    private FeatureContext context;
    private InstantSource time;
    private final AreaTab areaTab = new AreaTab();
    private Settings settings;
    private Values values;
    private Mobs mobs;
    private ProtectorBook book;
    private ProtectorStage stage;
    private ProtectorFight fight;
    private ProtectorFight closing;
    private ProtectorFight.Result last;
    private static final Told TOLD = new Told(Duration.ofMinutes(5));
    private Told.News news;
    private Instant resultAt;
    private Instant spawned;
    private long secondsAlive;
    private ProtectorSpots.Spot marked;
    private ProtectorSpots.Sighting scanned;
    private Subscription marker;
    private final List<Subscription> watches = new ArrayList<>();
    private final List<Runnable> publishers = new ArrayList<>();

    @Override
    public void activate(FeatureContext context) {
        news = TOLD.open(context);
        this.context = context;
        time = context.service(InstantSource.class);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        mobs = context.service(Mobs.class);
        book = new ProtectorBook(new History(context.service(Trackers.class).tracker(Id.of("protector"))));
        publish(STAGE, () -> stage.stage());
        publish(PHASE, () -> stage.phase());
        publish(LOCATION, () -> stage.spot().map(ProtectorSpots.Spot::label).orElse(null));
        publish(X, () -> stage.spot().map(s -> (long) s.x()).orElse(null));
        publish(Z, () -> stage.spot().map(s -> (long) s.z()).orElse(null));
        publish(DISTANCE, () -> distance());
        publish(ZEALOTS, () -> fight.zealots());
        publish(HP, () -> fight.hp());
        publish(DAMAGE, () -> fight.damage());
        publish(LAST_PLACE, () -> last == null ? null : (long) last.place());
        publish(LAST_WEIGHT, () -> last == null ? null : last.weight());
        publish(LAST_DAMAGE, () -> last == null ? null : last.damage());
        publish(FIGHTS_TOTAL, () -> book.fights());
        publish(TOP3_TOTAL, () -> book.top3());
        publish(BEST_PLACE, () -> book.bestPlace());
        publish(BEST_WEIGHT, () -> book.bestWeight());
        publish(CARD, this::card);
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.end_protector").takesTurns("combat.area_bosses", 30)
                .name("hud.combat.end_protector").placement(Placement.below(Id.of("combat.area_bosses"), 4))
                .content(EndProtector::content).activity(CARD)
                .preview(CARD, new Card(4_600_000L, 5_000_000, 439753.6, 27, null)).build()));

        context.own((Subscription) this::release);
        for (var key : List.of(SkyblockValues.SERVER, SkyblockValues.ISLAND)) {
            context.own(values.observe(key, ignored -> reset()));
        }
        WarpMemory.onProfile(context, this::refresh, this::reset);
        context.own(values.observe(Zealots.KILLS, kills -> {
            if (inEnd()) {
                kills.ifPresent(fight::zealots);
                refresh();
            }
        }));
        context.own(settings.onChange(SHOW_LOCATION, ignored -> watch()));
        context.own(settings.onChange(WAYPOINT, ignored -> refresh()));
        context.on(BlockChanged.class, event -> {
            if (scanning() && ProtectorSpots.HEADS.contains(event.to())) head(event.position());
        });
        context.on(TabWidgetChanged.class, event -> event.widget().ifPresent(this::areaTab));
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar().lines()));
        listen(ProtectorPatterns.TREMOR, m -> update(stage.tremor(time.instant()), "chat"));
        listen(ProtectorPatterns.RISING, m -> {
            if (!stage.phase().equals("alive") && !stage.phase().equals("down")) {
                update(stage.rising(time.instant()), "chat");
            }
        });
        listen(ProtectorPatterns.RISEN, m -> {
            if (!stage.phase().equals("down")) update(stage.risen(time.instant()), "chat");
        });
        listen(ProtectorPatterns.DOWN, m -> down());
        summary(EndFightPatterns.DAMAGER, (f, m) ->
                f.damager((int) m.number("position"), m.group("player"), number(m.group("damage"))));
        summary(EndFightPatterns.YOUR_DAMAGE, (f, m) ->
                f.yourLine(number(m.group("damage")), (int) m.number("position")));
        summary(ProtectorPatterns.ZEALOTS, (f, m) -> f.zealotsLine(m.number("zealots")));
        reset();
        var state = context.service(SkyblockState.class);
        state.tabList().widgets().forEach(this::areaTab);
        sidebar(state.sidebar().lines());
        context.scheduler().every(20, this::poll);
    }

    private boolean inEnd() { return END.equals(values.get(SkyblockValues.ISLAND).orElse("")); }
    private boolean scanning() { return inEnd() && settings.get(SHOW_LOCATION); }

    private <T> void publish(ValueKey<T> key, Supplier<T> read) {
        var publisher = context.own(values.publish(key));
        publishers.add(() -> {
            T value = inEnd() ? read.get() : null;
            if (value == null) publisher.clear();
            else publisher.set(value);
        });
    }

    private void reset() {
        areaTab.forget();
        stage = new ProtectorStage();
        closing = null;
        last = null;
        resultAt = spawned = null;
        startCounting();
        watch();
    }

    private void startCounting() {
        fight = new ProtectorFight();
        values.get(Zealots.KILLS).ifPresent(fight::zealots);
    }

    private void release() {
        scanned = null;
        watches.forEach(Subscription::close);
        watches.clear();
        if (marker != null) marker.close();
        marker = null;
        marked = null;
    }

    private void watch() {
        release();
        if (scanning()) {
            // Even without block hooks or nearby scans, tab and chat remain independent.
            watches.add(mobs.need());
            watches.add(mobs.watchBlocks(ProtectorSpots.HEADS, 32, 12));
            watches.add(context.service(BlockChanges.class).watch(ProtectorSpots.HEADS));
        } else {
            stage.clearSpot();
        }
        refresh();
    }

    private Long distance() {
        return stage.spot().flatMap(s -> context.service(PlayerPosition.class).feet().or(mobs::player)
                .map(p -> ProtectorSpots.distance(s, p))).orElse(null);
    }

    private void refresh() {
        publishers.forEach(Runnable::run);
        var target = scanning() && stage.active() && settings.get(WAYPOINT) ? stage.spot().orElse(null) : null;
        if (Objects.equals(target, marked)) return;
        if (marker != null) marker.close();
        marked = target;
        marker = target == null ? null : context.service(Waypoints.class).temporary(END,
                new Waypoint("Protector", target.x(), 5, target.z(), MARKER));
    }

    private void listen(TextPattern pattern, Consumer<TextMatch> action) {
        context.own(context.service(ChatPatterns.class).on(context.featureId(), pattern, match -> {
            if (inEnd()) action.accept(match);
        }));
    }

    private void areaTab(TabWidget widget) {
        if (inEnd()) areaTab.read(widget, this::tab);
    }

    private void tab(TabWidget widget) {
        if (!inEnd() || !widget.name().equals("Protector") || stage.phase().equals("down")) return;
        if (readTab(widget.header())) return;
        for (String line : widget.lines()) if (readTab(line)) return;
    }

    private boolean readTab(String line) {
        var existing = AreaBosses.PROTECTOR_TAB.compiled().matcher(line);
        var phase = ProtectorPatterns.PHASE.compiled().matcher(line);
        if (existing.matches()) update(stage.tab(existing.group("stage"), time.instant()), "tab");
        else if (phase.matches()) update(stage.tab(phase.group("phase"), time.instant()), "tab");
        else return false;
        return true;
    }

    private static double number(String text) { return Double.parseDouble(text.replace(",", "")); }

    private void sidebar(List<String> lines) {
        if (!inEnd() || !stage.active()) return;
        fight.clearSidebarHp();
        for (String line : lines) {
            var hp = EndFightPatterns.BOSS_HP.compiled().matcher(line);
            if (hp.matches()) {
                if (!hp.group("boss").equals("Protector")) {
                    refresh();
                    return;
                }
                fight.hp((long) number(hp.group("hp")));
            }
        }
        for (String line : lines) {
            var damage = EndFightPatterns.DAMAGE.compiled().matcher(line);
            if (damage.matches()) fight.damage(number(damage.group("damage")));
        }
        refresh();
    }

    private void head(Vec3 position) {
        if (stage.phase().equals("down") || stage.phase().equals("alive")) return;
        ProtectorSpots.head(position).ifPresent(s -> {
            scanned = s;
            update(stage.head(s, time.instant()), "head");
        });
    }

    private void scan() {
        // A cached snapshot is not a new sighting. Replaying it could undo a later tremor.
        for (var block : mobs.blocks()) {
            if (block.holder() != BlockSeen.Holder.PLACED || !ProtectorSpots.HEADS.contains(block.block())) continue;
            var sighting = ProtectorSpots.head(block.position()).orElse(null);
            if (sighting == null) continue;
            if (!sighting.equals(scanned)) {
                scanned = sighting;
                update(stage.head(sighting, time.instant()), "head");
            }
            return;
        }
        scanned = null;
    }

    private void poll() {
        if (!inEnd()) return;
        Instant now = time.instant();
        if (stage.tick(now) != null) closing = null;
        if (scanning() && !stage.phase().equals("down")) {
            if (mobs.blocksAvailable() && !stage.phase().equals("alive")) scan();
            for (var mob : mobs.nearby()) {
                if (!mob.name().equals("Endstone Protector")) continue;
                mob.health().ifPresent(hp -> fight.bodyHp(hp, mob.maxHealth().orElse(5_000_000)));
                update(stage.body(mob.position(), now), "body");
                break;
            }
        }
        refresh();
    }

    private void update(ProtectorStage.Change change, String source) {
        if (change == null) return;
        refresh();
        String location = values.get(LOCATION).orElse("");
        var triggers = context.service(Triggers.class);
        if (!source.equals("body") && !Objects.equals(change.oldStage(), change.stage())) {
            triggers.fire(Id.of("protector.stage"), Map.of("stage", change.stage(), "location", location,
                    "source", source));
        }
        if (change.phase().equals(change.oldPhase())) return;
        if (!change.phase().equals("imminent")) news.over(values.get(SkyblockValues.SERVER).orElse(""));
        if (change.phase().equals("alive")) {
            spawned = time.instant();
            triggers.fire(Id.of("protector.spawned"), Map.of("location", location));
        } else if (change.phase().equals("imminent")) {
            if (news.again(values.get(SkyblockValues.SERVER).orElse(""))) return;
            Map<String, Object> fields = new HashMap<>();
            fields.put("location", location);
            values.get(X).ifPresent(x -> fields.put("x", x));
            values.get(Z).ifPresent(z -> fields.put("z", z));
            values.get(DISTANCE).ifPresent(d -> fields.put("distance", d));
            triggers.fire(Id.of("protector.rising"), fields);
            // Area boss timers says "soon" only when this line, which also says where, does not come.
            if (settings.get(RISE_ALERT) && !location.isEmpty()) {
                String where = location
                        + values.get(DISTANCE).map(d -> " · " + d + " m").orElse("");
                String hover = stage.spot().map(s -> s.x() + ", " + s.z() + " · ").orElse("")
                        + "stage " + stage.stage() + "/5";
                context.service(Alerts.class).chat("End Stone Protector rising · " + where, hover);
                OneVoice.of(context).tell(OneVoice.PROTECTOR_SOON);
            }
        }
    }

    private void down() {
        if (stage.phase().equals("down")) return;
        Instant now = time.instant();
        secondsAlive = spawned == null ? 0 : Math.max(0, Duration.between(spawned, now).toSeconds());
        spawned = null;
        stage.down(now);
        closing = fight;
        startCounting();
        refresh();
        finish();
    }

    private void summary(TextPattern pattern, BiConsumer<ProtectorFight, TextMatch> accept) {
        listen(pattern, match -> {
            if (stage.phase().equals("alive")) {
                accept.accept(fight, match);
            } else if (closing != null && time.instant().isBefore(stage.since().plusSeconds(15))) {
                accept.accept(closing, match);
                finish();
            }
        });
    }

    private void finish() {
        closing.result().ifPresent(result -> {
            closing = null;
            last = result;
            resultAt = time.instant();
            book.record(result, resultAt);
            refresh();
            context.service(Triggers.class).fire(Id.of("protector.down"), Map.of(
                    "place", (long) result.place(), "damage", result.damage(), "zealots", result.zealots(),
                    "weight", result.weight(), "seconds_alive", secondsAlive));
            if (!settings.get(RESULT)) return;
            String share = result.topDamage() > 0
                    ? String.format(Locale.ROOT, " (%.1f%% of #1)", 100 * result.damage() / result.topDamage()) : "";
            String reaches = result.reached().isEmpty() ? "" : "Reaches: " + String.join(", ", result.reached()) + " · ";
            context.service(Alerts.class).chat("End Stone Protector · #" + result.place() + " · " + format(result.damage())
                    + " damage" + share + " · " + Math.min(100, result.zealots()) + "/100 Zealots · loot weight " + weight(result),
                    reaches + "Fights: " + book.fights() + " · Best: #" + book.bestPlace());
        });
    }

    private Card card() {
        if (stage.active()) return new Card(fight.hp(), fight.maxHp(), fight.damage(), fight.zealots(), null);
        if (last != null && time.instant().isBefore(resultAt.plusSeconds(60))) {
            return new Card(null, 0, last.damage(), last.zealots(), last);
        }
        return null;
    }

    private static String weight(ProtectorFight.Result result) {
        return (result.estimated() ? "~" : "") + result.weight();
    }

    private static String format(double value) {
        return new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(value);
    }

    private static String health(long value) {
        return value >= 1_000_000 ? format(value / 1_000_000.0) + "M" : format(value);
    }

    static Element content(ValueReader values) {
        Card card = values.get(CARD).orElse(null);
        if (card == null) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        if (card.hp != null) rows.add(Ui.row("Health", health(card.hp) + "/" + health(card.max), Tone.DANGER));
        if (card.damage != null) rows.add(Ui.row("Your damage", format(card.damage), Tone.ACCENT));
        rows.add(Ui.row("Zealot kills", Math.min(100, card.zealots) + "/100", Tone.NEUTRAL));
        if (card.result != null) {
            rows.add(Ui.row("Damage place", "#" + card.result.place(), Tone.ACCENT));
            rows.add(Ui.row("Loot weight", weight(card.result), Tone.NEUTRAL));
        }
        return Ui.card("Protector", rows.toArray(Element[]::new));
    }
}
