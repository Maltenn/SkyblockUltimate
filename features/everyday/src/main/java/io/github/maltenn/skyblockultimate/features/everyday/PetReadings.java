package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.skyblock.PetHistory;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.Map;

/**
 * The pet you have out, as {@code pet.*}: its name, level, item and XP rate. Diana, farming, fishing and item
 * features and the profile viewer read it, so it does not depend on the pet panel's switch.
 * Fires {@code pet.changed}, {@code pet.level_up} and {@code pet.max_level}.
 */
public final class PetReadings implements Feature {
    public static final SharedReading<PetReadings> READING = new SharedReading<>(PetReadings::new);
    private static final Id CHANGE = Id.of("pet.changed");
    private static final Id UP = Id.of("pet.level_up");

    /** The pet you have out gets a new item. Source: SkyHanni PetStoragePatterns.kt; OBSERVED */
    static final TextPattern HOLDING = TextPattern.anchored("chat.pet.item_given", "Your pet is now holding ",
            "Your pet is now holding (?<item>.+?)\\.", "Your pet is now holding Burnt Texts.",
            "Your pet is now holding Combat Exp Boost.");
    /** Source: SkyHanni PetStoragePatterns.kt; OBSERVED */
    static final TextPattern REMOVED = TextPattern.anchored("chat.pet.item_removed", " from your pet!",
            "You removed (?<item>.+?) from your pet!", "You removed Quick Claw from your pet!");

    private final PetProgress progress = new PetProgress();
    private InstantSource clock;
    private PetHistory history;
    private Triggers triggers;
    private String profile;
    private boolean identifiedById;
    private PetReading active;
    private boolean observed;
    private ValuePublisher<String> name;
    private ValuePublisher<Long> level;
    private ValuePublisher<String> rarity;
    private ValuePublisher<String> item;
    private ValuePublisher<Double> percent;
    private ValuePublisher<Long> rate;
    private ValuePublisher<Long> eta;
    private ValuePublisher<Boolean> max;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        history = context.service(PetHistory.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        name = context.own(values.publish(PetPanel.NAME));
        level = context.own(values.publish(PetPanel.LEVEL));
        rarity = context.own(values.publish(PetPanel.RARITY));
        item = context.own(values.publish(PetPanel.ITEM));
        percent = context.own(values.publish(PetPanel.PERCENT));
        rate = context.own(values.publish(PetPanel.RATE));
        eta = context.own(values.publish(PetPanel.ETA));
        max = context.own(values.publish(PetPanel.MAX));

        identifiedById = values.get(SkyblockValues.PROFILE_ID).isPresent();
        Profiles.key(values).ifPresent(this::restore);
        context.on(ProfileChanged.class, change -> {
            String networkKey = Profiles.nameKey(values, change.current());
            if (change.previous().isPresent()) {
                identifiedById = false;
                restore(networkKey);
            } else if (profile == null) {
                identify(networkKey);
            }
        });
        // A late network signal can change the fallback before the ID arrives.
        context.own(values.observe(SkyblockValues.ALPHA, network -> {
            if (network.orElse(false) && values.get(SkyblockValues.PROFILE_ID).isEmpty()) {
                Profiles.key(values).ifPresent(this::restore);
            }
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(key -> {
            if (identifiedById && !key.equals(profile)) {
                restore(key);
            } else {
                identify(key);
            }
            identifiedById = true;
        })));
        context.on(PetReading.class, this::accept);
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), HOLDING, line -> hold(line.group("item"))));
        context.own(chat.on(context.featureId(), REMOVED, line -> hold("")));
        context.scheduler().every(100, this::updateRate);
    }

    private void restore(String key) {
        profile = key;
        observed = false;
        progress.reset();
        active = history.last(key).filter(p -> !p.dismissed()).orElse(null);
        publish();
    }

    private void identify(String key) {
        if (observed) {
            // The tab list says no held item. What this profile's last reading knew of the same pet stays.
            PetReading last = history.last(key).filter(p -> !p.dismissed()).orElse(null);
            if (active != null && last != null && last.name().equals(active.name()) && !another(last, active)) {
                active = PetProgress.merge(last, active);
                publish();
            }
            profile = key;
            save();
        } else {
            restore(key);
        }
    }

    private void save() {
        if (profile != null) {
            history.remember(profile, active == null ? PetReading.identity("", 0, true) : active);
        }
    }

    private void hold(String held) {
        if (active == null) return;
        active = new PetReading(active.name(), active.level(), active.rarity(), active.xp(), active.required(),
                active.percent(), held, active.max(), false);
        observed = true;
        save();
        publish();
    }

    private void accept(PetReading fresh) {
        PetReading old = active;
        if (fresh.dismissed() && old != null && !fresh.name().isEmpty() && !old.name().equals(fresh.name())) {
            return;
        }
        observed = true;
        boolean twin = old != null && another(old, fresh);
        active = fresh.dismissed() ? null : PetProgress.merge(twin ? null : old, fresh);
        boolean changed = twin || (old == null ? active != null : active == null || !old.name().equals(active.name()));
        if (changed) {
            progress.reset();
        }
        if (active != null && (active.max() || fresh.xp() >= 0 || fresh.percent() >= 0)) {
            progress.observe(active, clock.instant());
        }
        save();
        publish();
        if (changed) {
            triggers.fire(CHANGE, Map.of("name", active == null ? "" : active.name(),
                    "previous", old == null ? "" : old.name()));
        } else if (active != null && old.level() > 0 && active.level() > old.level()) {
            Map<String, Object> fields = Map.of("name", active.name(), "level", active.level(), "previous", old.level());
            triggers.fire(UP, fields);
            if (!old.max() && active.max()) {
                triggers.fire(PetPanel.CAPPED, fields);
            }
        }
    }

    /**
     * Whether this is a second pet of the same name. Only an equip message has a bare name and level, and
     * the summoned pet itself cannot be equipped again: a new level there is another pet, not a level-up.
     */
    private static boolean another(PetReading old, PetReading fresh) {
        return !fresh.dismissed() && old.name().equals(fresh.name()) && fresh.level() != old.level() && fresh.equals(PetReading.identity(fresh.name(), fresh.level(), false));
    }

    private void publish() {
        if (active == null) {
            name.clear();
            level.clear();
            rarity.clear();
            item.clear();
            percent.clear();
            max.clear();
        } else {
            name.set(active.name());
            publishIfKnown(level, active.level() > 0 ? (long) active.level() : null);
            publishIfKnown(rarity, active.rarity() == null ? null : active.rarity().name());
            publishIfKnown(item, active.item());
            publishIfKnown(percent, active.percent() >= 0 ? active.percent() : null);
            max.set(active.max());
        }
        updateRate();
    }

    private static <T> void publishIfKnown(ValuePublisher<T> target, T value) {
        if (value == null) {
            target.clear();
        } else {
            target.set(value);
        }
    }

    private void updateRate() {
        double speed = progress.perHour(clock.instant());
        if (active == null) {
            rate.clear();
        } else {
            rate.set(Math.round(speed));
        }
        if (active != null && active.required() > 0 && active.xp() >= 0 && speed > 0) {
            eta.set(Math.max(0, Math.round((active.required() - active.xp()) * 3600 / speed)));
        } else {
            eta.clear();
        }
    }
}
