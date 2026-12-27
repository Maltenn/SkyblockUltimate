package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedListener;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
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
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongConsumer;

/**
 * The selected arrows and how many the quiver holds, as {@code quiver.*}, from the last hotbar slot, the quiver menu
 * and chat. The Kuudra check and scoreboard lines read them, so they do not depend on the quiver's switch. Warns only
 * while {@link Quiver} is on.
 */
public final class QuiverReading implements Feature {
    public static final SharedReading<QuiverReading> READING = new SharedReading<>(QuiverReading::new);
    /** Who says that arrows run low: there while the quiver feature is on. */
    static final SharedListener<LongConsumer> WARN = new SharedListener<>();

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
    private final QuiverRate shooting = new QuiverRate();
    private String selected = "";
    private String profile;
    private boolean identifiedById;
    private boolean observed;
    private boolean cleared;
    private Values values;
    private InstantSource clock;
    private QuiverHistory history;
    private Triggers triggers;
    private Settings settings;
    private ValuePublisher<String> type;
    private ValuePublisher<Long> arrows;
    private ValuePublisher<Double> percent;
    private ValuePublisher<Double> rate;
    private ValuePublisher<Double> eta;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        warnings = WARNINGS.of(values);
        firstProfile = warnings.latest == null;
        warned = firstProfile ? new HashMap<>() : warnings.latest;
        warnings.latest = warned;
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        history = context.service(QuiverHistory.class);
        triggers = context.service(Triggers.class);
        type = context.own(values.publish(Quiver.TYPE));
        arrows = context.own(values.publish(Quiver.ARROWS));
        percent = context.own(values.publish(Quiver.PERCENT));
        rate = context.own(values.publish(Quiver.RATE));
        eta = context.own(values.publish(Quiver.ETA));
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
        context.scheduler().every(20, this::updateRate);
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
        long bounded = Math.min(Quiver.FULL, count);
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
            percent.set(count * 100.0 / Quiver.FULL);
        }
        updateRate();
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

    void check(boolean reminder) {
        LongConsumer warn = WARN.of(values).orElse(null);
        if (warn == null) return;
        Long count = counts.get(selected);
        if (count == null || !reminder && warned.containsKey(selected)) return;
        double speed = shooting.perMinute(clock.millis());
        double threshold = Math.max(settings.get(Quiver.WARN), settings.get(Quiver.MINUTES) * speed);
        if (threshold <= 0 || count > threshold) return;
        warned.putIfAbsent(selected, Math.min(Quiver.FULL - 1, threshold));
        warn.accept(count);
        fire(count, speed);
    }

    private void server(long count) {
        if (selected.isEmpty()) selected = "Arrow";
        shooting.reset();
        put(selected, count);
        save();
        publish();
        if (WARN.of(values).isPresent() && warned.putIfAbsent(selected, (double) count) == null) fire(count, 0);
    }

    private void fire(long count, double speed) {
        triggers.fire(Quiver.LOW, Map.of("type", selected, "arrows", count, "minutes_left", speed > 0 ? count / speed : -1.0));
    }
}
