package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Accessory Power, the power stone and the tuning points as {@code accessory.*}, read from their menus and chat and
 * kept per profile. Power Stones, Stats Tuning, the accessory helper, Diana gear and the profile viewer read them, so
 * they do not depend on the Accessory Power switch. Fires {@code accessory.power_changed},
 * {@code accessory.magical_power_changed}, {@code accessory.tuning_point_gained} and, once per profile,
 * {@code accessory.tuning_unassigned}.
 */
public final class AccessoryReading implements Feature {
    public static final SharedReading<AccessoryReading> READING = new SharedReading<>(AccessoryReading::new);
    static final Id UNASSIGNED_EVENT = Id.of("accessory.tuning_unassigned");
    /** Kept under the name of the feature it came from, with everything players saved there. */
    private static final Id SAVED = Id.of("everyday.magical_power");

    private static final AcrossWarps<Set<String>> WARNED = new AcrossWarps<>(HashSet::new);
    /** Profiles whose power was read in this game: the next reading can be compared, also after a warp. */
    private static final AcrossWarps<Set<String>> READ = new AcrossWarps<>(HashSet::new);
    private Set<String> warned;
    private Set<String> read;
    // Until the profile id arrives, keep changes (including removals) away from the previous tracker.
    private final Map<String, String> pending = new HashMap<>();
    private String profile;
    private Tracker tracker;
    /** Contacts on the Abiphone, or null while it was not opened. An Abicase gives half as much Accessory Power. */
    private Long contacts;
    private Values values;
    private InstantSource clock;
    private Triggers triggers;
    private Long lastMp;
    private boolean liveBaseline;
    private String lastPower;
    private Long readAt;
    private Long points;
    private Long free;
    private Map<String, Long> split = Map.of();
    private boolean stale;

    private ValuePublisher<Long> mpValue;
    private ValuePublisher<String> powerValue;
    private ValuePublisher<Double> multiplierValue;
    private ValuePublisher<Long> pointsValue;
    private ValuePublisher<Long> unassignedValue;
    private ValuePublisher<Boolean> exactValue;
    private ValuePublisher<String> tuningValue;
    private ValuePublisher<Boolean> staleValue;
    private ValuePublisher<Long> nextValue;
    private ValuePublisher<Double> ageValue;

    @Override
    public void activate(FeatureContext context) {
        Id owner = context.featureId();
        tracker = context.service(Trackers.class).tracker(SAVED);
        values = context.service(Values.class);
        warned = WARNED.of(values);
        read = READ.of(values);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        mpValue = context.own(values.publish(MagicalPower.MP));
        powerValue = context.own(values.publish(MagicalPower.POWER));
        multiplierValue = context.own(values.publish(MagicalPower.MULTIPLIER));
        pointsValue = context.own(values.publish(MagicalPower.POINTS));
        unassignedValue = context.own(values.publish(MagicalPower.UNASSIGNED));
        exactValue = context.own(values.publish(MagicalPower.EXACT));
        tuningValue = context.own(values.publish(MagicalPower.TUNING));
        staleValue = context.own(values.publish(MagicalPower.STALE));
        nextValue = context.own(values.publish(MagicalPower.NEXT));
        ageValue = context.own(values.publish(MagicalPower.AGE));
        identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent() && profile == null) identify(null);
        });
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::menu));
        context.service(SkyblockState.class).menu().ifPresent(this::menu);
        context.scheduler().every(20, this::age);

        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, MagicalPowerPatterns.PICK, m -> select(m.group("power"))));
        context.own(chat.on(owner, MagicalPowerPatterns.SET, m -> select(m.group("power"))));
        context.own(chat.on(owner, MagicalPowerPatterns.AUTO, m -> {
            stale = true;
            save("stale", true);
            free = null;
            save("unassigned", null);
            publish();
        }));
    }

    /** Contacts on the Abiphone, or null while it was not opened. */
    Long contacts() {
        return contacts;
    }

    private void save(String key, Object value) {
        if (profile == null) pending.put(key, value == null ? null : value.toString());
        else if (value == null) tracker.removeLabel(key);
        else tracker.setLabel(key, value.toString());
    }

    private Long number(String key) {
        if (profile == null) return null;
        try {
            long value = Long.parseLong(tracker.label(key).orElse("-1"));
            return value < 0 ? null : value;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private void identify(String id) {
        profile = id;
        if (id != null && pending.containsKey("mp")) read.add(id);
        liveBaseline = id != null && read.contains(id);
        if (id != null) pending.forEach(this::save);
        pending.clear();
        lastMp = number("mp");
        readAt = number("read_at");
        points = number("points");
        free = number("unassigned");
        contacts = number("contacts");
        lastPower = id == null ? null : tracker.label("power").orElse(null);
        stale = id != null && tracker.label("stale").isPresent();
        split = id == null ? Map.of() : decode(tracker.label("tuning").orElse(""));
        publish();
    }

    private static Map<String, Long> decode(String encoded) {
        Map<String, Long> result = new TreeMap<>();
        for (String pair : encoded.split(",", -1)) {
            // Never estimate free points from a partially corrupt split.
            if (!pair.matches("[a-z]+(?:_[a-z]+)*=[0-9]{1,12}")) return Map.of();
            int i = pair.indexOf('=');
            if (result.put(pair.substring(0, i), Long.valueOf(pair.substring(i + 1))) != null) return Map.of();
        }
        return result;
    }

    private void select(String power) {
        String previous = lastPower;
        lastPower = power;
        save("power", power);
        publish();
        powerChanged(previous);
    }

    private void powerChanged(String previous) {
        if (previous != null && lastPower != null && !previous.equals(lastPower)) {
            triggers.fire(Id.of("accessory.power_changed"), Map.of("previous", previous, "name", lastPower));
        }
    }

    private void menu(Menu menu) {
        Long counted = MagicalPowerPatterns.contacts(menu);
        if (counted != null && !counted.equals(contacts)) {
            contacts = counted;
            save("contacts", contacts);
        }
        var r = MagicalPowerPatterns.read(menu);
        if (r == null) return;
        Long previous = lastMp;
        boolean compare = liveBaseline;
        String oldPower = lastPower;
        boolean dungeon = values.get(SkyblockValues.ISLAND).filter("dungeon"::equals).isPresent();
        if (r.mp() != null && !dungeon) {
            liveBaseline = true;
            if (profile != null) read.add(profile);
            lastMp = r.mp();
            readAt = clock.millis();
            save("mp", lastMp);
            save("read_at", readAt);
            points = PowerMath.tuningPoints(lastMp);
            save("points", points);
            if (!lastMp.equals(previous)) free = null;
        }
        if (r.power() != null || r.locked() && !dungeon) {
            lastPower = r.power();
            save("power", lastPower);
            if (menu.type().equals("loadouts") && oldPower != null && !oldPower.equals(lastPower) && !split.isEmpty()) {
                // The loadout brought its own tuning too, which this menu does not split by stat.
                stale = true;
                save("stale", true);
                free = null;
                save("unassigned", null);
            }
        }
        if (r.points() != null && !dungeon) {
            if (!r.points().equals(points)) free = null;
            points = r.points();
            save("points", points);
        }
        if (r.split() != null) {
            split = r.split();
            stale = false;
            save("stale", null);
            save("tuning", split.entrySet().stream().map(Map.Entry::toString).collect(Collectors.joining(",")));
            free = null;
        }
        if (r.free() != null && !dungeon) free = r.free();
        if (r.split() != null || !dungeon && (r.free() != null || r.mp() != null || r.points() != null)) {
            save("unassigned", free);
        }
        publish();
        powerChanged(oldPower);
        if (compare && previous != null && !previous.equals(lastMp)) {
            triggers.fire(Id.of("accessory.magical_power_changed"),
                    Map.of("previous", previous, "current", lastMp, "delta", lastMp - previous));
            long gained = PowerMath.tuningPoints(lastMp) - PowerMath.tuningPoints(previous);
            if (gained > 0) triggers.fire(Id.of("accessory.tuning_point_gained"),
                    Map.of("points", gained, "unassigned", values.get(MagicalPower.UNASSIGNED).orElse(-1L)));
        }
    }

    private static <T> void update(ValuePublisher<T> publisher, T value) {
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private void age() {
        if (readAt == null) ageValue.clear();
        else ageValue.set(Math.max(0, clock.millis() - readAt) / 3_600_000.0);
    }

    private void publish() {
        update(mpValue, lastMp);
        update(powerValue, lastPower);
        update(pointsValue, points);
        update(multiplierValue, lastMp == null ? null : PowerMath.multiplier(lastMp));
        update(nextValue, lastMp == null ? null : PowerMath.toNextPoint(lastMp));
        age();
        update(staleValue, stale || !split.isEmpty() ? stale : null);
        String summary = split.entrySet().stream().filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(e -> e.getValue() + " " + display(e.getKey())).collect(Collectors.joining(", "));
        update(tuningValue, split.isEmpty() ? null : summary);
        Long remaining = free;
        if (remaining == null && lastMp != null && !split.isEmpty() && !stale) {
            long assigned = split.values().stream().mapToLong(Long::longValue).sum();
            remaining = Math.max(0, PowerMath.tuningPoints(lastMp) - assigned);
        }
        update(unassignedValue, remaining);
        update(exactValue, remaining == null ? null : free != null);
        if (remaining != null && remaining > 0 && profile != null && warned.add(profile)) {
            triggers.fire(UNASSIGNED_EVENT, Map.of("points", remaining));
        }
    }

    private static String display(String key) {
        return java.util.Arrays.stream(key.split("_")).map(s -> Character.toUpperCase(s.charAt(0)) + s.substring(1))
                .collect(Collectors.joining(" "));
    }
}
