package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.world.FightBook.Fight;
import io.github.maltenn.skyblockultimate.features.world.FightBook.Phase;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.diana_info", islands = {"hub"})
public final class DianaInfo implements Feature {
    private static final String PREFIX = "world.diana_info.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> LABELS = Setting.toggle(PREFIX + "labels", true);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 32, 8, 64);
    public static final Setting<Boolean> PHASES = Setting.toggle(PREFIX + "phases", true);
    public static final Setting<Boolean> ALERT_PHASE = Setting.toggle(PREFIX + "alert_phase", true).more();
    public static final Setting<Boolean> SHURIKEN = Setting.toggle(PREFIX + "shuriken", false);
    public static final Setting<String> SHURIKEN_KINDS = Setting.text(PREFIX + "shuriken_kinds", "minos_inquisitor,sphinx,manticore,king_minos")
            .onlyIf(SHURIKEN);
    public static final Setting<Long> SHURIKEN_RANGE = Setting.wholeNumber(PREFIX + "shuriken_range", 16, 4, 64).onlyIf(SHURIKEN);
    public static final Setting<Boolean> SHURIKEN_ALERT = Setting.toggle(PREFIX + "shuriken_alert", true).more().onlyIf(SHURIKEN);
    public static final Setting<Long> LOW_PERCENT = Setting.wholeNumber(PREFIX + "low_percent", 0, 0, 99).main();
    public static final Setting<Long> LOW_HEALTH = Setting.wholeNumber(PREFIX + "low_health", 0, 0, 1_000_000_000);
    public static final Setting<Boolean> LOW_ALERT = Setting.toggle(PREFIX + "low_alert", false);
    public static final Setting<Boolean> LOW_TITLE = Setting.toggle(PREFIX + "low_title", false).more().onlyIf(LOW_ALERT);
    public static final Setting<Boolean> FREEZE = Setting.toggle(PREFIX + "freeze", true);
    public static final Setting<String> FREEZE_SKIP = Setting.text(PREFIX + "freeze_skip", "manticore").onlyIf(FREEZE);
    public static final Setting<Boolean> FREEZE_ALERT = Setting.toggle(PREFIX + "freeze_alert", true).more().onlyIf(FREEZE);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<Boolean> LYNX = Setting.toggle(PREFIX + "lynx", true);
    public static final Setting<Boolean> LYNX_PARTICLES = Setting.toggle(PREFIX + "lynx_particles", true).more().onlyIf(LYNX);
    public static final Setting<String> COLOR_HITS = Setting.color(PREFIX + "color_hits", "FF7DCFFF").onlyIf(LABELS);
    public static final Setting<String> COLOR_FROZEN = Setting.color(PREFIX + "color_frozen", "FF89DDFF").onlyIf(LABELS);
    public static final Setting<String> COLOR_WARNING = Setting.color(PREFIX + "color_warning", "FFFF9E64").onlyIf(LABELS);

    static final ValueKey<Boolean> RITUAL = ValueKey.of("mayor.perk.mythological_ritual.active", Boolean.class);
    static final ValueKey<String> NAME = ValueKey.of("diana.info_name", String.class);
    static final ValueKey<String> KIND = ValueKey.of("diana.info_kind", String.class);
    static final ValueKey<Long> HEALTH = ValueKey.of("diana.info_health", Long.class);
    static final ValueKey<Long> MAX_HEALTH = ValueKey.of("diana.info_max_health", Long.class);
    static final ValueKey<Double> PERCENT = ValueKey.of("diana.info_percent", Double.class);
    static final ValueKey<String> PHASE = ValueKey.of("diana.info_phase", String.class);
    static final ValueKey<Long> HITS = ValueKey.of("diana.info_hits", Long.class);
    static final ValueKey<Long> PHASE_NUMBER = ValueKey.of("diana.info_phase_number", Long.class);
    static final ValueKey<Boolean> MARK = ValueKey.of("diana.info_shuriken", Boolean.class);
    static final ValueKey<Long> FROZEN_SECONDS = ValueKey.of("diana.info_frozen_seconds", Long.class);
    static final ValueKey<Long> NEARBY = ValueKey.of("diana.info_nearby", Long.class);
    static final Id START = Id.of("diana.phase_started");
    static final Id END = Id.of("diana.phase_ended");
    static final Id LOW = Id.of("diana.low_health");
    static final Id MISSING = Id.of("diana.no_shuriken");
    static final Id ENDING = Id.of("diana.freeze_ending");

    private record Output<T>(ValueKey<T> key, Values values, ValuePublisher<T> publisher) {
        void set(T next) {
            if (Objects.equals(values.get(key).orElse(null), next)) return;
            if (next == null) publisher.clear();
            else publisher.set(next);
        }
    }

    private <T> Output<T> output(ValueKey<T> key) {
        return new Output<>(key, values, context.own(values.publish(key)));
    }

    private FeatureContext context;
    private DianaHunter hunter;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private Mobs mobs;
    private PlayerPosition position;
    private Subscription demand, timer, widget;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of();
    private Output<String> name, kind, phase;
    private Output<Long> health, max, hits, number, frozen, nearby;
    private Output<Double> percent;
    private Output<Boolean> mark;
    private FightBook book;
    private LynxMark lynx;
    private final FreezeClock freeze = new FreezeClock();
    private Vec3 player;
    private CreatureCatalog catalog;
    private Set<String> extras, skip;
    private record Tag(MythTag.Parsed parsed, CreatureCatalog.Species species) {}
    private final LinkedHashMap<String, Optional<Tag>> cache = new LinkedHashMap<>();

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        position = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        hunter = new DianaHunter(context, this::refresh);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.meaning(0xFF9E64, Tone.WARNING);
        lynx = new LynxMark(context, LYNX, LYNX_PARTICLES);
        name = output(NAME);
        kind = output(KIND);
        phase = output(PHASE);
        health = output(HEALTH);
        max = output(MAX_HEALTH);
        hits = output(HITS);
        number = output(PHASE_NUMBER);
        frozen = output(FROZEN_SECONDS);
        nearby = output(NEARBY);
        percent = output(PERCENT);
        mark = output(MARK);
        context.own(this::stop);
        context.on(MobsUpdated.class, ignored -> scan());
        context.on(ItemUsed.class, this::used);
        context.own(values.observe(SkyblockValues.SERVER, ignored -> {
            stop();
            refresh();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.own(values.observe(RITUAL, ignored -> refresh()));
        for (var setting : List.of(HUD, LABELS, RANGE, PHASES, ALERT_PHASE, SHURIKEN, SHURIKEN_KINDS,
                SHURIKEN_RANGE, SHURIKEN_ALERT, LOW_PERCENT, LOW_HEALTH, LOW_ALERT, LOW_TITLE, FREEZE,
                FREEZE_SKIP, FREEZE_ALERT, SOUND, LYNX, LYNX_PARTICLES, COLOR_HITS, COLOR_FROZEN, COLOR_WARNING, DianaRare.EXTRA_NAMES))
            context.own(settings.onChange(setting, ignored -> {
                if (demand != null) {
                    configure();
                    lynx.start();
                    scan();
                }
            }));
        refresh();
    }

    private void refresh() {
        if (values.get(SkyblockValues.ISLAND).filter("hub"::equals).isEmpty() || !values.get(RITUAL).orElse(true)
                || !hunter.present()) {
            stop();
        } else if (demand == null) {
            configure();
            demand = context.own(mobs.need());
            lynx.start();
        }
    }

    private void configure() {
        Set<String> names = RareKind.extras(settings.get(DianaRare.EXTRA_NAMES));
        if (!names.equals(extras)) {
            extras = names;
            catalog = new CreatureCatalog(names);
            cache.clear();
        }
        skip = RareKind.extras(settings.get(FREEZE_SKIP));
        if (!settings.get(FREEZE)) freeze.reset();
        var options = new FightBook.Options(settings.get(RANGE), settings.get(PHASES), settings.get(LOW_PERCENT),
                settings.get(LOW_HEALTH), settings.get(SHURIKEN) ? RareKind.extras(settings.get(SHURIKEN_KINDS))
                : Set.of(), settings.get(SHURIKEN_RANGE));
        if (book == null) book = new FightBook(options);
        else book.configure(options);
    }

    private void stop() {
        if (demand == null) return;
        demand.close();
        demand = null;
        lynx.stop();
        if (timer != null) timer.close();
        timer = null;
        book.reset();
        freeze.reset();
        cache.clear();
        player = null;
        catalog = null;
        extras = null;
        draw(List.of());
        publish(null, 0, 0);
        updateCard(null);
    }

    private Optional<Tag> classify(String text) {
        if (!catalog.possible(text)) return Optional.empty();
        return MythTag.parse(text).flatMap(parsed -> {
            if (parsed.name() == null) return Optional.of(new Tag(parsed, null));
            var species = catalog.resolve(parsed.name());
            if (parsed.hits() < 0 && !parsed.typeIcon() && !catalog.bundled(species)
                    && RareKind.match(parsed.name(), extras).isEmpty()) return Optional.empty();
            return Optional.of(new Tag(parsed, species));
        });
    }

    private void scan() {
        if (demand == null) return;
        player = mobs.player().orElse(null);
        if (player == null) return;
        var read = new ArrayList<FightBook.Seen>();
        for (NameTag tag : mobs.nameTags()) {
            var cached = cache.get(tag.text());
            if (cached == null) {
                cached = classify(tag.text());
                cache.put(tag.text(), cached);
                if (cache.size() > 512) cache.pollFirstEntry();
            }
            if (cached.isPresent()) {
                Tag t = cached.get();
                read.add(new FightBook.Seen(tag.id(), tag.position(), t.parsed, t.species));
            }
        }
        if (read.isEmpty() && book.fights().isEmpty() && !freeze.busy() && timer == null) return;
        long now = clock.millis();
        for (var change : book.update(read, player, now)) act(change, now);
        render(now);
    }

    private void used(ItemUsed use) {
        if (demand == null || !settings.get(FREEZE) || !"FIRE_FREEZE_STAFF".equals(use.item().id())) return;
        freeze.cast(position.feet().orElseGet(() -> use.eye().add(0, -1.62, 0)), use.atMillis());
        render(clock.millis());
    }

    private void act(FightBook.Change change, long now) {
        Fight f = change.fight();
        switch (change.event()) {
            case PHASE_STARTED -> {
                triggers.fire(START, Map.of("kind", f.kind(), "name", f.name(), "phase", "hits",
                        "hits", f.hits, "number", f.number));
                notice(ALERT_PHASE, f.name() + ": " + f.hits + " " + Plural.of(f.hits, "hit"), false);
            }
            case PHASE_ENDED -> {
                triggers.fire(END, Map.of("kind", f.kind(), "phase", "fight", "seconds", (now - f.started) / 1000));
                notice(ALERT_PHASE, f.name() + " can be hurt again", false);
            }
            case LOW -> {
                triggers.fire(LOW, Map.of("kind", f.kind(), "health", f.health, "max", f.max, "percent", f.percent()));
                String amount = f.max > 0 ? Math.round(f.percent()) + "%" : compact(f.health);
                notice(LOW_ALERT, f.name() + " low on health: " + amount, settings.get(LOW_TITLE));
            }
            case NO_SHURIKEN -> {
                triggers.fire(MISSING, Map.of("kind", f.kind(), "distance", Math.round(f.position.distanceTo(player))));
                notice(SHURIKEN_ALERT, "No shuriken on " + f.name(), false);
            }
            case ENDED -> freeze.forget(f.id);
        }
    }

    private void notice(Setting<Boolean> enabled, String message, boolean title) {
        if (!settings.get(enabled)) return;
        if (title) alerts.asked("ANCESTRAL_SPADE|minecraft:golden_shovel", message, 3);
        else alerts.urgent(message, 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private void render(long now) {
        if (freeze.busy()) {
            freeze.update(book.fights(), skip, now);
            for (int id : freeze.ending(now)) {
                Fight f = book.get(id);
                if (f == null || !f.visible) continue;
                triggers.fire(ENDING, Map.of("kind", f.kind(), "seconds_left", seconds(f, now)));
                notice(FREEZE_ALERT, "Freeze again", false);
            }
        }
        if (freeze.busy() && timer == null) timer = context.scheduler().every(2, () -> render(clock.millis()));
        if (!freeze.busy() && timer != null) {
            timer.close();
            timer = null;
        }
        if (player == null) return;
        var labels = new ArrayList<Shape>();
        long count = 0;
        for (Fight f : book.fights()) {
            if (!book.inRange(f, player)) continue;
            count++;
            if (settings.get(LABELS)) label(labels, f, now);
        }
        draw(labels);
        Fight focus = book.focus(player);
        publish(focus, count, now);
        updateCard(focus == null || !settings.get(HUD) ? null : subject(focus, now));
    }

    private long seconds(Fight f, long now) {
        return (freeze.remaining(f.id, now) + 999) / 1000;
    }

    private void publish(Fight f, long count, long now) {
        name.set(f == null ? null : f.name());
        kind.set(f == null ? null : f.kind());
        phase.set(f == null ? null : f.phase.name().toLowerCase(Locale.ROOT));
        long hp = f == null ? -1 : f.phase == Phase.HITS ? f.lastHealth : f.health;
        health.set(hp < 0 ? null : hp);
        max.set(f == null || f.max <= 0 ? null : f.max);
        percent.set(f == null || f.percent() < 0 ? null : f.percent());
        hits.set(f == null || f.phase != Phase.HITS ? null : f.hits);
        number.set(f == null ? null : f.number);
        mark.set(f == null || f.rare == null ? null : f.shuriken);
        frozen.set(f == null || seconds(f, now) == 0 ? null : seconds(f, now));
        nearby.set(f == null ? null : count);
    }

    private void draw(List<Shape> next) {
        if (drawn.equals(next)) return;
        drawn = List.copyOf(next);
        shapes.set(drawn);
    }

    private void label(List<Shape> labels, Fight f, long now) {
        var parts = new ArrayList<String>(2);
        if (f.phase == Phase.HITS) {
            if (f.number > 1) parts.add("Phase " + f.number);
            parts.add(f.hits + " " + Plural.of(f.hits, "hit"));
        } else if (f.phase == Phase.QUESTION) parts.add("Question");
        String countdown = freeze.label(f.id, now);
        if (parts.size() < 2 && !countdown.isEmpty()) parts.add(countdown);
        if (parts.size() < 2 && f.missing) parts.add("No shuriken");
        if (parts.size() < 2 && f.low) parts.add("Low health");
        if (parts.isEmpty()) return;
        int color = f.phase != Phase.FIGHT ? color(COLOR_HITS)
                : !countdown.isEmpty() ? color(COLOR_FROZEN) : color(COLOR_WARNING);
        labels.add(new Shape.Label(f.position.add(0, .75, 0), String.join(" · ", parts), color, false, false));
    }

    private int color(Setting<String> setting) {
        return ColorCode.of(settings.get(setting), setting);
    }

    // Counts, health and seconds flow through reactive values, including the editor preview.
    private record Subject(long initialHits, String warning, Tone tone) {}
    private Subject subject;
    private static final ValueKey<Boolean> PREVIEW = ValueKey.of("diana.info_preview", Boolean.class);

    private Subject subject(Fight f, long now) {
        long left = seconds(f, now);
        String warning = f.missing ? "No shuriken" : f.low ? "Low health"
                : left > 0 && left <= 5 ? "Freeze again" : "";
        Tone tone = !warning.isEmpty() ? Tone.WARNING : now < f.vulnerableUntil ? Tone.SUCCESS : Tone.ACCENT;
        return new Subject(f.phase == Phase.HITS ? f.initialHits : 0, warning, tone);
    }

    private void updateCard(Subject next) {
        if (Objects.equals(subject, next)) return;
        if (widget != null) widget.close();
        subject = next;
        widget = next == null ? null : context.service(Hud.class).add(HudWidget.builder("world.diana_info").hiddenByDefault()
                .name("Diana mob health").happening(reader -> true).content(this::card)
                .preview(PREVIEW, true).preview(NAME, RareKind.KING.word).preview(PHASE, "hits")
                .preview(HITS, 75L).preview(HEALTH, 42_000_000L).preview(MAX_HEALTH, 100_000_000L)
                .preview(NEARBY, 3L).build());
    }

    private Element card(ValueReader reader) {
        Subject s = reader.get(PREVIEW).orElse(false) ? new Subject(100, "", Tone.ACCENT) : subject;
        String state = reader.get(PHASE).orElse("fight");
        long left = reader.get(HITS).orElse(0L);
        String chip = switch (state) {
            case "hits" -> left + " " + Plural.of(left, "hit");
            case "question" -> "Question";
            default -> reader.get(FROZEN_SECONDS).map(n -> "Frozen " + n + "s").orElse("Fight");
        };
        boolean counter = state.equals("hits");
        String hp = reader.get(HEALTH).map(DianaInfo::compact).orElse("unknown")
                + reader.get(MAX_HEALTH).map(max -> (reader.get(HEALTH).isPresent() ? "/" : " of ") + compact(max)).orElse("");
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Health", counter && reader.get(HEALTH).isPresent() ? "last " + hp : hp, TimeText.plain(s.tone)));
        float share = counter && s.initialHits > 0 ? 1 - (float) left / s.initialHits
                : reader.get(PERCENT).orElse(0.0).floatValue() / 100;
        rows.add(Ui.meter(share, s.tone));
        long others = reader.get(NEARBY).orElse(1L) - 1;
        if (!s.warning.isEmpty()) rows.add(Ui.value(s.warning, Tone.WARNING));
        else if (others > 0) rows.add(Ui.hint("+" + others + " nearby"));
        return Ui.card(Ui.header(reader.get(NAME).orElse(""), Ui.chip(chip, s.tone)), rows);
    }

    private static String compact(long n) {
        return ShortNumber.of(n);
    }
}
