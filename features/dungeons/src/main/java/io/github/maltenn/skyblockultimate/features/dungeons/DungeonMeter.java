package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

// The meter menus can open anywhere. Only the hub and dungeon supply run events.
@RegisterFeature(id = "dungeons.rng_meter")
public final class DungeonMeter implements Feature {
    private static final TitleMatch TITLE_MATCH = new TitleMatch(MeterPatterns.TITLE);
    public static final ValueKey<String> FLOOR = ValueKey.of("dungeon.rng.floor", String.class);
    public static final ValueKey<String> DROP = ValueKey.of("dungeon.rng.drop", String.class);
    public static final ValueKey<Double> PERCENT = ValueKey.of("dungeon.rng.percent", Double.class);
    private static final AcrossWarps<Set<String>> WARNED = new AcrossWarps<>(HashSet::new);
    private final Map<Integer, SlotDecoration> marks = new HashMap<>();
    private final RunClock clock = new RunClock();
    private FeatureContext context;
    private Values values;
    private Tracker tracker;
    private ValuePublisher<String> floor;
    private ValuePublisher<String> drop;
    private ValuePublisher<Double> percent;
    private String current;
    private String viewing;
    private String finished;
    private boolean started;
    private boolean hubBaseline;
    private Subscription overlay;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        floor = context.own(values.publish(FLOOR));
        drop = context.own(values.publish(DROP));
        percent = context.own(values.publish(PERCENT));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            current = viewing = finished = null;
            started = false;
            hubBaseline = false;
            show(null);
            // Sidebar and menu came before the id: the meter is this profile's.
            if (id.isPresent()) {
                var state = context.service(SkyblockState.class);
                sidebar(DungeonText.lines(state.sidebar()));
                state.menu().ifPresent(this::menu);
            }
        }));
        context.own(this::closeOverlay);
        context.on(MenuChanged.class, e -> menu(e.menu().orElse(null)));
        context.on(SidebarChanged.class, e -> sidebar(DungeonText.lines(e.sidebar())));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), NextRunPatterns.ENTERED, m -> {
            if (is("dungeon_hub")) {
                var tier = MeterPatterns.TIER.compiled().matcher(m.group("floor"));
                if (tier.matches()) begin(tier.group("tier"), m.group("master") != null, true);
            }
        }));
        context.own(chat.on(context.featureId(), SplitCues.START, m -> {
            if (is("dungeon")) {
                started = true;
                warn();
            }
        }));
        context.own(chat.on(context.featureId(), DungeonStats.TEAM_SCORE, m -> {
            if (is("dungeon")) finished = current;
        }));
        context.own(chat.on(context.featureId(), MeterPatterns.RESELECT, m ->
                save("F" + m.group("number"), new MeterReading(m.group("drop"), -1, -1), true)));
        var state = context.service(SkyblockState.class);
        state.menu().ifPresent(this::menu);
    }

    private boolean is(String island) {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("").equals(island);
    }

    private void sidebar(List<String> lines) {
        if (is("dungeon_hub")) {
            var queue = DungeonText.find(lines, MeterPatterns.QUEUE);
            var tier = DungeonText.find(lines, MeterPatterns.TIER);
            if (queue.isPresent() && tier.isPresent()) {
                begin(tier.get().group("tier"), queue.get().group("master") != null, false);
            } else if (current != null) {
                current = null;
                show(null);
            }
            hubBaseline = !lines.isEmpty();
        } else if (is("dungeon")) {
            boolean wasRunning = clock.started();
            boolean reset = clock.update(lines);
            if (reset || current == null) {
                current = "E".equals(clock.floor()) ? null : clock.floor();
                finished = null;
                show(current);
                if (started) warn();
                started = false;
            }
            if (!wasRunning && clock.started() && clock.seconds() <= 5) warn();
        }
    }

    private void begin(String roman, boolean master, boolean entry) {
        int number = Roman.parse(roman).orElse(0);
        if (number < 1 || number > 7) return;
        String next = (master ? "M" : "F") + number;
        if (next.equals(current)) {
            if (!entry) return;
        } else {
            current = next;
            show(current);
        }
        if (entry || hubBaseline) warn();
    }

    private void warn() {
        if (current == null || !load(current).missing()) return;
        String profile = values.get(SkyblockValues.PROFILE_ID).orElseThrow();
        if (WARNED.of(values).add(profile + current)) alert(current, "missing", "Choose an RNG drop");
    }

    private void alert(String key, String reason, String line) {
        context.service(Alerts.class).line(key + " · " + line, 3);
        context.service(Triggers.class).fire(Id.of("dungeon.rng.alert"), Map.of("floor", key, "reason", reason));
    }

    private MeterReading load(String key) {
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return MeterReading.UNKNOWN;
        return tracker.label(key).map(MeterReading::decode).orElse(MeterReading.UNKNOWN);
    }

    private void save(String key, MeterReading reading, boolean reselected) {
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty() || reading.equals(MeterReading.UNKNOWN)) return;
        var old = load(key);
        // A selection-only slot can follow the overview. Reselection chat, however,
        // follows a reward and invalidates the old score.
        if (!reselected && reading.score() < 0 && old.score() >= 0) {
            reading = new MeterReading(reading.drop(), old.score(),
                    Objects.equals(old.drop(), reading.drop()) ? old.goal() : -1);
        }
        if (reading.drop() == null && old.chosen() && old.goal() == reading.goal()) {
            reading = new MeterReading(old.drop(), reading.score(), reading.goal());
        }
        if (key.equals(finished) && old.chosen() && old.progress() && old.score() < old.goal() && reading.progress()
                && reading.goal() == old.goal() && reading.score() >= reading.goal()
                && Objects.equals(old.drop(), reading.drop())) {
            finished = null;
            alert(key, "full", "RNG meter full");
        }
        if (!reading.equals(old)) tracker.setLabel(key, reading.encode());
        if (key.equals(viewing == null ? current : viewing)) show(key);
    }

    private void show(String key) {
        if (key == null) floor.clear();
        else floor.set(key);
        var reading = key == null ? MeterReading.UNKNOWN : load(key);
        if (reading.chosen()) drop.set(reading.drop());
        else drop.clear();
        if (reading.progress()) percent.set(reading.percent());
        else percent.clear();
    }

    private void closeOverlay() {
        if (overlay != null) overlay.close();
        overlay = null;
        marks.clear();
    }

    private void menu(Menu menu) {
        closeOverlay();
        if (viewing != null) {
            viewing = null;
            show(current);
        }
        if (menu == null || menu.items().isEmpty()) return;
        if (!TITLE_MATCH.test(menu.title())) return;
        var title = MeterPatterns.TITLE.compiled().matcher(menu.title());
        if (!title.matches()) return;
        boolean overview = MeterPatterns.OVERVIEW.compiled().matcher(menu.title()).matches();
        var detail = MeterPatterns.DETAIL.compiled().matcher(title.group("prefix"));
        String target = null;
        if (!overview && detail.matches()) {
            target = detail.group("floor");
            if (target == null) target = detail.group("wrapped");
            if (target == null) target = "F" + detail.group("number");
        } else if (!overview) {
            // A floor label elsewhere on the page is stronger evidence than an unknown prefix.
            for (var item : menu.items()) {
                var label = DungeonText.find(item.lore(), MeterPatterns.FLOOR);
                if (label.isEmpty()) continue;
                String key = label.get().group("floor");
                if (target != null && !target.equals(key)) return;
                target = key;
            }
        }
        for (var item : menu.items()) {
            var label = DungeonText.find(item.lore(), MeterPatterns.FLOOR);
            String key = label.isPresent() ? label.get().group("floor") : target;
            boolean icon = overview && key != null && MeterPatterns.ICON.compiled().matcher(item.name()).matches();
            var reading = MeterReading.read(item);
            if (!icon && (!reading.chosen() || key == null && !reading.progress())) continue;
            marks.put(item.slot(), reading.mark(icon ? key : null));
            // The overview prints the empty line itself. An icon without it has a drop, even if we cannot read which.
            if (icon && !reading.missing() && load(key).missing()) {
                tracker.setLabel(key, new MeterReading(null, load(key).score(), -1).encode());
            }
            if (key != null) save(key, reading, false);
        }
        viewing = target;
        if (target != null) show(target);
        if (!marks.isEmpty()) {
            overlay = context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (item, open) ->
                    open.equals(menu) ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty());
        }
    }
}
