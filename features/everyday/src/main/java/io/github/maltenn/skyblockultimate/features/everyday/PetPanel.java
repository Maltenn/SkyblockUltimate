package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.skyblock.PetHistory;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RegisterFeature(id = "everyday.pet")
public final class PetPanel implements Feature {
    public static final ValueKey<String> NAME = ValueKey.of("pet.name", String.class);
    public static final ValueKey<Long> LEVEL = ValueKey.of("pet.level", Long.class);
    public static final ValueKey<String> RARITY = ValueKey.of("pet.rarity", String.class);
    public static final ValueKey<String> ITEM = ValueKey.of("pet.item", String.class);
    public static final ValueKey<Double> PERCENT = ValueKey.of("pet.xp_percent", Double.class);
    public static final ValueKey<Long> RATE = ValueKey.of("pet.xp_per_hour", Long.class);
    public static final ValueKey<Long> ETA = ValueKey.of("pet.next_level_seconds", Long.class);
    static final ValueKey<Boolean> MAX = ValueKey.of("pet.max", Boolean.class);
    private static final Id CHANGE = Id.of("pet.changed");
    private static final Id UP = Id.of("pet.level_up");
    private static final Id CAPPED = Id.of("pet.max_level");

    private final PetProgress progress = new PetProgress();
    private InstantSource clock;
    private PetHistory history;
    private Alerts alerts;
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
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        name = context.own(values.publish(NAME));
        level = context.own(values.publish(LEVEL));
        rarity = context.own(values.publish(RARITY));
        item = context.own(values.publish(ITEM));
        percent = context.own(values.publish(PERCENT));
        rate = context.own(values.publish(RATE));
        eta = context.own(values.publish(ETA));
        max = context.own(values.publish(MAX));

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
        context.scheduler().every(100, this::updateRate);
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.pet")
                .name("hud.everyday.pet")
                .placement(Placement.below(Id.of("everyday.coin_tracker"), 4))
                .activity(NAME, LEVEL, PERCENT)
                .rows(2)
                .content(PetPanel::content)
                .preview(NAME, "Rabbit").preview(LEVEL, 75L).preview(RARITY, "LEGENDARY")
                .preview(ITEM, "Green Bandana").preview(PERCENT, 65.2).preview(RATE, 240_000L)
                .preview(ETA, 218L).build()));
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
                triggers.fire(CAPPED, fields);
                alerts.chat(active.name() + " reached max level. Switch pets to keep earning XP.");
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

    static Element content(ValueReader reader) {
        if (reader.get(NAME).isEmpty()) {
            return Element.EMPTY;
        }
        String title = reader.get(NAME).orElseThrow() + reader.get(LEVEL).map(n -> " " + n).orElse("");
        boolean capped = reader.get(MAX).orElse(false);
        double fraction = reader.get(PERCENT).orElse(-1.0);
        long speed = reader.get(RATE).orElse(0L);
        String next = reader.get(LEVEL).map(n -> "level " + (n + 1)).orElse("next level");
        return Ui.card(Ui.header(title, capped ? Ui.value("Max level") : rarity(reader.get(RARITY).orElse(""))), List.of(
                capped || fraction < 0 ? Element.EMPTY
                        : Ui.row("To " + next, Format.shortNumber(fraction) + "%"),
                capped || fraction < 0 ? Element.EMPTY : Ui.meter((float) (fraction / 100)),
                capped || speed <= 0 ? Element.EMPTY : Ui.row("Pet XP/h", Format.shortNumber(speed)),
                capped ? Element.EMPTY : reader.get(ETA).map(s -> Ui.row("Next level in",
                        SkyblockCalendar.countdown(Duration.ofSeconds(s)))).orElse(Element.EMPTY),
                reader.get(ITEM).filter(s -> !s.isEmpty()).map(s -> Ui.row("Item", s)).orElse(Element.EMPTY)));
    }

    /** "LEGENDARY", as the game writes it, as the word "Legendary" in its rarity's colour. */
    private static Element rarity(String shouted) {
        return Rarity.parse(shouted).<Element>map(rarity -> {
            String token = rarity.name().toLowerCase(Locale.ROOT);
            String word = shouted.charAt(0) + shouted.substring(1).toLowerCase(Locale.ROOT);
            return Ui.flat(new Span(word, ColorRef.token("rarity_" + token), true));
        }).orElse(Element.EMPTY);
    }
}
