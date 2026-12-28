package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;

// SkyHanni scopes the beacon solver and warning to both custom-tree islands (IslandTypeTag.FORAGING_CUSTOM_TREES).
@RegisterFeature(id = "foraging.beacon", islands = {"galatea", "foraging_2", "torrhus_canyon", "foraging_3"})
public final class BeaconTuner implements Feature {
    private static final String BASS = "minecraft:block.note_block.bass";
    /** Source: SkyHanni TabWidget.kt (MOONGLADE_BEACON, any "... Beacon" header); OBSERVED */
    static final TextPattern WIDGET = TextPattern.of("tab.foraging.beacon_widget",
            "\\w+ Beacon", "Moonglade Beacon");
    private static final Set<String> ISLANDS = Set.of("galatea", "foraging_2", "torrhus_canyon", "foraging_3");
    private static final boolean LEFT_STEPS_FORWARD = true;
    private static final int DONE = 0x403adf86;
    public static final Setting<Boolean> SLOT_TEXT = Setting.toggle("foraging.beacon.slot_text", true);
    public static final Setting<Boolean> HIGHLIGHT = Setting.toggle("foraging.beacon.highlight", true);
    public static final Setting<Boolean> PANEL = Setting.toggle("foraging.beacon.panel", true);
    /** Stops one click on a dial that already matches. */
    public static final Setting<Boolean> STOP_DONE = Setting.toggle("foraging.beacon.stop_done", true);
    public static final Setting<Boolean> READY_ALERT = Setting.toggle("foraging.beacon.ready_alert", true);
    public static final ValueKey<Long> COLOR = ValueKey.of("foraging.beacon_color_steps", Long.class);
    public static final ValueKey<Long> SPEED = ValueKey.of("foraging.beacon_speed_steps", Long.class);
    public static final ValueKey<Long> PITCH = ValueKey.of("foraging.beacon_pitch_steps", Long.class);
    public static final ValueKey<Long> MATCHED = ValueKey.of("foraging.beacon_matched", Long.class);
    public static final ValueKey<String> TARGET = ValueKey.of("foraging.beacon_target", String.class);
    public static final ValueKey<String> STATE = ValueKey.of("foraging.beacon_state", String.class);
    public static final ValueKey<Boolean> READY = ValueKey.of("foraging.beacon_ready", Boolean.class);
    public static final ValueKey<Long> COOLDOWN = ValueKey.of("foraging.beacon_cooldown", Long.class);

    private FeatureContext context;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private SkyblockState game;
    private InstantSource clock;
    private Triggers triggers;
    private Sounds sounds;
    private Subscription watch, overlay, ticker;
    private ValuePublisher<Long> color, speed, pitch, matched, cooldown;
    private ValuePublisher<String> target, state;
    private ValuePublisher<Boolean> ready;
    private Boolean previous;
    private long opened;
    private Menu menu;
    private BeaconBoard board;
    private BeaconCycle cycle;
    private BeaconPitch.Window window;
    private Session plain, enchanted;
    private Element panel = Element.EMPTY;

    @Override
    public void activate(FeatureContext ctx) {
        context = ctx;
        settings = ctx.service(Settings.class);
        game = ctx.service(SkyblockState.class);
        clock = ctx.service(InstantSource.class);
        triggers = ctx.service(Triggers.class);
        tracker = ctx.service(Trackers.class).tracker(Id.of("foraging_beacon"));
        try {
            sounds = ctx.service(Sounds.class);
        } catch (IllegalStateException missing) {
            sounds = null;
        }
        values = ctx.service(Values.class);
        color = ctx.own(values.publish(COLOR));
        speed = ctx.own(values.publish(SPEED));
        pitch = ctx.own(values.publish(PITCH));
        matched = ctx.own(values.publish(MATCHED));
        target = ctx.own(values.publish(TARGET));
        state = ctx.own(values.publish(STATE));
        ready = ctx.own(values.publish(READY));
        cooldown = ctx.own(values.publish(COOLDOWN));
        previous = null;
        ctx.own((Subscription) this::close);
        ctx.own(ctx.service(MenuPanels.class).add(ctx.featureId(), contents ->
                settings.get(PANEL) && menu != null && contents.menu().filter(menu::equals).isPresent()
                        ? panel : Element.EMPTY));
        ctx.own(ctx.service(ItemGuard.class).add(ctx.featureId(), (item, action) ->
                action == ItemGuard.Action.MENU && settings.get(STOP_DONE) && matches(item.name())
                        ? Optional.of("already right") : Optional.empty()));
        ctx.own(settings.onChange(SLOT_TEXT, ignored -> overlay()));
        ctx.own(settings.onChange(HIGHLIGHT, ignored -> overlay()));
        ctx.on(MenuChanged.class, e -> update(e.opened()));
        ctx.on(SoundHeard.class, e -> {
            if (watch != null && BASS.equals(e.id()) && sounds.available()
                    && board.beats().stream().anyMatch(b -> !b.paused())) {
                window.hear(e.atMillis(), e.pitch());
            }
        });
        ctx.on(TabWidgetChanged.class, e -> {
            if (WIDGET.compiled().matcher(e.name()).matches()) tab();
        });
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> update(true)));
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            previous = null;
            ready.clear();
            cooldown.clear();
            update(true);
        }));
        update(true);
        // The tab snapshot can still belong to the previous island. Seed only from live changes.
    }

    private boolean here() {
        return values.get(SkyblockValues.ISLAND).filter(ISLANDS::contains).isPresent();
    }

    private void tab() {
        if (!here()) return;
        var reading = game.tabList().widgets().stream()
                .filter(w -> WIDGET.compiled().matcher(w.name()).matches()).findFirst()
                .flatMap(w -> BeaconCooldown.read(w.lines(), BeaconCooldown.LINE.compiled()));
        if (reading.isEmpty()) {
            ready.clear();
            cooldown.clear();
            return;
        }
        var current = reading.get();
        ready.set(current.ready());
        if (current.ready()) cooldown.clear();
        else cooldown.set(current.seconds());
        boolean transition = Boolean.FALSE.equals(previous) && current.ready();
        previous = current.ready();
        if (transition && !throttled()) {
            tracker.setLabel(readyKey(), Long.toString(clock.millis()));
            triggers.fire(Id.of("foraging.beacon_ready"), Map.of());
            if (settings.get(READY_ALERT)) {
                Alerts alerts = context.service(Alerts.class);
                alerts.notice("minecraft:beacon", "Beacon ready", 1.5);
                alerts.sound(Alerts.Sound.PING);
            }
        }
    }

    /** Each island has a beacon of its own: one that got ready must not silence the other for ten minutes. */
    private String readyKey() {
        return "last_ready_" + values.get(SkyblockValues.ISLAND).orElse("");
    }

    // Feature instances are recreated on island joins. Keep the throttle across trips.
    private boolean throttled() {
        try {
            long last = Long.parseLong(tracker.label(readyKey()).orElse("-600000"));
            long elapsed = clock.millis() - last;
            return elapsed >= 0 && elapsed < 600000;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private void close() {
        if (overlay != null) overlay.close();
        if (watch != null) watch.close();
        if (ticker != null) ticker.close();
        overlay = watch = ticker = null;
        board = null;
        menu = null;
        panel = Element.EMPTY;
        clearMenu();
    }

    private void clearMenu() {
        color.clear();
        speed.clear();
        pitch.clear();
        matched.clear();
        target.clear();
        state.clear();
    }

    private void start() {
        opened = clock.millis();
        cycle = new BeaconCycle();
        var speeds = new TreeMap<Integer, Double>();
        var pitches = new TreeMap<String, Float>();
        plain = new Session(speeds, pitches);
        enchanted = new Session(speeds, pitches);
        tracker.label("cycle").ifPresent(cycle::restore);
        tracker.label("speeds").ifPresent(plain.timing::restore);
        tracker.label("pitches").ifPresent(plain.notes::restore);
        window = new BeaconPitch.Window();
        if (sounds != null && sounds.available()) {
            watch = sounds.watch(Set.of(BASS));
            ticker = context.scheduler().every(1, () -> {
                if (window.flush(clock.millis())) refresh();
            });
        }
    }

    private void update(boolean opening) {
        Menu current = here() ? game.menu().orElse(null) : null;
        BeaconBoard next = current == null ? null : BeaconBoard.read(current).orElse(null);
        if (opening || next == null) close();
        if (next == null) return;
        if (board == null) start();
        if (board != null && next.beats().stream().anyMatch(BeaconBoard.Beat::paused)
                && board.beats().stream().noneMatch(BeaconBoard.Beat::paused)) {
            window = new BeaconPitch.Window();
        }
        menu = current;
        board = next;
        long now = clock.millis();
        for (var beat : board.beats()) observe(beat, now);
        window.flush(now);
        refresh();
    }

    /** Whether a click on the control of this name can only undo a match. Two sets can share a name. */
    private boolean matches(String name) {
        if (board == null || menu == null) return false;
        boolean found = false;
        for (var beat : board.beats()) {
            for (Dial dial : session(beat).dials) {
                if (menu.item(dial.slot).filter(control -> control.name().equals(name)).isEmpty()) continue;
                if (!dial.done()) return false;
                found = true;
            }
        }
        return found;
    }

    private Session session(BeaconBoard.Beat beat) {
        return beat.glint() ? enchanted : plain;
    }

    private static final class Session {
        final BeaconTiming timing;
        final BeaconPitch notes;
        String lastColor;
        boolean fired;
        List<Dial> dials = List.of();

        Session(Map<Integer, Double> speeds, Map<String, Float> pitches) {
            timing = new BeaconTiming(speeds);
            notes = new BeaconPitch(pitches);
        }

        List<Dial> solve(BeaconBoard.Beat b, BeaconCycle cycle) {
            var s = timing.answer();
            var p = notes.answer(b.pitch());
            dials = List.of(
                    new Dial("Color", b.colorSlot(), b.target(), cycle.steps(b.color(), b.target()), ""),
                    new Dial("Speed", b.speedSlot(), s.speed() == null ? "?" : s.speed().toString(),
                            s.speed() == null ? null : BeaconCycle.speed(b.speed(), s.speed()), s.direction()),
                    new Dial("Pitch", b.pitchSlot(), p.pitch() == null ? "?" : p.pitch(),
                            p.pitch() == null ? null : BeaconCycle.pitch(b.pitch(), p.pitch()), p.direction()));
            return dials;
        }
    }

    private void observe(BeaconBoard.Beat b, long now) {
        Session set = session(b);
        cycle.observe(set.lastColor, b.color());
        set.lastColor = b.color();
        if (set.timing.update(false, b.targetSlot(), now, b.paused(), b.speed())) {
            window.move(now, set.notes, false, b.pitch());
        }
        if (set.timing.update(true, b.ownSlot(), now, b.paused(), b.speed())) {
            window.move(now, set.notes, true, b.pitch());
        }
    }

    private void save(String key, String data) {
        if (!data.isEmpty()) tracker.setLabel(key, data);
    }

    private void refresh() {
        save("cycle", cycle.saved());
        save("speeds", plain.timing.saved());
        save("pitches", plain.notes.saved());
        List<Element> rows = new ArrayList<>();
        if (board.beats().stream().noneMatch(b -> !b.glint())) {
            clearMenu();
            target.set("? ? ?");
            matched.set(0L);
            state.set("timing");
            rows.add(Ui.hint("Measuring the speed…"));
        }
        for (var b : board.beats()) {
            Session set = session(b);
            var dials = set.solve(b, cycle);
            long count = dials.stream().filter(Dial::done).count();
            if (b.glint()) rows.add(Ui.header("Enchanted set"));
            for (Dial dial : dials) rows.add(dial.row());
            if (b.disagreement()) rows.add(Ui.hint("Two colors shown, using the button's"));
            if (cycle.learning()) rows.add(Ui.hint("Learning the color order…"));
            if (b.paused()) {
                rows.add(Ui.chip("Paused", Tone.WARNING));
                rows.add(Ui.hint("Unpause it to measure the speed"));
            } else {
                if (count == 3) rows.add(Ui.chip("Tuned", Tone.SUCCESS));
            }
            if (!b.glint()) {
                dials.get(0).publish(color);
                dials.get(1).publish(speed);
                dials.get(2).publish(pitch);
                matched.set(count);
                target.set(b.target() + " " + dials.get(1).target + " " + dials.get(2).target);
                state.set(b.paused() ? "paused" : count == 3 ? "tuned" : dials.get(1).missing()
                        ? "timing" : dials.get(2).missing() ? "listening" : "tuning");
            }
            if (!set.fired && !b.paused() && count == 3) {
                set.fired = true;
                triggers.fire(Id.of("foraging.beacon_tuned"), Map.of("set", b.glint() ? "glint" : "plain",
                        "seconds", Math.max(0, clock.millis() - opened) / 1000.0));
            }
        }
        if (sounds == null || !sounds.available()) rows.add(Ui.hint("Sound clues unavailable"));
        panel = Ui.card(Ui.header("Beacon"), rows);
        overlay();
    }

    record Dial(String name, int slot, String target, Integer steps, String direction) {
        boolean done() {
            return steps != null && steps == 0;
        }

        boolean missing() {
            return steps == null && direction.isEmpty();
        }

        void publish(ValuePublisher<Long> publisher) {
            if (steps == null) publisher.clear();
            else publisher.set(steps.longValue());
        }

        Element row() {
            if (done()) return Ui.row(name, target + " · done", Tone.SUCCESS);
            if (missing()) return Ui.row(name, name.equals("Pitch") ? "Listening" : name.equals("Speed") ? "Measuring" : "Not read");
            if (steps == null) return Ui.row(name, direction);
            return Ui.row(name, target + " · " + Math.abs(steps) + (steps > 0 ? " forward" : " back"));
        }

        String text() {
            if (steps == null) return "…";
            if (done()) return "✓";
            return (steps > 0) == LEFT_STEPS_FORWARD ? Math.abs(steps) + "→" : "←" + Math.abs(steps);
        }
    }

    private void overlay() {
        if (overlay != null) overlay.close();
        overlay = board == null ? null : context.service(SlotOverlays.class)
                .addMenuSlots(context.featureId(), this::decorate);
    }

    private Optional<SlotDecoration> decorate(MenuItem item, Menu current) {
        if (!current.equals(menu)) return Optional.empty();
        boolean highlight = settings.get(HIGHLIGHT);
        for (var b : board.beats()) {
            if (highlight && item.slot() == b.targetSlot()) return Optional.of(SlotDecoration.highlight(DONE));
            for (Dial dial : session(b).dials) {
                if (dial.slot != item.slot()) continue;
                if (!settings.get(SLOT_TEXT)) {
                    return highlight && dial.done() ? Optional.of(SlotDecoration.highlight(DONE)) : Optional.empty();
                }
                return Optional.of(new SlotDecoration(Optional.of(dial.text()), dial.done() ? 0x3adf86 : 0xffffff,
                        highlight && dial.done() ? OptionalInt.of(DONE) : OptionalInt.empty()));
            }
        }
        return Optional.empty();
    }
}
