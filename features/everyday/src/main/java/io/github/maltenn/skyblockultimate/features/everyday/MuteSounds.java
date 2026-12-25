package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.ListEditor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** The sounds just heard, each to turn down or mute ({@code /sbu mute}). Our features still hear a muted sound. */
@RegisterFeature(id = "everyday.mute_sounds")
public final class MuteSounds implements Feature, ModCommands.Command {
    public static final Setting<String> RULES = Setting.text("everyday.mute_sounds.rules", "");
    private static final AcrossWarps<HeardSounds> HEARD = new AcrossWarps<>(HeardSounds::new);

    private final List<Subscription> levels = new ArrayList<>();
    private Settings settings;
    private Sounds sounds;
    private Alerts alerts;
    private ListEditor editor;
    private InstantSource clock;
    private HeardSounds heard;
    private String island = "";

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        sounds = context.service(Sounds.class);
        editor = context.service(ListEditor.class);
        clock = context.service(InstantSource.class);
        Values values = context.service(Values.class);
        heard = HEARD.of(values);
        island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        context.own(sounds.watchAll());
        context.on(SoundHeard.class, sound -> {
            // Menus and our own alerts play without a place. They have their own switches.
            if (!sound.relative()) heard.hear(sound, island);
        });
        context.own(this::close);
        context.own(values.observe(SkyblockValues.ISLAND, next -> {
            island = Islands.id(next.orElse(""));
            apply();
        }));
        context.own(settings.onChange(RULES, ignored -> apply()));
        context.own(context.service(ModCommands.class).add(context.featureId(), "mute", this));
        apply();
    }

    private void close() {
        levels.forEach(Subscription::close);
        levels.clear();
    }

    private void apply() {
        close();
        for (var rule : SoundRule.parse(settings.get(RULES))) {
            if (rule.on(island)) levels.add(sounds.quiet(rule.level()));
        }
    }

    @Override
    public List<String> suggest(String typed) {
        return List.of("edit", "list", "reset");
    }

    @Override
    public String run(String input) {
        switch (input) {
            case "", "edit" -> {
                long now = clock.millis();
                if (!editor.open(new MuteList(settings, heard.recent(now), now, alerts::play))) {
                    throw new IllegalArgumentException("The editor cannot open here");
                }
                return sounds.quietAvailable() ? "" : "Sounds cannot be changed in this game version";
            }
            case "list" -> {
                var rules = SoundRule.parse(settings.get(RULES));
                return rules.isEmpty() ? "No sound is turned down" : rules.stream().map(rule -> SoundRule.name(rule.id())
                        + " · " + SoundRule.loudness(rule.percent())
                        + (rule.island().isEmpty() ? "" : " · " + SoundRule.words(rule.island())))
                        .collect(Collectors.joining("\n"));
            }
            case "reset" -> {
                int count = SoundRule.parse(settings.get(RULES)).size();
                if (count > 0) return "This deletes " + (count == 1 ? "your 1 sound setting" : "all " + count + " sound settings")
                        + ". To do it: /sbu mute reset confirm";
                settings.reset(RULES);
                return "Every sound plays as usual";
            }
            case "reset confirm" -> {
                settings.reset(RULES);
                return "Every sound plays as usual";
            }
            default -> throw new IllegalArgumentException("Pick from the sounds you just heard with /sbu mute");
        }
    }
}
