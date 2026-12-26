package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.render.ItemFlourish;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;

/** Shows a rare drop as the game shows a totem, but never over a fight. Off by default. */
final class DropAnimation {
    static final Setting<Boolean> ON = Setting.toggle("everyday.chat_alerts.animation", false);
    /** A drop is told in the moment the boss dies, while it still stands there and on the sidebar. */
    private static final int WAIT = 20;

    private final Settings settings;
    private final Values values;
    private final SkyblockState sky;
    private final Scheduler scheduler;
    private final ItemFlourish flourish;
    private final Mobs mobs;
    private Subscription reading;

    DropAnimation(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        sky = context.service(SkyblockState.class);
        flourish = context.service(ItemFlourish.class);
        mobs = context.service(Mobs.class);
        scheduler = context.scheduler();
        read(settings.get(ON));
        context.own(settings.onChange(ON, this::read));
        context.own(() -> read(false));
    }

    private void read(boolean on) {
        if (on && reading == null) reading = mobs.need();
        if (!on && reading != null) {
            reading.close();
            reading = null;
        }
    }

    void show(String picture) {
        if (!settings.get(ON) || InFight.dungeon(values) || InFight.kuudra(values)) return;
        if (!fighting()) {
            play(picture);
        } else {
            scheduler.after(WAIT, () -> {
                if (settings.get(ON) && !fighting()) play(picture);
            });
        }
    }

    private void play(String picture) {
        flourish.play(new ItemFlourish.Request(picture, "minecraft:nether_star", false, true, true));
    }

    /** The slayer bosses of other players do not count: they stand around all day where bosses are fought. */
    private boolean fighting() {
        return InFight.now(values, sky) || mobs.nearby().stream().anyMatch(mob -> mob.boss()
                && (mob.ownedByPlayer() || mob.spawnedBy().isEmpty()) && mob.health().orElse(1) > 0);
    }
}
