package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.ButtonCatalog.Button;
import io.github.maltenn.skyblockultimate.features.world.ButtonCatalog.Stand;
import io.github.maltenn.skyblockultimate.features.world.collect.Lead;
import io.github.maltenn.skyblockultimate.features.world.collect.LeadLine;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The 56 wooden buttons of the West Village, which give an Enigma Soul once all are hit. Nothing shows until the player
 * hits one, or comes near while looking for that soul. Then the rest are marked, with the way to the next house, and at the end the way to the soul.
 */
@RegisterFeature(id = "world.rift_buttons", islands = {RiftTime.ISLAND})
public final class RiftButtons implements Feature {
    private static final String PREFIX = "world.rift_buttons.";
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    public static final Setting<Boolean> BEAM = Setting.toggle(PREFIX + "beam", true);
    public static final Setting<String> MARK = MarkStyle.place(PREFIX + "mark", MarkStyle.BOTH);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", true);

    static final ValueKey<Long> HIT = ValueKey.of("world.buttons_hit", Long.class);
    static final ValueKey<Long> LEFT = ValueKey.of("world.buttons_left", Long.class);
    static final ValueKey<Double> DISTANCE = ValueKey.of("world.button_distance", Double.class);
    static final Id BUTTON_HIT = Id.of("world.button_hit");
    static final Id ALL_HIT = Id.of("world.buttons_all_hit");

    static final String BUTTON = "minecraft:oak_button", BLOWGUN = "BERBERIS_BLOWGUN";
    static final long LASTS = Duration.ofMinutes(10).toMillis();
    static final int COLOR = 0xFFFFD166;
    /** The soul behind the buttons. */
    static final String NAME = "Buttons";
    /** From here the buttons themselves are marked, and closer than {@link #AT} the place to stand is not. */
    private static final int NEAR = 16, AT = 3, SOUL_REACH = 8;
    /** How close the way to the soul has to come before it leads to the buttons first. */
    private static final int ARRIVED = 48;
    /** Until when this profile is hitting buttons. */
    private static final Kept<AtomicLong> UNTIL = new Kept<>(AtomicLong::new);

    static final List<Stand> SOUL = SoulCatalog.BUNDLED.souls().stream()
            .filter(s -> s.name().equals(NAME) && s.pos().isPresent())
            .map(s -> new Stand(s.label(), s.pos().get().center(), List.of())).toList();

    /** @param next where to go, or empty */
    record View(int hit, int total, int unknown, String next, long distance) {}
    static final ValueKey<View> VIEW = ValueKey.of("world.buttons_card", View.class);

    private FeatureContext context;
    private Settings settings;
    private Tracker tracker;
    private Values values;
    private Mobs mobs;
    private PlayerPosition position;
    private InstantSource clock;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of();
    private Lead<Stand> lead;
    private LeadLine line;
    private GuideLines.Line ground;
    private ButtonBook book;
    private AtomicLong until;
    private Subscription timer, reads, widget;
    private boolean gun, second;
    /** The buttons led on this visit already, so arriving does not start them again until the player has been away. */
    private boolean led;
    private ValuePublisher<Long> hit, left;
    private ValuePublisher<Double> distance;
    private ValuePublisher<View> view;

    @Override
    public void activate(FeatureContext context) {
        if (ButtonCatalog.BUNDLED.isEmpty()) return;
        this.context = context;
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_rift_buttons"));
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        position = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        UNTIL.open(context);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        shapes.category(MarkerLook.HELPERS);
        lead = new Lead<>(context.service(WalkedPaths.class), settings, Stand::place, Stand::distance, false);
        line = new LeadLine(context);
        ground = context.own(context.service(GuideLines.class).join(context.featureId(), GuideLines.Rank.SEARCH, this::refresh));
        hit = context.own(values.publish(HIT));
        left = context.own(values.publish(LEFT));
        distance = context.own(values.publish(DISTANCE));
        view = context.own(values.publish(VIEW));
        context.own((Subscription) this::stop);
        context.own(() -> {
            if (widget != null) widget.close();
        });
        load();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, held -> {
            gun = held.filter(item -> item.id().equals(BLOWGUN)).isPresent();
            watch();
        }));
        gun = values.get(SkyblockValues.HELD_ITEM).filter(item -> item.id().equals(BLOWGUN)).isPresent();
        watch();
        // A tick later: both features refresh each other.
        for (var key : List.of(EnigmaSouls.NEAREST, EnigmaSouls.NEAREST_DISTANCE))
            context.own(values.observe(key, ignored -> context.scheduler().after(1, this::arrive)));
        context.own(values.observe(EnigmaSouls.FOUND, ignored -> context.scheduler().after(1, this::taken)));
        context.on(BlockUsed.class, this::click);
        context.on(MobsUpdated.class, ignored -> shots());
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), ButtonPatterns.HIT, m -> hit((int) m.number("hit"), (int) m.number("total"))));
        context.own(chat.on(context.featureId(), ButtonPatterns.ALL_HIT, m -> all((int) m.number("total"))));
        context.own(chat.on(context.featureId(), EnigmaPatterns.FOUND, m -> soul()));
        context.own(chat.on(context.featureId(), EnigmaPatterns.ALREADY, m -> soul()));
        for (var setting : List.of(MARKERS, BEAM, MARK)) context.own(settings.onChange(setting, ignored -> refresh()));
        context.own(settings.onChange(HUD, ignored -> card()));
        card();
    }

    private void load() {
        until = UNTIL.of(values);
        lead.clear();
        book = ButtonBook.restore(tracker.label("hit"), tracker.label("count"));
        refresh();
    }

    private boolean active() { return clock.millis() < until.get(); }

    /** The player hits buttons now. */
    private void look() {
        led = true;
        until.set(clock.millis() + LASTS);
        save();
    }

    /** The way to the soul leads here, and it only counts with all buttons hit. */
    private void arrive() {
        Vec3 feet = position.feet().orElse(null);
        if (feet == null) return;
        if (ButtonCatalog.STANDS.stream().noneMatch(s -> s.distance(feet) <= ARRIVED)) {
            led = false;
            return;
        }
        if (led || active() || book.done() || !settings.get(MARKERS) || !values.get(EnigmaSouls.GUIDING).orElse(false)
                || SOUL.stream().noneMatch(s -> values.get(EnigmaSouls.NEAREST).filter(s.name()::equals).isPresent())) return;
        look();
    }

    /** A Guide page can say that this profile has the soul. */
    private void taken() {
        if (!active() || !EnigmaSouls.buttonsFound(context)) return;
        until.set(0);
        refresh();
    }

    private void save() {
        label("hit", book.places());
        label("count", book.counted());
        refresh();
    }

    private void label(String key, String value) {
        if (tracker.label(key).orElse("").equals(value)) return;
        if (value.isEmpty()) tracker.removeLabel(key);
        else tracker.setLabel(key, value);
    }

    private void click(BlockUsed used) {
        if (!used.block().equals(BUTTON)) return;
        for (Button button : ButtonCatalog.BUNDLED) {
            if (!button.block().equals(used.position())) continue;
            long now = clock.millis();
            if (!active()) book.drop(now);
            book.click(button, now);
            if (active()) refresh();
            return;
        }
    }

    private void hit(int count, int total) {
        if (total < 1 || count < 1 || count > total) return;
        if (!active()) book.drop(clock.millis());
        int button = book.line(count, total);
        // With the soul there is nothing left to get here.
        if (active() || !EnigmaSouls.buttonsFound(context)) look();
        else save();
        fire(button);
    }

    private void fire(int button) {
        context.service(Triggers.class).fire(BUTTON_HIT, Map.of("index", (long) button, "house",
                button == 0 ? "" : ButtonCatalog.BUNDLED.get(button - 1).house(),
                "hit", (long) book.count(), "total", (long) book.total()));
    }

    private void all(int total) {
        if (total < 1) return;
        book.all(total);
        boolean wanted = active() || !EnigmaSouls.buttonsFound(context);
        if (wanted) look();
        else save();
        context.service(Triggers.class).fire(ALL_HIT, Map.of("total", (long) total));
        if (wanted && settings.get(ALERT)) context.service(Alerts.class).line("All buttons hit · on to the soul", 3);
    }

    /** The soul behind the buttons is taken, so there is nothing left to lead to. */
    private void soul() {
        if (!book.done() || !active() || position.feet().filter(feet -> SOUL.stream()
                .anyMatch(s -> s.distance(feet) <= SOUL_REACH)).isEmpty()) return;
        until.set(0);
        refresh();
    }

    /** Buttons are only read while a shot can hit one. */
    private void watch() {
        boolean wanted = gun && active() && !book.done();
        if (wanted == (reads != null)) return;
        if (!wanted) {
            reads.close();
            reads = null;
            return;
        }
        var need = mobs.need();
        var blocks = mobs.watchBlocks(Set.of(BUTTON), 32, 12);
        reads = () -> {
            blocks.close();
            need.close();
        };
    }

    private void shots() {
        if (reads == null || book.unknown() == 0) return;
        boolean found = false;
        for (Button button : ButtonCatalog.BUNDLED)
            found |= mobs.blockPowered(button.block()).orElse(false) && book.shot(button);
        if (found) save();
    }

    private List<Stand> open() {
        if (book.done()) return SOUL;
        return ButtonCatalog.STANDS.stream().filter(s -> !left(s).isEmpty()).toList();
    }

    private List<Button> left(Stand stand) { return stand.buttons().stream().filter(b -> !book.hit(b)).toList(); }

    private void refresh() {
        watch();
        if (!active()) {
            stop();
            lead.rest();
            follow();
            draw(List.of());
            hit.clear();
            left.clear();
            distance.clear();
            view.clear();
            return;
        }
        if (timer == null) timer = context.scheduler().every(10, this::step);
        hit.set((long) book.count());
        left.set((long) book.total() - book.count());
        Vec3 feet = position.feet().orElse(null);
        var open = open();
        Stand next = null;
        if (feet == null) lead.rest();
        // Another guide leads: the marks stay, our line waits.
        else next = ground.waits() || !settings.get(MARKERS) ? lead.pause(feet, open) : lead.choose(feet, open, true);
        follow();
        if (next == null) distance.clear();
        else distance.set(Math.round(next.distance(feet) * 10) / 10.0);
        view.set(new View(book.count(), book.total(), book.unknown(), next == null ? "" : next.name(),
                next == null ? 0 : Math.round(next.distance(feet))));
        draw(feet == null || !settings.get(MARKERS) ? List.of() : marks(feet, open, next));
    }

    private List<Shape> marks(Vec3 feet, List<Stand> open, Stand next) {
        var marks = new ArrayList<Shape>();
        for (Stand stand : open) {
            double away = stand.distance(feet);
            var buttons = left(stand);
            // The buttons only where nothing is in front of them.
            if (away <= NEAR) for (Button b : buttons)
                marks.add(new Shape.Outline(new Box(b.block(), b.block().add(1, 1, 1)), COLOR, false, false));
            if (stand != next || away <= AT) continue;
            String text = stand.name() + (buttons.isEmpty() ? "" : " · " + buttons.size());
            marks.add(new Shape.Label(stand.place().add(0, 1.5, 0), text, COLOR, true, true));
            // Without the name, an outline where to stand says where to go.
            if (!MarkStyle.named(settings.get(MARK)))
                marks.add(new Shape.Outline(Box.around(stand.place(), 1, 2), COLOR, false, true));
            if (settings.get(BEAM)) marks.add(new Shape.Beam(stand.place(), COLOR));
        }
        return marks;
    }

    private void draw(List<Shape> marks) {
        if (marks.equals(drawn)) return;
        drawn = List.copyOf(marks);
        shapes.set(drawn);
    }

    /** Also while the player stands still: ways load in the background. */
    private void follow() {
        Vec3 feet = active() && settings.get(MARKERS) ? position.feet().orElse(null) : null;
        var way = lead.follow(feet, feet != null);
        if (feet == null) ground.rest();
        else ground.lead(!way.isEmpty() || ground.leads() && lead.there(feet));
        line.show(way, COLOR);
    }

    private void step() {
        if (book.settle(clock.millis())) save();
        else if (second = !second) follow();
        else refresh();
        if (lead.news()) refresh();
    }

    private void stop() {
        if (timer != null) timer.close();
        timer = null;
        if (reads != null) reads.close();
        reads = null;
    }

    private void card() {
        if (widget != null) widget.close();
        widget = settings.get(HUD) ? context.service(Hud.class).add(HudWidget.builder("world.rift_buttons").hiddenByDefault()
                .name("Wooden buttons").show(Show.WHEN_ACTIVE).happening(reader -> reader.get(VIEW).isPresent())
                .preview(VIEW, new View(12, 56, 0, "Chef's House", 14))
                .content(reader -> reader.get(VIEW).map(RiftButtons::render).orElse(Element.EMPTY)).build()) : null;
    }

    private static Element render(View view) {
        Tone tone = view.hit == view.total ? Tone.SUCCESS : Tone.ACCENT;
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.keyRow("Hit", view.hit + "/" + view.total, tone == Tone.SUCCESS ? tone : Tone.NEUTRAL));
        rows.add(Ui.meter((float) view.hit / view.total, tone));
        if (!view.next.isEmpty()) rows.add(Ui.row(view.next, view.distance + " m"));
        if (view.unknown > 0) rows.add(Ui.hint(view.unknown + " hit ones still marked"));
        return Ui.card("Buttons", rows.toArray(Element[]::new));
    }
}
