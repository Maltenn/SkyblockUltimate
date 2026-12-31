package io.github.maltenn.skyblockultimate.features.world.montezuma;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.collect.Lead;
import io.github.maltenn.skyblockultimate.features.world.collect.LeadLine;
import io.github.maltenn.skyblockultimate.features.world.montezuma.PieceCatalog.Piece;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The nine pieces of Montezuma's soul, ticked off per profile. Nothing shows until the player holds the Dead Cat Detector,
 * clicks a piece or asks for it. Half an hour later it is gone again, since most visits to the Rift are for something else.
 */
@RegisterFeature(id = "world.montezuma", islands = {"rift"})
public final class Montezuma implements Feature {
    private static final String PREFIX = "world.montezuma.";
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    public static final Setting<Boolean> BEAM = Setting.toggle(PREFIX + "beam", true);
    public static final Setting<String> MARK = MarkStyle.place(PREFIX + "mark", MarkStyle.WALLS);
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", true);

    static final ValueKey<Long> FOUND = ValueKey.of("world.montezuma_found", Long.class);
    static final ValueKey<Long> LEFT = ValueKey.of("world.montezuma_left", Long.class);
    static final ValueKey<Double> DISTANCE = ValueKey.of("world.montezuma_distance", Double.class);
    static final Id PIECE_FOUND = Id.of("world.montezuma_piece");
    static final Id ALL_FOUND = Id.of("world.montezuma_all");
    static final Id TRACKER = Id.of("world_montezuma");
    static final String DETECTOR = "DEAD_CAT_DETECTOR";
    static final int COLOR = 0xFF8FB6FF;
    static final long LASTS = Duration.ofMinutes(30).toMillis();
    /** How far marks shine through walls. */
    private static final int NEAR = 48;
    /** A detector's count that rose in the hand this shortly before the chat line has that piece already. */
    private static final long SAME_PIECE = 3000;
    /** Until when this profile is looking for pieces. */
    private static final Kept<AtomicLong> UNTIL = new Kept<>(AtomicLong::new);

    /** @param next where to go, or empty */
    record View(int found, int unknown, String next, long distance, String hint) {}
    static final ValueKey<View> VIEW = ValueKey.of("world.montezuma_card", View.class);

    private FeatureContext context;
    private Settings settings;
    private Tracker tracker;
    private Values values;
    private PlayerPosition position;
    private InstantSource clock;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of();
    private Lead<Piece> lead;
    private LeadLine line;
    private GuideLines.Line ground;
    private PieceBook book;
    private AtomicLong until;
    private boolean detector, second;
    /** When the count rose on a detector that was in the hand already. */
    private Long rose;
    private Subscription timer;
    private ValuePublisher<Long> found, left;
    private ValuePublisher<Double> distance;
    private ValuePublisher<View> view;

    @Override
    public void activate(FeatureContext context) {
        if (PieceCatalog.BUNDLED.isEmpty()) return;
        this.context = context;
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
        values = context.service(Values.class);
        position = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        UNTIL.open(context);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        shapes.category(MarkerLook.HELPERS);
        lead = new Lead<>(context.service(WalkedPaths.class), settings, Piece::center, Piece::distance, true);
        line = new LeadLine(context);
        ground = context.own(context.service(GuideLines.class).join(context.featureId(), GuideLines.Rank.STARTED, this::refresh));
        found = context.own(values.publish(FOUND));
        left = context.own(values.publish(LEFT));
        distance = context.own(values.publish(DISTANCE));
        view = context.own(values.publish(VIEW));
        context.own((Subscription) this::stop);
        context.own(context.service(Hud.class).add(HudWidget.builder("world.montezuma").hiddenByDefault().name("Montezuma")
                .show(Show.WHEN_ACTIVE).happening(reader -> reader.get(VIEW).isPresent())
                .preview(VIEW, new View(4, 0, "Dreadfarm", 62, "Break the cracked wall: Horsezooka"))
                .content(reader -> reader.get(VIEW).map(Montezuma::render).orElse(Element.EMPTY)).build()));
        load();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::hold));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), MontezumaPatterns.FOUND, m -> find()));
        context.own(chat.on(context.featureId(), MontezumaPatterns.ALREADY, m -> {
            book.tick(position.feet());
            look();
        }));
        for (var setting : List.of(MARKERS, BEAM)) context.own(settings.onChange(setting, ignored -> refresh()));
        context.own(context.service(ModCommands.class).add(context.featureId(), "montezuma", new ModCommands.Command() {
            @Override public String run(String input) { return command(input); }
            @Override public List<String> suggest(String typed) { return List.of("all", "none"); }
        }));
    }

    private void load() {
        until = UNTIL.of(values);
        lead.clear();
        book = PieceBook.restore(tracker.label("found").orElse(""), tracker.label("count").orElse(""));
        detector = false;
        rose = null;
        hold(values.get(SkyblockValues.HELD_ITEM));
        refresh();
    }

    /** The detector in hand says that the player looks for pieces, and its lore how many they have. */
    private void hold(Optional<SkyblockItem> held) {
        var item = held.filter(i -> i.id().equals(DETECTOR));
        boolean changed = item.isPresent() != detector;
        detector = item.isPresent();
        if (!detector) {
            // Half an hour from here on.
            if (changed) look();
            return;
        }
        boolean news = false;
        int before = book.found();
        for (String text : item.get().lore()) {
            var count = MontezumaPatterns.COUNT.compiled().matcher(text);
            if (count.matches())
                news |= book.count(Integer.parseInt(count.group("found")), Integer.parseInt(count.group("total")));
        }
        if (!changed && book.found() > before) rose = clock.millis();
        if (changed) look();
        else if (news) save();
    }

    private boolean active() { return !book.done() && (detector || clock.millis() < until.get()); }

    /** The player looks for pieces now. */
    private void look() {
        until.set(clock.millis() + LASTS);
        save();
    }

    private void save() {
        label("found", book.places());
        label("count", book.counted());
        refresh();
    }

    private void label(String key, String value) {
        if (tracker.label(key).orElse("").equals(value)) return;
        if (value.isEmpty()) tracker.removeLabel(key);
        else tracker.setLabel(key, value);
    }

    private void find() {
        boolean counted = rose != null && clock.millis() - rose <= SAME_PIECE;
        rose = null;
        boolean before = book.done() && !counted;
        var hit = book.find(position.feet(), counted);
        look();
        var triggers = context.service(Triggers.class);
        triggers.fire(PIECE_FOUND, Map.of("index", hit.map(p -> (long) p.index()).orElse(0L),
                "zone", hit.map(Piece::zone).orElse(""), "found", (long) book.found(), "left", (long) PieceBook.TOTAL - book.found()));
        if (book.done() && !before) triggers.fire(ALL_FOUND, Map.of("total", (long) PieceBook.TOTAL));
        if (settings.get(ALERT)) context.service(Alerts.class).line(book.done() ? "All of Montezuma's soul found"
                : "Montezuma " + book.found() + "/" + PieceBook.TOTAL, 3);
    }

    private String command(String input) {
        switch (input) {
            case "" -> { }
            case "all" -> book.all();
            case "none" -> book.none();
            default -> throw new IllegalArgumentException("Use /sbu montezuma, /sbu montezuma all or /sbu montezuma none");
        }
        look();
        return "Montezuma " + book.found() + "/" + PieceBook.TOTAL;
    }

    private void refresh() {
        found.set((long) book.found());
        left.set((long) PieceBook.TOTAL - book.found());
        if (!active()) {
            stop();
            lead.rest();
            follow();
            draw(List.of());
            distance.clear();
            view.clear();
            return;
        }
        if (timer == null) timer = context.scheduler().every(10, this::step);
        Vec3 feet = position.feet().orElse(null);
        var missing = book.ahead();
        Piece next = null;
        if (feet == null) lead.rest();
        // Another guide leads: the marks stay, our line waits.
        else next = ground.waits() || !settings.get(MARKERS) ? lead.pause(feet, missing) : lead.choose(feet, missing, true);
        follow();
        if (next == null) distance.clear();
        else distance.set(Math.round(next.distance(feet) * 10) / 10.0);
        view.set(new View(book.found(), book.unknown(), next == null ? "" : next.zone(),
                next == null ? 0 : Math.round(next.distance(feet)), next == null ? "" : next.hint()));
        draw(next == null || !settings.get(MARKERS) ? List.of() : mark(feet, next));
    }

    private List<Shape> mark(Vec3 feet, Piece next) {
        boolean near = next.distance(feet) <= NEAR;
        var marks = new ArrayList<Shape>();
        marks.add(new Shape.Outline(Box.block(next.x(), next.y(), next.z()), COLOR, false, near));
        marks.add(new Shape.Label(next.center().add(0, 1.2, 0), "Montezuma", COLOR, true, true));
        if (settings.get(BEAM)) marks.add(new Shape.Beam(next.center(), COLOR));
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
        if (second = !second) follow();
        else refresh();
        if (lead.news()) refresh();
    }

    private void stop() {
        if (timer != null) timer.close();
        timer = null;
    }

    private static Element render(View view) {
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.keyRow("Found", view.found + "/" + PieceBook.TOTAL));
        if (!view.next.isEmpty()) {
            rows.add(Ui.row(view.next, view.distance + " m"));
            rows.add(Ui.hint(view.hint));
        }
        if (view.unknown > 0) rows.add(Ui.hint(view.unknown + " not ticked: click them again"));
        return Ui.card("Montezuma", rows.toArray(Element[]::new));
    }
}
