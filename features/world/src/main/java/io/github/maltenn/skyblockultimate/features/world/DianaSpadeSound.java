package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.util.List;
import java.util.Map;

/** Only positional plays reach quiet rules. Minecraft's own relative soundtrack passes through. */
@RegisterFeature(id = "world.diana_spade_sound", islands = {"hub"})
public final class DianaSpadeSound implements Feature {
    public static final Setting<Boolean> DISCS = Setting.toggle("world.diana_spade_sound.discs", false);
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("diana.spade_music_active", Boolean.class);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("diana.spade_music_available", Boolean.class);
    public static final ValueKey<Long> MUTED = ValueKey.of("diana.spade_music_muted", Long.class);

    private Sounds sounds;
    private InventoryQuery inventory;
    private Values values;
    private Settings settings;
    private Scheduler scheduler;
    private ValuePublisher<Boolean> available, active;
    private ValuePublisher<Long> muted;
    private Subscription rule, grace;
    private Map<String, Integer> installed = Map.of();

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        available = context.own(values.publish(AVAILABLE));
        active = context.own(values.publish(ACTIVE));
        muted = context.own(values.publish(MUTED));
        try {
            sounds = context.service(Sounds.class);
        } catch (IllegalStateException missing) {
            available.set(false);
            active.set(false);
            return;
        }
        inventory = context.service(InventoryQuery.class);
        settings = context.service(Settings.class);
        scheduler = context.scheduler();
        context.own((Subscription) this::closeRule);
        context.on(InventorySnapshot.class, ignored -> apply());
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.HELD_ITEM, DianaCreatures.RITUAL)) {
            context.own(values.observe(key, ignored -> apply()));
        }
        context.own(settings.onChange(DISCS, ignored -> apply()));
        apply();
        scheduler.every(20, () -> {
            if (rule != null) count();
            health();
        });
    }

    private void apply() {
        boolean eligible = "hub".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))
                && values.get(DianaCreatures.RITUAL).orElse(true);
        boolean carrying = eligible && (values.get(SkyblockValues.HELD_ITEM).filter(SpadeCheck::spade).isPresent()
                || inventory.contains(SpadeCheck::spade));
        if (!eligible || carrying) {
            if (grace != null) grace.close();
            grace = null;
        } else if (rule != null && grace == null) {
            // A late play can follow removal. Further inventory changes must not extend the window.
            grace = scheduler.after(100, () -> {
                grace = null;
                closeRule();
                health();
            });
        }
        var next = carrying || grace != null ? SpadeMusic.rules(settings.get(DISCS)) : Map.<String, Integer>of();
        if (!next.equals(installed)) {
            closeRule();
            if (!next.isEmpty()) {
                rule = sounds.quiet(next);
                installed = next;
                count();
            }
        }
        health();
    }

    private void closeRule() {
        if (rule == null) return;
        rule.close();
        rule = null;
        installed = Map.of();
        count();
    }

    private void count() {
        long stopped = sounds.quieted(SpadeMusic.rules(true).keySet());
        if (stopped > 0) muted.set(stopped);
        else muted.clear();
    }

    private void health() {
        boolean ready = sounds.quietAvailable();
        available.set(ready);
        active.set(ready && rule != null);
    }
}
