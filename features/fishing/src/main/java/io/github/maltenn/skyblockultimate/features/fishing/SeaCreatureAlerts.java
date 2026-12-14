package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Map;

/**
 * Rare sea creature alerts (roadmap area 8): a title and a sound when a rare sea creature is
 * caught, one chat pattern per creature so each can be corrected from the data repository. Keeps a
 * per-profile count of each rare catch ({@code fishing.rare_catches}) and fires
 * {@code fishing.rare_catch} with the field {@code creature}.
 *
 * <p>Unverified wording: the catch messages come from the wiki and the reference mods.
 */
@RegisterFeature(id = "fishing.sea_creatures")
public final class SeaCreatureAlerts implements Feature {
    public static final Setting<Boolean> TITLE = Setting.toggle("fishing.sea_creatures.title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("fishing.sea_creatures.sound", true);
    public static final ValueKey<Long> RARE_CATCHES = ValueKey.of("fishing.rare_catches", Long.class);
    public static final Id TRACKER = Id.of("sea_creatures");

    /** One rare creature and its catch message. */
    public record Creature(String name, TextPattern pattern) {
    }

    public static final List<Creature> CREATURES = List.of(
            creature("Water Hydra", "water_hydra", "The Water Hydra has come to test your strength."),
            creature("Sea Emperor", "sea_emperor", "The Sea Emperor arises from the depths."),
            creature("Great White Shark", "great_white_shark",
                    "Hide no longer, a Great White Shark has tracked your scent to the shore."),
            creature("Phantom Fisher", "phantom_fisher", "The spirit of a long lost Phantom Fisher has come to haunt you."),
            creature("Grim Reaper", "grim_reaper", "This can't be! The manifestation of death himself!"),
            creature("Yeti", "yeti", "What is this creature!?"),
            creature("Reindrake", "reindrake", "A Reindrake forms from the depths."),
            creature("Thunder", "thunder", "You hear a massive rumble as Thunder emerges."),
            creature("Lord Jawbus", "lord_jawbus", "You have angered a legendary creature... Lord Jawbus has arrived."),
            creature("Plhlegblast", "plhlegblast", "WOAH! A Plhlegblast appeared."),
            creature("Ragnarok", "ragnarok", "The sky darkens and the air thickens. The end times are upon us: Ragnarok is here."),
            creature("Abyssal Miner", "abyssal_miner", "An Abyssal Miner breaks out of the water!"),
            creature("Fiery Scuttler", "fiery_scuttler", "A Fiery Scuttler inconspicuously waddles up to you, friends in tow."));

    private static Creature creature(String name, String key, String message) {
        String quoted = java.util.regex.Pattern.quote(message);
        // "Double Hook!" can come in front when two creatures are caught at once.
        return new Creature(name, TextPattern.anchored("chat.fishing." + key, message,
                "(?:Double Hook! )?" + quoted, message, "Double Hook! " + message));
    }

    @Override
    public void activate(FeatureContext context) {
        ChatPatterns chat = context.service(ChatPatterns.class);
        Alerts alerts = context.service(Alerts.class);
        Settings settings = context.service(Settings.class);
        Triggers triggers = context.service(Triggers.class);
        Tracker tracker = context.service(Trackers.class).tracker(TRACKER);
        ValuePublisher<Long> count = context.own(context.service(Values.class).publish(RARE_CATCHES));
        count.set(Math.round(tracker.total("rare")));
        for (Creature creature : CREATURES) {
            context.own(chat.on(context.featureId(), creature.pattern(), m -> {
                tracker.add("rare", 1);
                count.set(Math.round(tracker.total("rare")));
                triggers.fire(Id.of("fishing.rare_catch"), Map.of("creature", creature.name()));
                if (settings.get(TITLE)) {
                    alerts.title(creature.name() + "!", 3);
                }
                if (settings.get(SOUND)) {
                    alerts.sound(Alerts.Sound.BELL);
                }
            }));
        }
    }
}
