package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "combat.enderman_sounds", islands = {"the_end", "combat_3"}, enabledByDefault = false)
public final class EndermanSounds implements Feature {
    private static final String PREFIX = "combat.enderman_sounds.";
    public static final Setting<String> CALLS = Setting.choice(PREFIX + "calls", "mute", "keep", "thin", "mute");
    public static final Setting<String> HITS = Setting.choice(PREFIX + "hits", "mute", "keep", "thin", "mute");
    public static final Setting<Long> GAP = Setting.wholeNumber(PREFIX + "gap_seconds", 3, 1, 60);
    public static final Setting<Boolean> KEEP_IN_FIGHT = Setting.toggle(PREFIX + "keep_in_fight", false);
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("enderman_sounds.active", Boolean.class);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("enderman_sounds.available", Boolean.class);

    private Values values;
    private Settings settings;
    private Sounds sounds;
    private ValuePublisher<Boolean> active, available;
    private Map<String, Integer> rules = Map.of();
    private Subscription filter;

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        active = context.own(values.publish(ACTIVE));
        available = context.own(values.publish(AVAILABLE));
        try {
            sounds = context.service(Sounds.class);
        } catch (IllegalStateException missing) {
            available.set(false);
            active.set(false);
            return;
        }
        context.own((Subscription) this::close);
        for (Setting<?> setting : List.of(CALLS, HITS, GAP, KEEP_IN_FIGHT)) {
            context.own(settings.onChange(setting, ignored -> apply()));
        }
        for (var key : List.of(SlayerTracker.BOSS, SlayerTracker.PROGRESS)) {
            context.own(values.observe(key, ignored -> {
                if (settings.get(KEEP_IN_FIGHT)) apply();
            }));
        }
        apply();
        context.scheduler().every(20, this::status);
    }

    private void status() {
        boolean ready = sounds.quietAvailable();
        available.set(ready);
        active.set(ready && filter != null);
    }

    private void close() {
        if (filter != null) filter.close();
        filter = null;
        rules = Map.of();
    }

    private boolean fighting() {
        if (!settings.get(KEEP_IN_FIGHT) || !SlayerTracker.fighting(values.get(SlayerTracker.PROGRESS).orElse(""))) {
            return false;
        }
        var tier = SlayerLevels.Tier.parse(values.get(SlayerTracker.BOSS).orElse(""));
        return tier != null && tier.line() == SlayerLevels.ENDERMAN;
    }

    private void apply() {
        var next = new HashMap<String, Integer>();
        if (!fighting()) {
            group(next, settings.get(CALLS), "ambient", "scream", "stare");
            group(next, settings.get(HITS), "hurt", "death");
        }
        if (!next.equals(rules)) {
            close();
            rules = Map.copyOf(next);
            if (!rules.isEmpty()) filter = sounds.quiet(rules);
        }
        status();
    }

    private void group(Map<String, Integer> next, String choice, String... ids) {
        if (choice.equals("keep")) return;
        int gap = choice.equals("thin") ? settings.get(GAP).intValue() * 1000 : 0;
        for (String id : ids) next.put("minecraft:entity.enderman." + id, gap);
    }
}
