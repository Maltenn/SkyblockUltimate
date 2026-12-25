package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.api.skyblock.QuiverHistory;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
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
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "everyday.quiver")
public final class Quiver implements Feature {
    private static final long FULL = 2880;
    /** The last hotbar slot shows the arrows while a bow is held, as a stack of 64 at most. */
    private static final int ARROW_SLOT = 8;
    public static final Setting<Long> WARN = Setting.wholeNumber("everyday.quiver.warn_at", 200, 0, FULL);
    public static final Setting<Long> MINUTES = Setting.wholeNumber("everyday.quiver.warn_minutes", 5, 0, 120);
    public static final Setting<String> SHOW = Setting.choice("everyday.quiver.show", "bow_held",
            "always", "bow_in_inventory", "bow_held");
    public static final Setting<Boolean> SLOT = Setting.toggle("everyday.quiver.slot", true);
    public static final ValueKey<String> TYPE = ValueKey.of("quiver.arrow_type", String.class);
    public static final ValueKey<Long> ARROWS = ValueKey.of("quiver.arrows", Long.class);
    public static final ValueKey<Double> PERCENT = ValueKey.of("quiver.percent", Double.class);
    public static final ValueKey<Double> RATE = ValueKey.of("quiver.arrows_per_minute", Double.class);
    public static final ValueKey<Double> ETA = ValueKey.of("quiver.minutes_left", Double.class);
    private static final ValueKey<Boolean> VISIBLE = ValueKey.of("quiver.visible", Boolean.class);
    private static final Id LOW = Id.of("quiver.low");

    private final Map<String, Long> counts = new HashMap<>();
    /** Warnings by profile key. The name key and the ID of one profile share a map. */
    private static final class Warnings {
        final Map<String, Map<String, Double>> profiles = new HashMap<>();
        Map<String, Double> latest;
    }

    private static final AcrossWarps<Warnings> WARNINGS = new AcrossWarps<>(Warnings::new);
    private Warnings warnings;
    // Before the profile line arrives this is the last profile's map, so slot 9 cannot repeat a warning.
    private Map<String, Double> warned;
    private boolean firstProfile;
    /** The number for the arrow slot. That slot is drawn every frame, so it is made when the count changes. */
    private Optional<SlotDecoration> mark = Optional.empty();
    private final QuiverRate shooting = new QuiverRate();
    private String selected = "";
    private String profile;
    private boolean identifiedById;
    private boolean observed;
    private boolean cleared;
    private InstantSource clock;
    private QuiverHistory history;
    private Alerts alerts;
    private Triggers triggers;
    private Settings settings;
    private ValuePublisher<String> type;
    private ValuePublisher<Long> arrows;
    private ValuePublisher<Double> percent;
    private ValuePublisher<Double> rate;
    private ValuePublisher<Double> eta;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        warnings = WARNINGS.of(values);
        firstProfile = warnings.latest == null;
        warned = firstProfile ? new HashMap<>() : warnings.latest;
        warnings.latest = warned;
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        history = context.service(QuiverHistory.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        type = context.own(values.publish(TYPE));
        arrows = context.own(values.publish(ARROWS));
        percent = context.own(values.publish(PERCENT));
        rate = context.own(values.publish(RATE));
        eta = context.own(values.publish(ETA));
        identifiedById = values.get(SkyblockValues.PROFILE_ID).isPresent();
        Profiles.key(values).ifPresent(this::identify);
        context.on(ProfileChanged.class, change -> {
            String networkKey = Profiles.nameKey(values, change.current());
            if (change.previous().isPresent()) {
                identifiedById = false;
                restore(networkKey);
            } else if (profile == null) identify(networkKey);
        });
        // A late network signal can change the fallback before the ID arrives.
        context.own(values.observe(SkyblockValues.ALPHA, network -> {
            if (network.orElse(false) && values.get(SkyblockValues.PROFILE_ID).isEmpty()) {
                Profiles.key(values).ifPresent(this::restore);
            }
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(key -> {
            if (identifiedById) restore(key);
            else identify(key);
            identifiedById = true;
        })));
        context.own(values.observe(SkyblockValues.QUIVER_ITEM, item -> item.ifPresent(this::lore)));
        context.on(MenuChanged.class, change -> change.menu().ifPresent(this::menu));
        context.service(SkyblockState.class).menu().ifPresent(this::menu);
        values.get(SkyblockValues.QUIVER_ITEM).ifPresent(this::lore);
        chat(context);
        context.own(triggers.listen(Id.of("dungeon.run_finished"), fields -> check(true)));
        context.own(triggers.listen(Id.of("kuudra.run_done"), fields -> check(true)));
        context.own(settings.onChange(SLOT, on -> mark()));
        context.own(settings.onChange(WARN, limit -> mark()));
        context.own(context.service(SlotOverlays.class).addPlayerSlots(context.featureId(), (slot, item, surface) ->
                slot == ARROW_SLOT && item.isPresent() && item.get().attribute("quiver_arrow").isPresent() ? mark : Optional.empty()));
        context.scheduler().every(20, this::updateRate);
        widget(context, values);
    }

    private void widget(FeatureContext context, Values values) {
        InventoryQuery inventory = context.service(InventoryQuery.class);
        var visible = context.own(values.publish(VISIBLE));
        Runnable refresh = () -> visible.set(settings.get(SHOW).equals("always")
                || values.get(SkyblockValues.HELD_ITEM).filter(Quiver::bow).isPresent()
                || settings.get(SHOW).equals("bow_in_inventory") && inventory.contains(Quiver::bow));
        context.own(values.observe(SkyblockValues.HELD_ITEM, held -> refresh.run()));
        context.own(settings.onChange(SHOW, mode -> refresh.run()));
        context.scheduler().every(10, () -> {
            if (settings.get(SHOW).equals("bow_in_inventory")) refresh.run();
        });
        refresh.run();
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.quiver").hiddenByDefault()
                .name("Quiver").placement(Placement.below(Id.of("everyday.pet"), 4)).show(Show.ALWAYS).rows(1)
                .content(Quiver::content).preview(VISIBLE, true).preview(TYPE, "Flint Arrow")
                .preview(ARROWS, 1234L).preview(PERCENT, 42.85).preview(ETA, 6.0).build()));
    }

    private static boolean bow(SkyblockItem item) {
        if (item.id().equals("BOSS_SPIRIT_BOW") || item.id().equals("CRYPT_BOW")) return false;
        return item.type().equals("BOW") || item.type().endsWith(" BOW") || item.type().endsWith("SHORTBOW");
    }

    private void chat(FeatureContext context) {
        ChatPatterns chat = context.service(ChatPatterns.class);
        Id owner = context.featureId();
        context.own(chat.on(owner, QuiverPatterns.SELECT, m -> select(m.group("type"))));
        context.own(chat.on(owner, QuiverPatterns.RESET, m -> select("")));
        context.own(chat.on(owner, QuiverPatterns.ADD, m -> add(m.group("type"), m.number("count"))));
        context.own(chat.on(owner, QuiverPatterns.FORGE, m -> add(m.group("type"), m.number("count"))));
        context.own(chat.on(owner, QuiverPatterns.FILL, m -> {
            if (!selected.isEmpty()) add(selected, m.number("count"));
        }));
        context.own(chat.on(owner, QuiverPatterns.OUT, m -> replace(m.group("type"), 0)));
        context.own(chat.on(owner, QuiverPatterns.CLEAR, m -> {
            cleared = true;
            counts.clear();
            if (selected.isEmpty()) selected = "Arrow";
            replace(selected, 0);
        }));
        context.own(chat.on(owner, QuiverPatterns.LOW, m -> server(m.number("count"))));
        context.own(chat.on(owner, QuiverPatterns.EMPTY, m -> server(0)));
    }

    /** A real switch arms every warning again. */
    private void restore(String key) {
        warned = new HashMap<>();
        load(key);
    }

    private void load(String key) {
        profile = key;
        warnings.profiles.put(key, warned);
        warnings.latest = warned;
        observed = false;
        cleared = false;
        counts.clear();
        shooting.reset();
        selected = "";
        history.last(key).ifPresent(snapshot -> {
            selected = snapshot.selected();
            counts.putAll(snapshot.counts());
        });
        publish();
    }

    private void identify(String key) {
        var known = warnings.profiles.get(key);
        if (known != null) warned = known;
        else if (profile == null && !firstProfile) warned = new HashMap<>();
        if (!observed) load(key);
        else {
            warnings.profiles.put(key, warned);
            warnings.latest = warned;
            // Slot 9 may arrive before the profile line. Keep unseen types from disk.
            if (!cleared) history.last(key).ifPresent(snapshot -> snapshot.counts().forEach(counts::putIfAbsent));
            profile = key;
            save();
            publish();
        }
    }

    private void save() {
        observed = true;
        if (profile != null) history.remember(profile, new QuiverHistory.Snapshot(selected, counts));
    }

    private void lore(SkyblockItem item) {
        QuiverPatterns.read(item, selected).ifPresent(reading -> {
            if (!selected.equals(reading.type())) shooting.reset();
            if (selected.equals("Arrow") && !selected.equals(reading.type())) {
                // A server warning can precede the first named reading.
                Long previous = counts.remove(selected);
                Double limit = warned.remove(selected);
                if (previous != null) counts.put(reading.type(), previous);
                if (limit != null) warned.put(reading.type(), limit);
            }
            selected = reading.type();
            shooting.observe(clock.millis(), reading.count());
            put(selected, reading.count());
            changed();
        });
    }

    private void menu(Menu menu) {
        if (!menu.type().equals("quiver")) return;
        Map<String, Long> page = new HashMap<>();
        for (var slot : menu.items()) {
            if (QuiverPatterns.NAME.compiled().matcher(slot.name()).matches()) {
                page.merge(slot.name(), (long) slot.count(), Long::sum);
            }
        }
        if (page.isEmpty()) return;
        if (selected.isEmpty() && page.size() == 1 && menu.titleDetail().isEmpty()) {
            selected = page.keySet().iterator().next();
        }
        if (page.containsKey(selected) && !page.get(selected).equals(counts.get(selected))) shooting.reset();
        page.forEach(this::put);
        changed();
    }

    private void select(String name) {
        if (!selected.equals(name)) shooting.reset();
        selected = name;
        changed();
    }

    private void add(String name, long amount) {
        replace(name, counts.getOrDefault(name, 0L) + amount);
    }

    private void replace(String name, long count) {
        if (selected.isEmpty()) selected = name;
        if (selected.equals(name)) shooting.reset();
        put(name, count);
        changed();
    }

    private void put(String name, long count) {
        long bounded = Math.min(FULL, count);
        Long old = counts.put(name, bounded);
        // Remember the time threshold in arrows so going idle cannot re-arm it.
        if (old != null && bounded > old && bounded > warned.getOrDefault(name, Double.MAX_VALUE)) {
            warned.remove(name);
        }
    }

    private void changed() {
        save();
        publish();
        check(false);
    }

    private void publish() {
        if (selected.isEmpty()) type.clear();
        else type.set(selected);
        Long count = counts.get(selected);
        if (count == null) {
            arrows.clear();
            percent.clear();
        } else {
            arrows.set(count);
            percent.set(count * 100.0 / FULL);
        }
        mark();
        updateRate();
    }

    private void mark() {
        Long count = settings.get(SLOT) ? counts.get(selected) : null;
        mark = count == null ? Optional.empty() : Optional.of(SlotDecoration.text(
                count < 1000 ? Long.toString(count) : String.format(Locale.US, "%.1fk", Math.floor(count / 100.0) / 10),
                count <= settings.get(WARN) ? 0xFF5555 : 0xFFFFFF));
    }

    private void updateRate() {
        Long count = counts.get(selected);
        double speed = shooting.perMinute(clock.millis());
        if (speed > 0 && count != null) {
            rate.set(speed);
            eta.set(count / speed);
        } else {
            rate.clear();
            eta.clear();
        }
    }

    private void check(boolean reminder) {
        Long count = counts.get(selected);
        if (count == null || !reminder && warned.containsKey(selected)) return;
        double speed = shooting.perMinute(clock.millis());
        double threshold = Math.max(settings.get(WARN), settings.get(MINUTES) * speed);
        if (threshold <= 0 || count > threshold) return;
        warned.putIfAbsent(selected, Math.min(FULL - 1, threshold));
        alerts.notice("minecraft:arrow", "Quiver low (" + count + " left)", 2);
        alerts.sound(Alerts.Sound.BELL);
        fire(count, speed);
    }

    private void server(long count) {
        if (selected.isEmpty()) selected = "Arrow";
        shooting.reset();
        put(selected, count);
        save();
        publish();
        if (warned.putIfAbsent(selected, (double) count) == null) fire(count, 0);
    }

    private void fire(long count, double speed) {
        triggers.fire(LOW, Map.of("type", selected, "arrows", count, "minutes_left", speed > 0 ? count / speed : -1.0));
    }

    static Element content(ValueReader reader) {
        if (!reader.get(VISIBLE).orElse(false) || reader.get(ARROWS).isEmpty()) return Element.EMPTY;
        String label = String.format(Locale.US, "%,d %s", reader.get(ARROWS).orElseThrow(), reader.get(TYPE).orElse("Arrow"));
        String estimate = reader.get(ETA).map(n -> "~" + Math.round(n) + "m left").orElse("");
        return Ui.card(Ui.header(label, Ui.value(estimate, Tone.ACCENT)),
                List.of(Ui.meter((float) (reader.get(PERCENT).orElse(0.0) / 100), Tone.ACCENT)));
    }
}
