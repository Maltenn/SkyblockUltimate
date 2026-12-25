package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.ArachneFight.State.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.combat.ArachneCountdown.Kind;
import java.time.InstantSource;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Arachne countdown, fight card, target outlines and Keeper tracking in the Spider's Den. Read-only. */
@RegisterFeature(id = "combat.arachne", islands = {"combat_1", "spiders_den"})
public final class Arachne implements Feature {
    public static final Setting<Boolean> HUD = Setting.toggle("combat.arachne.hud", true);
    public static final Setting<Boolean> ALTAR_LABEL = Setting.toggle("combat.arachne.altar_label", true).more();
    public static final Setting<Boolean> PARTICLE_REFINE = Setting.toggle("combat.arachne.particle_refine", true).more();
    public static final Setting<Long> DUST_THRESHOLD = Setting.wholeNumber("combat.arachne.dust_threshold", 20, 1, 200);
    public static final Setting<Boolean> LEARN = Setting.toggle("combat.arachne.learn", true).more();
    public static final Setting<Boolean> RECAP = Setting.toggle("combat.arachne.recap", false);
    public static final Setting<Boolean> PHASE_ALERT = Setting.toggle("combat.arachne.phase_alert", true);
    public static final Setting<Boolean> VENOM_ALERT = Setting.toggle("combat.arachne.venom_alert", false).more();
    public static final Setting<Boolean> COMPACT_VENOM = Setting.toggle("combat.arachne.compact_venom", false).more();
    /** Hide other players' Arachne lines while outside her Sanctuary. */
    public static final Setting<Boolean> QUIET_OUTSIDE = Setting.toggle("combat.arachne.quiet_outside", false);
    public static final Setting<Boolean> KEEPERS = Setting.toggle("combat.arachne.keepers", true);
    public static final Setting<Boolean> OUTLINE_ARACHNE = Setting.toggle("combat.arachne.outline_arachne", true);
    public static final Setting<Boolean> OUTLINE_BROOD = Setting.toggle("combat.arachne.outline_brood", true).more();
    public static final Setting<Boolean> HIDE_BROOD_TAGS = Setting.toggle("combat.arachne.hide_brood_tags", false);
    public static final Setting<Boolean> OUTLINE_KEEPERS = Setting.toggle("combat.arachne.outline_keepers", true).more();
    public static final Setting<String> ARACHNE_COLOR = Setting.color("combat.arachne.arachne_color", "FFFF5555").onlyIf(OUTLINE_ARACHNE);
    public static final Setting<String> BROOD_COLOR = Setting.color("combat.arachne.brood_color", "FFFFAA00").onlyIf(OUTLINE_BROOD);
    public static final Setting<String> KEEPER_COLOR = Setting.color("combat.arachne.keeper_color", "FF5555FF").onlyIf(OUTLINE_KEEPERS);
    public static final Setting<Long> RANGE = Setting.wholeNumber("combat.arachne.range", 48, 8, 96);
    public static final Setting<Boolean> TRACER = Setting.toggle("combat.arachne.tracer", false);
    /** Also show mobs and the altar timer behind walls. */
    public static final Setting<Boolean> THROUGH_WALLS = Setting.toggle("combat.arachne.through_walls", false);

    public static final ValueKey<String> STATE = ValueKey.of("arachne.state", String.class);
    public static final ValueKey<String> KIND = ValueKey.of("arachne.kind", String.class);
    public static final ValueKey<Boolean> RUNIC = ValueKey.of("arachne.runic", Boolean.class);
    public static final ValueKey<Long> COUNTDOWN_SECONDS = ValueKey.of("arachne.countdown_seconds", Long.class);
    public static final ValueKey<Long> COUNTDOWN_MIN_SECONDS = ValueKey.of("arachne.countdown_min_seconds", Long.class);
    public static final ValueKey<Long> HP = ValueKey.of("arachne.hp", Long.class);
    public static final ValueKey<Long> MAX_HP = ValueKey.of("arachne.max_hp", Long.class);
    public static final ValueKey<Long> PERCENT = ValueKey.of("arachne.percent", Long.class);
    public static final ValueKey<Long> BROOD_LEFT = ValueKey.of("arachne.brood_left", Long.class);
    public static final ValueKey<Long> FIGHT_SECONDS = ValueKey.of("arachne.fight_seconds", Long.class);
    public static final ValueKey<Long> DESPAWN_SECONDS = ValueKey.of("arachne.despawn_seconds", Long.class);
    public static final ValueKey<Long> LAST_SECONDS = ValueKey.of("arachne.last_seconds", Long.class);
    public static final ValueKey<Long> BEST_SECONDS = ValueKey.of("arachne.best_seconds", Long.class);
    public static final ValueKey<Long> DAMAGE = ValueKey.of("arachne.damage", Long.class);
    public static final ValueKey<Long> POSITION = ValueKey.of("arachne.position", Long.class);
    public static final ValueKey<Long> VENOM = ValueKey.of("arachne.venom", Long.class);
    public static final ValueKey<Long> KEEPERS_NEAR = ValueKey.of("arachne.keepers_near", Long.class);
    public static final ValueKey<Long> KEEPER_DISTANCE = ValueKey.of("arachne.keeper_distance", Long.class);
    public static final ValueKey<Long> KEEPER_KILLS = ValueKey.of("arachne.keeper_kills", Long.class);

    private static final String DUST = "minecraft:dust";
    private final List<Runnable> publishers = new ArrayList<>();
    private Settings settings;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource time;
    private Mobs mobs;
    private Particles particles;
    private Subscription watch;
    private Subscription filter;
    private Subscription quiet;
    private ArachneChatter chatter;
    private String self = "";
    private NameTagText.Handle broodTags;
    private Map<Integer, String> hidden = Map.of();
    private WorldShapes.Handle targets;
    private WorldShapes.Handle altar;
    private ArachneBook book;
    private ArachneCountdown timer = new ArachneCountdown();
    private ArachneCountdown.Range range;
    private ArachneFight fight = new ArachneFight();
    private boolean newBest;
    private boolean recapDue;
    private Long best;
    private Tracker tracker;
    private long keepers;
    private Long distance;
    private long now;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        particles = context.service(Particles.class);
        var shapes = context.service(WorldShapes.class);
        targets = context.own(shapes.add(List.of()));
        altar = context.own(shapes.add(List.of()));
        tracker = context.service(Trackers.class).tracker(Id.of("arachne"));
        book = new ArachneBook(new ArachneBook.Store() {
            public Optional<String> label(String key) { return tracker.label(key); }
            public void setLabel(String key, String value) { tracker.setLabel(key, value); }
        });
        bind(context);
        for (var key : List.of(SkyblockValues.SERVER, SkyblockValues.ISLAND)) {
            context.own(values.observe(key, ignored -> reset()));
        }
        WarpMemory.onProfile(context, this::update, this::reset);
        context.own(values.observe(SkyblockValues.AREA, ignored -> update()));
        context.own(settings.onChange(COMPACT_VENOM, enabled -> compact(context, enabled)));
        compact(context, settings.get(COMPACT_VENOM));
        chatter = new ArachneChatter(() -> values.get(SkyblockValues.AREA).orElse(""), () -> self, time);
        context.own(settings.onChange(QUIET_OUTSIDE, enabled -> quiet(context, enabled)));
        quiet(context, settings.get(QUIET_OUTSIDE));
        context.own(settings.onChange(HIDE_BROOD_TAGS, ignored -> refreshBroodTags(context)));
        context.own(this::showBroodTags);
        context.own(() -> {
            if (quiet != null) quiet.close();
            if (filter != null) filter.close();
            stopWatching();
        });
        for (var toggle : List.of(HUD, KEEPERS, ALTAR_LABEL, PARTICLE_REFINE, THROUGH_WALLS)) {
            context.own(settings.onChange(toggle, ignored -> {
                if (toggle == THROUGH_WALLS) targets.set(List.of());
                update();
            }));
        }
        context.on(MobsUpdated.class, event -> {
            if (!event.self().isBlank()) self = event.self();
            scan(event.mobs());
            if (fight.running() && settings.get(HIDE_BROOD_TAGS)) refreshBroodTags(context);
        });
        context.on(KillCredited.class, kill -> death(kill.death()));
        context.on(ParticleSeen.class, event -> {
            if (watch == null || !DUST.equals(event.type())) return;
            timer.particle(event.position(), event.atMillis());
            if (!timer.refining()) update();
        });
        listen(context, AreaBosses.CALLING, m -> {
            if (AreaBosses.awakens(m)) summon(Kind.CALLING);
        });
        listen(context, AreaBosses.CRYSTAL, m -> summon(Kind.CRYSTAL));
        listen(context, ArachnePatterns.AWAKENING, m -> {
            if (!fight.running() && range == null) summon(Kind.UNKNOWN);
        });
        listen(context, ArachnePatterns.START, m -> arrive(m.group("calling") != null ? Kind.CALLING : Kind.CRYSTAL));
        listen(context, AreaBosses.BOSS, m -> {
            // Dispatch order is unspecified. Leave the more specific lines to their own readers.
            if (!ArachnePatterns.START.compiled().matcher(m.text()).matches()
                    && !ArachnePatterns.outsideFight(m.text())
                    && !ArachnePatterns.BORED.compiled().matcher(m.text()).matches()) arrive(Kind.UNKNOWN);
        });
        listen(context, AreaBosses.DEAD, m -> down());
        listen(context, EndFightPatterns.YOUR_DAMAGE, this::damage);
        listen(context, ArachnePatterns.BORED, m -> {
            if (!fight.running()) return;
            fight.bored(time.millis());
            update();
            fire("bored", Map.of("kind", kind()));
        });
        listen(context, ArachnePatterns.VENOM, m -> {
            fight.venom(time.millis());
            update();
            fire("venom", Map.of("source", m.group("source"), "damage", m.group("damage")));
            if (settings.get(VENOM_ALERT)) alerts.title("Venom!", 1.5);
        });
        context.scheduler().every(20, this::update);
        update();
    }

    private void listen(FeatureContext context, TextPattern pattern, Consumer<TextMatch> handler) {
        context.own(context.service(ChatPatterns.class).on(context.featureId(), pattern, handler));
    }

    private void compact(FeatureContext context, boolean enabled) {
        if (filter != null) filter.close();
        filter = enabled ? context.service(ChatFilter.class).add(context.featureId(), line -> {
            if (!line.contains("Venom Shot")) return ChatFilter.Decision.KEEP;
            var match = ArachnePatterns.VENOM.compiled().matcher(line);
            if (!match.matches()) return ChatFilter.Decision.KEEP;
            String source = match.group("source").replace("Arachne's ", "");
            return ChatFilter.Decision.styled(List.of(new ChatFilter.Span("Venom", 0x55ff55, true),
                    new ChatFilter.Span(" · " + source + " · ", 0xaaaaaa, false),
                    new ChatFilter.Span(match.group("damage"), 0xff5555, false)), line);
        }) : null;
    }

    private void quiet(FeatureContext context, boolean enabled) {
        if (quiet != null) quiet.close();
        chatter.forget();
        quiet = enabled ? context.service(ChatFilter.class).add(context.featureId(), chatter) : null;
    }

    private void fire(String event, Map<String, Object> fields) {
        triggers.fire(Id.of("arachne." + event), fields);
    }

    private String kind() { return fight.kind.name().toLowerCase(Locale.ROOT); }

    private void stopWatching() {
        if (watch != null) watch.close();
        watch = null;
    }

    private void reset() {
        if (chatter != null) chatter.forget();
        timer = new ArachneCountdown();
        fight = new ArachneFight();
        recapDue = false;
        newBest = false;
        keepers = 0;
        distance = null;
        targets.set(List.of());
        update();
    }

    private void summon(Kind kind) {
        recap();
        fight = new ArachneFight();
        fight.summon(kind);
        newBest = false;
        timer = new ArachneCountdown();
        if (settings.get(LEARN)) {
            for (Kind type : List.of(Kind.CALLING, Kind.CRYSTAL_SHORT, Kind.CRYSTAL_LONG)) {
                timer.learned(type, book.samples(type));
            }
        }
        timer.threshold(settings.get(DUST_THRESHOLD));
        timer.placed(kind, time.millis());
        update();
        fire("summoning", Map.of("kind", kind(), "seconds", range.maxSeconds(), "exact", timer.exact()));
    }

    private void arrive(Kind kind) {
        if (fight.running()) {
            // A body can reach the reader before the corresponding chat packet.
            // Upgrade a provisional clock only on explicit arrival speech.
            if (!fight.startKnown && kind != Kind.UNKNOWN) {
                long at = time.millis();
                if (settings.get(LEARN)) timer.arrived(at).ifPresent(book::record);
                timer.clear();
                fight.confirm(kind, at);
                update();
            }
            return;
        }
        // Speech that is not known as her arrival does not end a running countdown.
        if (kind == Kind.UNKNOWN && fight.state == SUMMONING && range != null) return;
        boolean summoned = fight.state == SUMMONING;
        if (!summoned) {
            if (kind == Kind.UNKNOWN && fight.state != IDLE) return;
            recap();
            fight = new ArachneFight();
            newBest = false;
        }
        long at = time.millis();
        if (settings.get(LEARN)) timer.arrived(at).ifPresent(book::record);
        timer.clear();
        fight.start(kind, at);
        // She talks through the whole fight. Without a summon before it, any other line may come minutes in.
        if (!summoned && kind == Kind.UNKNOWN) fight.startKnown = false;
        started();
    }

    private void started() {
        update();
        fire("started", Map.of("kind", kind(), "runic", fight.runic));
    }

    private void down() {
        if (!fight.running()) return;
        fight.down(time.millis());
        newBest = book.save(fight.result);
        recapDue = settings.get(RECAP);
        update();
        fire("down", Map.of("kind", kind(), "seconds", fight.result.millis() / 1000,
                "best", best == null ? 0L : best, "new_best", newBest, "start_known", fight.startKnown));
    }

    private void damage(TextMatch match) {
        long amount = Math.round(Double.parseDouble(match.group("damage").replace(",", "")));
        if (fight.damage(amount, (int) match.number("position"), time.millis())) {
            update();
            recap();
        }
    }

    private void recap() {
        if (!recapDue) return;
        recapDue = false;
        if (!settings.get(RECAP)) return;
        var result = fight.result;
        String record = newBest ? " · new best!" : best == null ? "" : " · best " + clock(best);
        String damage = result.damage() == null ? "" : " · #" + result.position() + " · "
                + grouped(result.damage()) + " damage";
        alerts.chat("Arachne (" + title(kind(), fight.runic) + ") " + duration(result.millis() / 1000,
                result.startKnown()) + record + damage);
    }

    private void death(MobDied event) {
        if (ArachnePatterns.FAMILY.compiled().matcher(event.name()).matches()
                && event.name().endsWith("Keeper")) {
            tracker.add("keeper_kills", 1);
            update();
            fire("keeper_killed", Map.of());
        }
    }

    private void scan(List<Mob> nearby) {
        Vec3 player = mobs.player().orElse(null);
        if (player == null) {
            targets.set(List.of());
            keepers = 0;
            distance = null;
            update();
            return;
        }
        boolean hadKeepers = keepers > 0;
        long radius = settings.get(RANGE);
        boolean walls = settings.get(THROUGH_WALLS);
        List<Shape> shapes = new ArrayList<>();
        Mob boss = null;
        int brood = 0;
        keepers = 0;
        distance = null;
        for (Mob mob : nearby) {
            if (!mob.name().startsWith("Arachne")) continue;
            double blocks = player.distanceTo(mob.position());
            if (blocks > radius) continue;
            var match = ArachnePatterns.FAMILY.compiled().matcher(mob.name());
            if (!match.matches()) continue;
            Setting<Boolean> outline;
            Setting<String> color;
            switch (match.group("kind")) {
                case "Arachne" -> {
                    if (boss == null) boss = mob;
                    outline = OUTLINE_ARACHNE;
                    color = ARACHNE_COLOR;
                }
                case "Arachne's Brood" -> {
                    brood++;
                    outline = OUTLINE_BROOD;
                    color = BROOD_COLOR;
                }
                default -> {
                    if (keepers++ == 0) distance = Math.round(blocks);
                    outline = OUTLINE_KEEPERS;
                    color = KEEPER_COLOR;
                }
            }
            if (mob.box().isEmpty() || shapes.size() >= 30) continue;
            Box box = mob.box().get();
            int argb = ColorCode.of(settings.get(color), color);
            if (settings.get(outline)) shapes.add(new Shape.Outline(box, argb, false, walls));
            if (boss == mob && shapes.size() < 30 && settings.get(TRACER)) {
                shapes.add(new Shape.Line(player, box.center(), argb, walls));
            }
        }
        targets.set(shapes);
        if (fight.state == IDLE && boss == null && !hadKeepers && keepers == 0) return;
        boolean running = fight.running();
        var edges = fight.sighting(boss, brood, time.millis());
        if (!running && fight.running()) started();
        else update();
        for (int threshold : edges.thresholds()) {
            fire("brood", Map.of("threshold", (long) threshold));
            if (settings.get(PHASE_ALERT)) {
                alerts.title("Brood!", 1.5);
                alerts.sound(Alerts.Sound.WARNING);
            }
        }
        if (edges.returned()) {
            fire("returned", Map.of());
            if (settings.get(PHASE_ALERT)) alerts.line("Arachne returns", 3);
        }
    }

    private void showBroodTags() {
        if (broodTags != null) broodTags.close();
        broodTags = null;
        hidden = Map.of();
    }

    private void refreshBroodTags(FeatureContext context) {
        if (!fight.running() || !settings.get(HIDE_BROOD_TAGS) || fight.brood < 2 || mobs.player().isEmpty()) {
            showBroodTags();
            return;
        }
        var next = BroodTags.hidden(mobs.nearby(), mobs.nameTags(), mobs.player().get(), settings.get(RANGE));
        if (hidden.equals(next)) return;
        hidden = next;
        if (hidden.isEmpty()) showBroodTags();
        else if (broodTags != null) broodTags.refresh();
        else broodTags = context.service(NameTagText.class).add(context.featureId(), tag ->
                tag.plain().equals(hidden.get(tag.entityId())) ? BroodTags.HIDE : Optional.empty());
    }

    private void update() {
        now = time.millis();
        range = fight.state == SUMMONING ? timer.remaining(now).orElse(null) : null;
        if (range != null && timer.refining() && settings.get(PARTICLE_REFINE)) {
            if (watch == null) watch = particles.watch(Set.of(DUST));
        } else {
            stopWatching();
        }
        if (fight.state == SUMMONING && range == null) fight = new ArachneFight();
        // The despawn line is unverified: without it, drop a fight well past the ten-minute limit.
        if (fight.running() && fight.seconds(now) >= 660) fight = new ArachneFight();
        if (fight.state == DOWN || fight.state == BORED) {
            if (now - fight.ended >= 15000) recap();
            if (now - fight.ended >= 30000) {
                fight = new ArachneFight();
                newBest = false;
            }
        }
        if (!fight.running() && broodTags != null) showBroodTags();
        best = fight.kind == Kind.UNKNOWN ? null : seconds(book.best(fight.kind, fight.runic));
        publishers.forEach(Runnable::run);
        if (range != null && settings.get(ALTAR_LABEL) && (area("Arachne's Sanctuary")
                || mobs.player().filter(p -> p.distanceTo(ArachneCountdown.ALTAR) <= 64).isPresent())) {
            altar.set(List.of(new Shape.Label(ArachneCountdown.ALTAR,
                    "Arachne " + countdown(range.minSeconds(), range.maxSeconds(), timer.exact()),
                    0xffffffff, settings.get(THROUGH_WALLS), false)));
        } else altar.set(List.of());
    }

    private boolean area(String name) { return name.equals(values.get(SkyblockValues.AREA).orElse("")); }
    private static Long seconds(Long millis) { return millis == null ? null : millis / 1000; }

    private <T> void bind(FeatureContext context, ValueKey<T> key, Supplier<T> read) {
        var publisher = context.own(values.publish(key));
        publishers.add(() -> {
            T value = read.get();
            if (value == null) publisher.clear();
            else publisher.set(value);
        });
    }

    private record Display(boolean known, boolean exact, boolean record, boolean keepers) {}
    private static final ValueKey<Display> DISPLAY = ValueKey.of("combat.arachne.display", Display.class);

    private void bind(FeatureContext context) {
        bind(context, STATE, () -> fight.state == IDLE ? null : fight.state.name().toLowerCase(Locale.ROOT));
        bind(context, KIND, () -> fight.kind == Kind.UNKNOWN ? null : kind());
        bind(context, RUNIC, () -> fight.state == IDLE ? null : fight.runic);
        bind(context, COUNTDOWN_SECONDS, () -> range == null ? null : range.maxSeconds());
        bind(context, COUNTDOWN_MIN_SECONDS, () -> range == null ? null : range.minSeconds());
        bind(context, HP, () -> fight.running() ? fight.hp : null);
        bind(context, MAX_HP, () -> fight.running() ? fight.maxHp : null);
        bind(context, PERCENT, () -> fight.running() && fight.hp != null
                ? Math.round(100.0 * fight.hp / fight.maxHp) : null);
        bind(context, BROOD_LEFT, () -> fight.running() ? fight.brood : null);
        bind(context, FIGHT_SECONDS, () -> fight.running() ? fight.seconds(now) : null);
        bind(context, DESPAWN_SECONDS, () -> fight.running() ? fight.despawn(now) : null);
        bind(context, LAST_SECONDS, () -> fight.result == null ? null : fight.result.millis() / 1000);
        bind(context, BEST_SECONDS, () -> best);
        bind(context, DAMAGE, () -> fight.result == null ? null : fight.result.damage());
        bind(context, POSITION, () -> fight.result == null || fight.result.position() == null
                ? null : fight.result.position().longValue());
        bind(context, VENOM, () -> fight.running() ? fight.venom : null);
        bind(context, KEEPERS_NEAR, () -> keepers);
        bind(context, KEEPER_DISTANCE, () -> distance);
        bind(context, KEEPER_KILLS, () -> (long) tracker.session("keeper_kills"));
        bind(context, DISPLAY, () -> {
            boolean near = settings.get(KEEPERS) && (keepers > 0 || area("Arachne's Burrow"));
            return settings.get(HUD) && (near || fight.state != IDLE)
                    ? new Display(fight.startKnown, timer.exact(), newBest, near) : null;
        });
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.arachne").takesTurns("combat.area_bosses", 30)
                .name("hud.combat.arachne")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, -8, 8, 1f))
                .content(Arachne::content).activity(DISPLAY)
                .preview(DISPLAY, new Display(true, false, false, false))
                .preview(STATE, "alive").preview(KIND, "crystal").preview(HP, 62000L)
                .preview(MAX_HP, 100000L).preview(FIGHT_SECONDS, 83L).preview(DESPAWN_SECONDS, 517L).build()));
    }

    private static String clock(long seconds) {
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    private static String duration(long seconds, boolean known) { return clock(seconds) + (known ? "" : "+"); }
    private static String grouped(long damage) { return String.format(Locale.US, "%,d", damage); }
    private static String countdown(long low, long high, boolean exact) {
        return low == high ? (exact ? "" : "~") + clock(high) : clock(low) + "–" + clock(high);
    }

    private static String title(String kind, boolean runic) {
        return (runic ? "Runic " : "") + Character.toUpperCase(kind.charAt(0)) + kind.substring(1);
    }

    static Element content(ValueReader v) {
        Display show = v.get(DISPLAY).orElse(null);
        if (show == null) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        var header = v.get(KIND).map(kind -> Ui.header("Arachne",
                Ui.chip(title(kind, v.get(RUNIC).orElse(false)), Tone.ACCENT))).orElseGet(() -> Ui.header("Arachne"));
        switch (v.get(STATE).orElse("")) {
            case "summoning" -> rows.add(Ui.row("Arrives in", countdown(v.get(COUNTDOWN_MIN_SECONDS).orElse(0L),
                    v.get(COUNTDOWN_SECONDS).orElse(0L), show.exact), Tone.WARNING));
            case "brood", "alive" -> {
                if (v.get(STATE).orElseThrow().equals("brood")) {
                    rows.add(Ui.row("Brood", v.get(BROOD_LEFT).orElse(0L) + " left"));
                } else if (v.get(HP).isPresent() && v.get(MAX_HP).isPresent()) {
                    long hp = v.get(HP).orElseThrow();
                    long max = v.get(MAX_HP).orElseThrow();
                    float ratio = (float) hp / max;
                    Tone tone = ratio > .5f ? Tone.SUCCESS : ratio < .2f ? Tone.DANGER : Tone.WARNING;
                    rows.add(Ui.row("Health", CompactNumber.format(hp, 3) + "/" + CompactNumber.format(max, 3), tone));
                    rows.add(Ui.meter(Math.min(1, ratio), tone));
                    rows.add(Ui.row("Next", ratio > .5f ? "Brood at 50% HP" : ratio > .2f ? "Brood at 20% HP" : "Last phase"));
                }
                rows.add(Ui.row("Fight time", duration(v.get(FIGHT_SECONDS).orElse(0L), show.known)));
                long left = v.get(DESPAWN_SECONDS).orElse(600L);
                rows.add(Ui.row("Despawns in", clock(left), left < 60 ? Tone.WARNING : Tone.NEUTRAL));
                v.get(VENOM).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("Venom", n + (n == 1 ? " hit" : " hits"))));
            }
            case "down" -> {
                rows.add(Ui.row("Killed in", duration(v.get(LAST_SECONDS).orElse(0L), show.known), Tone.SUCCESS));
                if (show.record) rows.add(Ui.chip("best", Tone.SUCCESS));
                v.get(BEST_SECONDS).ifPresent(n -> rows.add(Ui.row("Best time", clock(n))));
                v.get(DAMAGE).ifPresent(n -> rows.add(Ui.row("Damage", grouped(n) + " · #" + v.get(POSITION).orElse(0L))));
            }
            case "bored" -> rows.add(Ui.row("Despawned", "", Tone.NEUTRAL));
            default -> { }
        }
        if (show.keepers) {
            rows.add(Ui.row("Keepers", v.get(KEEPERS_NEAR).orElse(0L) + " near"
                    + v.get(KEEPER_DISTANCE).map(d -> " · " + d + " m").orElse("")));
            v.get(KEEPER_KILLS).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("Keeper kills", n.toString())));
        }
        return Ui.card(header, rows);
    }
}
