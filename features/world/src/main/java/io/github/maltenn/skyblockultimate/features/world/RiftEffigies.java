package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.EffigyBook.Slot;
import io.github.maltenn.skyblockultimate.features.world.EffigyBook.State;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "world.rift_effigies", islands = {RiftTime.ISLAND})
public final class RiftEffigies implements Feature {
    private static final String PREFIX = "world.rift_effigies.";
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<Long> SOON_SECONDS = Setting.wholeNumber(PREFIX + "soon_seconds", 0, 0, 600).main();
    public static final Setting<Long> RESPAWN_MINUTES = Setting.wholeNumber(PREFIX + "respawn_minutes", 20, 1, 60);
    public static final Setting<Boolean> BEAM = Setting.toggle(PREFIX + "beam", false);
    public static final Setting<Boolean> HIDE_BROKEN = Setting.toggle(PREFIX + "hide_broken", false).more();
    public static final Setting<String> COLOR_STANDING = Setting.text(PREFIX + "color_standing", "FFFF687A");
    public static final Setting<String> COLOR_BROKEN = Setting.text(PREFIX + "color_broken", "80A9B1D6");
    public static final Setting<String> COLOR_DUE = Setting.text(PREFIX + "color_due", "FFFFCD65");
    public static final Setting<String> COLOR_UNKNOWN = Setting.text(PREFIX + "color_unknown", "80FFFFFF");
    public static final Setting<Boolean> FORGET = Setting.toggle(PREFIX + "forget", false).more();
    static final Setting<String> LEARNED = Setting.text(PREFIX + "learned", "");

    static final ValueKey<Long> STANDING = ValueKey.of("world.effigies_standing", Long.class);
    static final ValueKey<Long> BROKEN = ValueKey.of("world.effigies_broken", Long.class);
    static final ValueKey<Long> KNOWN = ValueKey.of("world.effigies_known", Long.class);
    static final ValueKey<Long> NEXT_INDEX = ValueKey.of("world.effigy_next_index", Long.class);
    static final ValueKey<Long> NEXT_SECONDS = ValueKey.of("world.effigy_next_seconds", Long.class);
    static final ValueKey<Boolean> LINE = ValueKey.of("world.effigies_line", Boolean.class);
    private static final int GREY = 7, RED = 12;
    static final Id LEARN = Id.of("world.effigy_learned");
    static final Id BREAK = Id.of("world.effigy_broken");
    static final Id BACK = Id.of("world.effigy_back");

    // The HUD cache must also notice changes to slots other than the earliest timer.
    private record Row(State state, long seconds, boolean atMost) {
        Row(State state, long seconds) { this(state, seconds, false); }

        String left() { return seconds == 0 ? "soon" : (atMost ? "within " : "in ") + time(seconds); }
    }
    private record View(List<Row> rows, boolean reset) {}
    private static final ValueKey<View> VIEW = ValueKey.of("world.effigies_view", View.class);

    private FeatureContext context;
    private Settings settings;
    private Values values;
    private Mobs mobs;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private EffigyBook book;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of();
    private Subscription demand, timer, widget;
    private ValuePublisher<Long> standing, broken, known, nextIndex, nextSeconds;
    private ValuePublisher<Boolean> line;
    private ValuePublisher<View> view;
    private boolean reset;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        mobs = context.service(Mobs.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        standing = context.own(values.publish(STANDING));
        broken = context.own(values.publish(BROKEN));
        known = context.own(values.publish(KNOWN));
        nextIndex = context.own(values.publish(NEXT_INDEX));
        nextSeconds = context.own(values.publish(NEXT_SECONDS));
        line = context.own(values.publish(LINE));
        view = context.own(values.publish(VIEW));
        context.own(this::release);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> island()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> serverChanged()));
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar()));
        context.on(MobsUpdated.class, event -> {
            // Location changes reset the mob snapshot before the sidebar reports the new server.
            if (event.self().isEmpty() && mobs.player().isEmpty()) serverChanged();
            else scan();
        });
        context.own(settings.onChange(LEARNED, text -> {
            if (demand != null && !text.equals(book.learned())) load();
        }));
        context.own(settings.onChange(FORGET, ignored -> forget()));
        context.own(settings.onChange(HUD, ignored -> hud()));
        for (var key : List.of(MARKERS, BEAM, HIDE_BROKEN, COLOR_STANDING, COLOR_BROKEN,
                COLOR_UNKNOWN, COLOR_DUE, RESPAWN_MINUTES, SOON_SECONDS))
            context.own(settings.onChange(key, ignored -> refresh()));
        island();
    }

    private void serverChanged() {
        if (demand == null) return;
        // The first server of a visit takes nothing away, so there is nothing to tell.
        reset |= book.slots.stream().anyMatch(slot -> slot.state != State.UNKNOWN);
        book.resetStates();
        line.set(false);
        refresh();
    }

    private void island() {
        boolean here = values.get(SkyblockValues.ISLAND).filter(RiftTime.ISLAND::equals).isPresent();
        if (here == (demand != null)) return;
        if (!here) {
            release();
            draw(List.of());
            standing.clear();
            broken.clear();
            known.clear();
            nextIndex.clear();
            nextSeconds.clear();
            line.clear();
            view.clear();
            return;
        }
        demand = mobs.need();
        reset = false;
        load();
        sidebar(context.service(SkyblockState.class).sidebar());
        hud();
    }

    private void release() {
        if (timer != null) timer.close();
        if (widget != null) widget.close();
        if (demand != null) demand.close();
        timer = widget = demand = null;
    }

    private void load() {
        book = EffigyBook.restore(EffigyCatalog.load(), settings.get(LEARNED));
        forget();
        refresh();
    }

    private void forget() {
        if (demand == null || !settings.get(FORGET)) return;
        book.forget();
        settings.set(LEARNED, "");
        settings.set(FORGET, false);
        refresh();
    }

    private final TextMemo<Boolean> glyphs = new TextMemo<>(text -> EffigyPatterns.glyphs(text) > 0);

    private void sidebar(Sidebar sidebar) {
        if (demand == null) return;
        glyphs.begin(EffigyPatterns.SIDEBAR.compiled());
        for (int i = 0; i < sidebar.lines().size(); i++) {
            if (!glyphs.get(sidebar.lines().get(i))) continue;
            line.set(true);
            colors(sidebar.symbolColors().getOrDefault(i, List.of()));
            return;
        }
        line.set(false);
        book.silent();
    }

    /** Red is broken, grey stands, in the order of our list (SkyHanni RiftBloodEffigies.kt). */
    private void colors(List<Integer> colors) {
        if (colors.size() != book.slots.size() || colors.stream().anyMatch(c -> c != GREY && c != RED)) return;
        long now = clock.millis();
        boolean changed = false;
        for (int i = 0; i < colors.size(); i++) {
            var hit = book.said(i, colors.get(i) == RED, now);
            if (hit == null) continue;
            changed = true;
            reset = false;
            // The first look tells no news.
            if (hit.before() != State.UNKNOWN) tell(hit, now);
        }
        if (changed) refresh();
    }

    private void tell(EffigyBook.Observation hit, long now) {
        Slot slot = hit.slot();
        if (hit.before() == slot.state) return;
        if (slot.state == State.BROKEN)
            triggers.fire(BREAK, Map.of("index", (long) slot.index, "respawn_seconds", slot.seconds(now)));
        else if (hit.before() == State.BROKEN) back(slot, true);
    }

    private static boolean chateau(ValueReader reader) {
        return EffigyPatterns.AREA.compiled().matcher(reader.get(SkyblockValues.AREA).orElse("")).matches();
    }

    private void scan() {
        if (demand == null || !chateau(values) && !mobs.player().map(book::near).orElse(false)) return;
        long now = clock.millis();
        boolean changed = false;
        book.beginScan();
        for (var tag : mobs.nameTags()) {
            var hit = book.observe(tag.text(), tag.position(), now);
            if (hit == null) continue;
            changed |= reset || hit.changed();
            reset = false;
            Slot slot = hit.slot();
            if (hit.learned()) {
                settings.set(LEARNED, book.learned());
                var p = slot.position;
                triggers.fire(LEARN, Map.of("index", (long) slot.index, "x", (long) p.x(),
                        "y", (long) p.y(), "z", (long) p.z()));
            }
            tell(hit, now);
        }
        if (changed) refresh();
    }

    private void back(Slot slot, boolean seen) {
        triggers.fire(BACK, Map.of("index", (long) slot.index, "seen", seen));
        if (!settings.get(ALERT)) return;
        alerts.line("Effigy " + slot.index + " is back", 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private void refresh() {
        if (demand == null) return;
        long now = clock.millis();
        book.respawnMinutes(settings.get(RESPAWN_MINUTES));
        for (Slot slot : book.tick(now)) back(slot, false);
        long up = 0, down = 0, positions = 0;
        Slot next = null;
        List<Row> rows = new ArrayList<>(6);
        List<Shape> markers = new ArrayList<>();
        boolean show = chateau(values) && settings.get(MARKERS);
        for (Slot slot : book.slots) {
            Row row = new Row(slot.state, slot.seconds(now), slot.atMost);
            rows.add(row);
            if (slot.position == null) continue;
            positions++;
            if (slot.state == State.STANDING) up++;
            if (slot.state == State.BROKEN) {
                down++;
                if (next == null || slot.respawnAt < next.respawnAt) next = slot;
                if (slot.soon(now, settings.get(SOON_SECONDS))) {
                    long left = row.seconds();
                    alerts.line("Effigy " + slot.index + " in " + (left % 60 == 0 ? left / 60 + "m" : left + "s"), 3);
                }
            }
            if (show && !(slot.state == State.BROKEN && settings.get(HIDE_BROKEN))) marker(markers, slot, row);
        }
        draw(markers);
        known.set(positions);
        standing.set(up);
        broken.set(down);
        view.set(new View(List.copyOf(rows), reset));
        if (next == null) {
            nextIndex.clear();
            nextSeconds.clear();
            if (timer != null) timer.close();
            timer = null;
        } else {
            nextIndex.set((long) next.index);
            nextSeconds.set(next.seconds(now));
            if (timer == null) timer = context.scheduler().every(20, this::refresh);
        }
    }

    private void draw(List<Shape> markers) {
        if (drawn.equals(markers)) return;
        drawn = List.copyOf(markers);
        shapes.set(drawn);
    }

    private int color(Setting<String> key) {
        String hex = settings.get(key).strip();
        if (hex.length() == 8 && hex.chars().allMatch(c -> Character.digit(c, 16) >= 0))
            return Integer.parseUnsignedInt(hex, 16);
        return Integer.parseUnsignedInt(key.defaultValue(), 16);
    }

    private static String time(long seconds) {
        return TimeText.clock(seconds);
    }

    private void marker(List<Shape> markers, Slot slot, Row row) {
        var p = slot.position;
        Box block = Box.block(p.x(), p.y(), p.z());
        int tint = color(switch (row.state()) {
            case UNKNOWN -> COLOR_UNKNOWN;
            case BROKEN -> COLOR_BROKEN;
            case STANDING -> COLOR_STANDING;
            case DUE -> COLOR_DUE;
        });
        String status = switch (row.state()) {
            case UNKNOWN -> "not seen";
            case BROKEN -> row.atMost() || row.seconds() == 0 ? row.left() : time(row.seconds());
            case STANDING -> "break";
            case DUE -> "may be back";
        };
        markers.add(new Shape.Outline(new Box(block.min(), block.max().add(0, 1, 0)), tint, false, false));
        markers.add(new Shape.Label(block.center().add(0, 2, 0), "Effigy " + slot.index + " " + status,
                tint, false, true));
        if (row.state() == State.STANDING && settings.get(BEAM))
            markers.add(new Shape.Beam(block.center().add(0, -.5, 0), tint));
    }

    private void hud() {
        if (widget != null) widget.close();
        widget = null;
        if (demand == null || !settings.get(HUD)) return;
        Row unknown = new Row(State.UNKNOWN, 0);
        widget = context.service(Hud.class).add(HudWidget.builder("world.rift_effigies").name("Blood Effigies")
                .show(Show.WHEN_ACTIVE).activity(VIEW, LINE, SkyblockValues.AREA)
                .happening(RiftEffigies::active)
                .content(this::card).preview(STANDING, 1L).preview(KNOWN, 4L).preview(LINE, true)
                .preview(VIEW, new View(List.of(new Row(State.STANDING, 0), new Row(State.BROKEN, 724),
                        new Row(State.DUE, 0), unknown, unknown, unknown), false)).build());
    }

    private static boolean active(ValueReader reader) {
        return chateau(reader) || reader.get(LINE).orElse(false) || reader.get(BROKEN).orElse(0L) > 0;
    }

    private Element card(ValueReader reader) {
        if (!active(reader)) return Element.EMPTY;
        long count = reader.get(STANDING).orElse(0L);
        List<Element> rows = new ArrayList<>();
        boolean seen = reader.get(VIEW).stream().flatMap(v -> v.rows().stream()).anyMatch(row -> row.state() != State.UNKNOWN);
        reader.get(VIEW).ifPresent(snapshot -> {
            int index = 0;
            var unseen = new java.util.StringJoiner(" ");
            for (Row row : snapshot.rows()) {
                String name = "#" + ++index;
                switch (row.state()) {
                    case STANDING -> rows.add(Ui.row(name, "Break", Tone.WARNING));
                    case BROKEN -> rows.add(Ui.row(name, "Back " + row.left()));
                    case DUE -> rows.add(Ui.row(name, "May be back"));
                    case UNKNOWN -> unseen.add(name);
                }
            }
            if (!seen) rows.add(Ui.hint("Walk near the effigies"));
            else if (unseen.length() > 0) rows.add(Ui.row("Not seen", unseen.toString()));
            if (snapshot.reset()) rows.add(Ui.hint("New server: look at them again"));
        });
        return Ui.card(Ui.header("Effigies", Ui.value(seen ? count + "/6 standing" : "None seen yet",
                !seen ? Tone.NEUTRAL : count > 0 ? Tone.WARNING : Tone.SUCCESS)), rows);
    }
}
