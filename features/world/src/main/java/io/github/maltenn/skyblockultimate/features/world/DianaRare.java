package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Encounter;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Outcome;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Owner;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Transition;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@RegisterFeature(id = "world.diana_rare", islands = {"hub"})
public final class DianaRare implements Feature {
    private static final String PREFIX = "world.diana_rare.";
    public static final Setting<Boolean> ALERT_OWN = Setting.toggle(PREFIX + "alert_own", true);
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Boolean> ALERT_OTHER = Setting.toggle(PREFIX + "alert_other", true);
    public static final Setting<Boolean> SOUND_OTHER = Setting.toggle(PREFIX + "sound_other", false);
    public static final Setting<Boolean> ALERT_END = Setting.toggle(PREFIX + "alert_end", false);
    public static final Setting<Boolean> OUTLINE = Setting.toggle(PREFIX + "outline", true);
    public static final Setting<Boolean> LABELS = Setting.toggle(PREFIX + "labels", true);
    public static final Setting<Boolean> OTHERS = Setting.toggle(PREFIX + "others", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 32, 8, 64);
    public static final Setting<String> EXTRA_NAMES = Setting.text(PREFIX + "extra_names", "");
    public static final Setting<String> COLOR_OWN = Setting.text(PREFIX + "color_own", "");
    public static final Setting<String> COLOR_MAYBE = Setting.text(PREFIX + "color_maybe", "");
    public static final Setting<String> COLOR_OTHER = Setting.text(PREFIX + "color_other", "");

    private static final ValueKey<Boolean> RITUAL = ValueKey.of("mayor.perk.mythological_ritual.active", Boolean.class);
    static final ValueKey<String> KIND = ValueKey.of("diana.rare_kind", String.class);
    static final ValueKey<String> OWNER = ValueKey.of("diana.rare_owner", String.class);
    static final ValueKey<Long> HEALTH = ValueKey.of("diana.rare_health", Long.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("diana.rare_distance", Long.class);
    static final ValueKey<Long> OWN = ValueKey.of("diana.rare_own_session", Long.class);
    static final ValueKey<Long> KILLS = ValueKey.of("diana.rare_kills_session", Long.class);
    static final Id DUG = Id.of("diana.rare_dug");
    static final Id SEEN = Id.of("diana.rare_seen");
    static final Id DECIDED = Id.of("diana.rare_owner");
    static final Id ENDED = Id.of("diana.rare_ended");

    private record Cached(String name, RareKind kind) {}
    private final Map<Integer, Cached> names = new HashMap<>();
    private final RareBook book = new RareBook(m -> names.get(m.id()).kind);
    private final Set<Integer> alerted = new HashSet<>();
    private final List<Mob> visible = new ArrayList<>();
    private Set<String> extras = Set.of();
    private FeatureContext context;
    private Settings settings;
    private Values values;
    private Mobs mobs;
    private PlayerPosition position;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private Subscription demand, chat, timer, widget;
    private WorldShapes.Handle shapes;
    private record Mark(RareKind kind, Owner owner, Box box, Vec3 label, long hp, long max, int colour) {}
    private final List<Mark> marks = new ArrayList<>();
    private List<Mark> drawn = List.of();
    private Vec3 player;
    private ValuePublisher<Long> health, distance, own, kills;
    private ValuePublisher<String> kind, owner;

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
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        kind = context.own(values.publish(KIND));
        owner = context.own(values.publish(OWNER));
        health = context.own(values.publish(HEALTH));
        distance = context.own(values.publish(DISTANCE));
        own = context.own(values.publish(OWN));
        kills = context.own(values.publish(KILLS));
        context.own(this::stop);
        context.on(MobsUpdated.class, update -> {
            if (demand != null) mobs.player().ifPresent(p -> scan(update.mobs(), p));
        });
        context.on(MobDied.class, death -> {
            if (demand != null && book.get(death.id()) != null) {
                long now = clock.millis();
                act(book.died(death.id(), now), now);
                refresh();
            }
        });
        context.own(values.observe(SkyblockValues.SERVER, ignored -> {
            stop();
            refresh();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.own(values.observe(RITUAL, ignored -> refresh()));
        for (var setting : List.of(ALERT_OWN, TITLE, SOUND, ALERT_OTHER, SOUND_OTHER, ALERT_END,
                OUTLINE, LABELS, OTHERS, RANGE, HUD, COLOR_OWN, COLOR_MAYBE, COLOR_OTHER))
            context.own(settings.onChange(setting, ignored -> refresh()));
        extras = RareKind.extras(settings.get(EXTRA_NAMES));
        context.own(settings.onChange(EXTRA_NAMES, ignored -> {
            extras = RareKind.extras(settings.get(EXTRA_NAMES));
            if (demand == null) return;
            names.replaceAll((id, cached) ->
                    new Cached(cached.name, RareKind.match(cached.name, extras).orElse(null)));
            long now = clock.millis();
            act(book.removeExtras(id -> names.get(id).kind == null, now), now);
            mobs.player().ifPresent(p -> scan(mobs.nearby(), p));
        }));
        refresh();
    }

    private boolean active() {
        return values.get(SkyblockValues.ISLAND).filter("hub"::equals).isPresent()
                && values.get(RITUAL).orElse(true);
    }

    private void stop() {
        if (demand == null) return;
        demand.close();
        chat.close();
        if (timer != null) timer.close();
        demand = chat = timer = null;
        long now = clock.millis();
        act(book.reset(now), now);
        names.clear();
        marks.clear();
        visible.clear();
        alerted.clear();
        player = null;
        updateCard(null);
        draw(List.of());
        publish(null);
    }

    private void scan(List<Mob> read, Vec3 feet) {
        player = feet;
        visible.clear();
        for (Mob mob : read) {
            Cached cached = names.get(mob.id());
            if (cached == null || !cached.name.equals(mob.name())) {
                cached = new Cached(mob.name(), RareKind.match(mob.name(), extras).orElse(null));
                names.put(mob.id(), cached);
            }
            if (cached.kind != null) visible.add(mob);
        }
        long now = clock.millis();
        var changes = book.seen(visible, player, now);
        if (changes.isEmpty() && visible.isEmpty() && !book.busy() && subject == null && drawn.isEmpty()) return;
        act(changes, now);
        refresh();
    }

    private void dug(RareKind type) {
        book.dug(type, position.feet().orElse(player), clock.millis());
        if (settings.get(ALERT_OWN)) {
            if (settings.get(TITLE)) alerts.notice("minecraft:golden_shovel", type.word + "!", 2.5);
            else alerts.line(type.word + "!", 3);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.RARE);
        }
        triggers.fire(DUG, Map.of("kind", type.value));
        refresh();
    }

    private void tick() {
        long now = clock.millis();
        if (player != null) player = position.feet().orElse(player);
        act(book.tick(player, now), now);
        refresh();
    }

    private void act(List<Transition> changes, long now) {
        for (Transition change : changes) {
            Encounter e = change.encounter();
            var fields = new HashMap<String, Object>();
            fields.put("kind", e.kind().value);
            fields.put("owner", e.owner().name().toLowerCase(Locale.ROOT));
            switch (change.change()) {
                case SEEN -> {
                    fields.put("distance", Math.round(e.lastPosition().distanceTo(player)));
                    e.health().ifPresent(h -> fields.put("health", h));
                    triggers.fire(SEEN, fields);
                }
                case OWNER -> triggers.fire(DECIDED, fields);
                case ENDED -> {
                    fields.put("outcome", e.outcome().name().toLowerCase(Locale.ROOT));
                    fields.put("seconds", (now - e.firstSeen()) / 1000);
                    triggers.fire(ENDED, fields);
                    if (settings.get(ALERT_END) && e.owner() != Owner.OTHER && e.outcome() != Outcome.RESET) {
                        String word = e.kind() == RareKind.INQUISITOR ? "Inquisitor" : e.kind().word;
                        alerts.line(word + (e.outcome() == Outcome.KILLED ? " killed" : " gone"), 2);
                    }
                }
            }
        }
    }

    private void refresh() {
        if (!active()) {
            stop();
            return;
        }
        if (demand == null) {
            demand = mobs.need();
            chat = context.service(ChatPatterns.class).on(context.featureId(), RarePatterns.DUG,
                    match -> RareKind.match(match.group("name"), extras).ifPresent(this::dug));
        }
        if (book.busy() && timer == null) timer = context.scheduler().every(10, this::tick);
        if (!book.busy() && timer != null) {
            timer.close();
            timer = null;
        }
        Encounter nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (Encounter e : book.encounters()) {
            if (!shown(e)) continue;
            double blocks = e.lastPosition().distanceTo(player);
            if (blocks < best) {
                nearest = e;
                best = blocks;
            }
        }
        publish(nearest);
        updateCard(settings.get(HUD) ? subject(nearest) : null);
        if (visible.isEmpty()) {
            draw(List.of());
            return;
        }
        marks.clear();
        for (Mob mob : visible) {
            Encounter e = book.get(mob.id());
            if (e == null || mob.position().distanceTo(player) > settings.get(RANGE)) continue;
            if (e.owner() == Owner.OTHER && settings.get(ALERT_OTHER) && alerted.add(mob.id())) {
                alerts.line(e.kind().word + " nearby", 2);
                if (settings.get(SOUND_OTHER)) alerts.sound(Alerts.Sound.PING);
            }
            if (shown(e)) mark(e, mob);
        }
        draw(marks);
    }

    private boolean shown(Encounter e) {
        return e.owner() != Owner.OTHER || settings.get(OTHERS);
    }

    private <T> void set(ValueKey<T> key, ValuePublisher<T> publisher, T value) {
        if (Objects.equals(values.get(key).orElse(null), value)) return;
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private void publish(Encounter e) {
        set(KIND, kind, e == null ? null : e.kind().value);
        set(OWNER, owner, e == null ? null : e.owner().name().toLowerCase(Locale.ROOT));
        set(HEALTH, health, e == null || e.health().isEmpty() ? null : e.health().getAsLong());
        set(DISTANCE, distance, e == null ? null : Math.round(e.lastPosition().distanceTo(player)));
        set(OWN, own, demand == null ? null : book.ownSpawns());
        set(KILLS, kills, demand == null ? null : book.kills());
    }

    private void draw(List<Mark> next) {
        if (drawn.equals(next)) return;
        drawn = List.copyOf(next);
        var output = new ArrayList<Shape>();
        for (Mark mark : next) {
            if (mark.box != null)
                output.add(new Shape.Outline(mark.box.grow(.05), mark.colour, false, false));
            if (mark.label == null) continue;
            String text = mark.kind.word + switch (mark.owner) {
                case OWN -> "";
                case MAYBE -> " · yours?";
                case OTHER -> " · nearby";
            };
            if (mark.hp >= 0) text += " · " + hp(mark.hp, mark.max);
            output.add(new Shape.Label(mark.label, text, mark.colour, false, false));
        }
        shapes.set(List.copyOf(output));
    }

    private void mark(Encounter e, Mob mob) {
        Box box = settings.get(OUTLINE) ? mob.box().orElse(null) : null;
        boolean label = settings.get(LABELS);
        if (box == null && !label) return;
        int colour = switch (e.owner()) {
            case OWN -> colour(COLOR_OWN, 0xFF7AA2F7);
            case MAYBE -> colour(COLOR_MAYBE, 0xFFBB9AF7);
            case OTHER -> colour(COLOR_OTHER, 0xFFE0AF68);
        };
        Vec3 feet = mob.position();
        double top = mob.box().isPresent() ? mob.box().get().max().y() : feet.y();
        marks.add(new Mark(e.kind(), e.owner(), box, label ? new Vec3(feet.x(), top + .6, feet.z()) : null,
                label ? e.health().orElse(-1) : -1, label ? e.maxHealth().orElse(-1) : -1, colour));
    }

    private int colour(Setting<String> setting, int fallback) {
        String hex = settings.get(setting).strip();
        if ((hex.length() != 6 && hex.length() != 8) || hex.startsWith("+")) return fallback;
        try {
            return Integer.parseUnsignedInt(hex, 16) | (hex.length() == 6 ? 0xFF000000 : 0);
        } catch (NumberFormatException invalid) {
            return fallback;
        }
    }

    private static String hp(long current, long max) {
        return compact(current) + (max < 0 ? "" : "/" + compact(max));
    }

    private static String compact(long number) {
        if (number < 1000) return Long.toString(number);
        long unit = number >= 1_000_000_000 ? 1_000_000_000 : number >= 1_000_000 ? 1_000_000 : 1000;
        long tenths = Math.round(number * 10.0 / unit);
        String suffix = unit == 1000 ? "k" : unit == 1_000_000 ? "M" : "B";
        return tenths / 10 + (tenths % 10 == 0 ? "" : "." + tenths % 10) + suffix;
    }

    // Only structural changes replace the widget. Health, distance and totals are reactive values.
    private record Subject(RareKind kind, Owner owner, long max, Outcome outcome) {}
    private Subject subject;

    private Subject subject(Encounter open) {
        if (open != null) return new Subject(open.kind(), open.owner(), open.maxHealth().orElse(-1), null);
        if (book.pending() != null) return new Subject(book.pending(), Owner.OWN, -1, null);
        for (var result : book.recent().reversed()) {
            Encounter e = result.encounter();
            if (shown(e) && clock.millis() - result.ended() < 10_000)
                return new Subject(e.kind(), e.owner(), -1, e.outcome());
        }
        return null;
    }

    private static final ValueKey<Boolean> PREVIEW = ValueKey.of("diana.rare_preview", Boolean.class);

    private void updateCard(Subject next) {
        if (Objects.equals(subject, next)) return;
        if (widget != null) widget.close();
        subject = next;
        widget = next == null ? null : context.service(Hud.class).add(HudWidget.builder("world.diana_rare")
                .name("Rare mob").happening(reader -> true).content(this::card)
                .preview(PREVIEW, true).preview(HEALTH, 12_400_000L).preview(DISTANCE, 8L)
                .preview(OWN, 2L).preview(KILLS, 1L).build());
    }

    private Element card(ValueReader reader) {
        Subject s = reader.get(PREVIEW).orElse(false)
                ? new Subject(RareKind.INQUISITOR, Owner.OWN, 40_000_000, null) : subject;
        Tone tone = s.owner != Owner.OWN ? Tone.ACCENT : s.outcome == Outcome.KILLED ? Tone.SUCCESS
                : s.outcome == null ? Tone.WARNING : Tone.ACCENT;
        String chip = switch (s.owner) {
            case OWN -> "Yours";
            case MAYBE -> "Yours?";
            case OTHER -> "Nearby";
        };
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("", s.kind.word, tone));
        if (s.outcome != null) {
            rows.add(Ui.row("Outcome", switch (s.outcome) {
                case KILLED -> "Killed";
                case GONE -> "Gone";
                case LEFT -> "Left behind";
                case RESET -> "Reset";
            }, tone));
        } else if (reader.get(DISTANCE).isEmpty()) {
            rows.add(Ui.hint("Waiting for mob"));
        } else {
            reader.get(HEALTH).ifPresent(h -> rows.add(Ui.row("Health", hp(h, s.max), tone)));
            rows.add(Ui.row("Distance", reader.get(DISTANCE).orElseThrow() + " m", tone));
        }
        rows.add(Ui.hint(reader.get(OWN).orElse(0L) + " dug · " + reader.get(KILLS).orElse(0L) + " killed"));
        return Ui.card(Ui.header("Rare mob", Ui.chip(chip, tone)), rows);
    }
}
