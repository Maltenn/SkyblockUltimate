package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Rare sea creature alerts (roadmap area 8): a title and a sound when a rare sea creature is
 * caught, one chat pattern per creature so each can be corrected from the data repository. Keeps a
 * per-profile count of each rare catch ({@code fishing.rare_catches}) and fires
 * {@code fishing.rare_catch} with the field {@code creature}.
 */
@RegisterFeature(id = "fishing.sea_creatures")
public final class SeaCreatureAlerts implements Feature {
    public static final Setting<Boolean> TITLE = Setting.toggle("fishing.sea_creatures.title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("fishing.sea_creatures.sound", true);
    public static final Setting<String> ONLY = Setting.text("fishing.sea_creatures.creatures", "").more();
    public static final ValueKey<Long> RARE_CATCHES = ValueKey.of("fishing.rare_catches", Long.class);
    public static final Id TRACKER = Id.of("sea_creatures");

    /** One rare creature and its catch message. */
    public record Creature(String name, TextPattern pattern) {
    }

    /**
     * Source: Feesh SeaCreatures.kt, Skyblocker SeaCreature.java, SkyHanni-REPO SeaCreatures (in Skysoft
     * sea_creature_catches.json); OBSERVED. Sea Emperor and the alternate lines no reference has: no reference;
     * UNVERIFIED (Feesh RareCatchAlert.kt maps "The Sea Emperor" to The Loch Emperor, so it may be gone)
     */
    public static final List<Creature> CREATURES = SeaCreatureCatalog.all().stream()
            .filter(SeaCreatureCatalog.Species::rare)
            .map(s -> new Creature(s.name(), SeaCreatureSpecies.pattern("chat.fishing.", s)))
            .toList();

    private Alerts alerts;
    private Settings settings;
    private CreaturePick pick = CreaturePick.NONE;

    @Override
    public void activate(FeatureContext context) {
        ChatPatterns chat = context.service(ChatPatterns.class);
        alerts = context.service(Alerts.class);
        settings = context.service(Settings.class);
        Triggers triggers = context.service(Triggers.class);
        Tracker tracker = context.service(Trackers.class).tracker(TRACKER);
        ValuePublisher<Long> count = context.own(context.service(Values.class).publish(RARE_CATCHES));
        context.own(context.service(Values.class).observe(SkyblockValues.PROFILE_ID,
                ignored -> count.set(Math.round(tracker.total("rare")))));
        count.set(Math.round(tracker.total("rare")));
        var clock = context.service(InstantSource.class);
        var counter = new SpeciesCounter();
        SeaCreatureSpecies.pair(context, counter, clock);
        for (Creature creature : CREATURES) {
            var species = SeaCreatureCatalog.byName(creature.name()).orElseThrow();
            context.own(chat.on(context.featureId(), creature.pattern(), m -> {
                tracker.add("rare", 1);
                count.set(Math.round(tracker.total("rare")));
                triggers.fire(Id.of("fishing.rare_catch"), Map.of("creature", creature.name()));
                int caught = counter.count(clock.instant(), m.group("double") != null, true);
                if (pick.listed() ? pick.wants(species) : !pick.skips(species)) alert(creature.name(), caught);
            }));
        }
        // The others are only listened to while one of them is on the list.
        var common = new ArrayList<Subscription>();
        Runnable choose = () -> {
            common.forEach(Subscription::close);
            common.clear();
            pick = CreaturePick.of(settings.get(ONLY));
            if (!pick.listed()) return;
            SeaCreatureSpecies.PATTERNS.forEach((species, pattern) -> {
                if (species.rare() || !pick.wants(species)) return;
                common.add(chat.on(context.featureId(), pattern, m -> alert(species.name(),
                        counter.count(clock.instant(), m.group("double") != null, true))));
            });
        };
        context.own((Subscription) () -> common.forEach(Subscription::close));
        context.own(settings.onChange(ONLY, ignored -> choose.run()));
        choose.run();
    }

    private void alert(String name, int caught) {
        if (settings.get(TITLE)) alerts.notice("minecraft:prismarine_crystals", (caught > 1 ? caught + "× " : "") + name + "!", 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.MOB);
    }
}
