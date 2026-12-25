package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.BodyFades;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.EntityAttacked;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.PlayerVitals;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Draws a crowd of common sea creatures see-through while a rod is out, so the rare one stands out. */
@RegisterFeature(id = "fishing.quiet_common", enabledByDefault = false)
public final class QuietCommon implements Feature {
    private static final String PREFIX = "fishing.quiet_common.";
    public static final Setting<Long> OPACITY =
            Setting.wholeNumber(PREFIX + "opacity", 30, BodyFades.MIN, 90).main();
    public static final Setting<String> UP_TO =
            Setting.choice(PREFIX + "up_to", "epic", "common", "uncommon", "rare", "epic");
    public static final Setting<Long> CROWD = Setting.wholeNumber(PREFIX + "crowd", 3, 1, 30);
    public static final Setting<Boolean> WITH_WEAPON = Setting.toggle(PREFIX + "with_weapon", false);
    private static final long LINGER_MS = 30_000;

    private final CommonCrowd crowd = new CommonCrowd();
    private Settings settings;
    private Values values;
    private Mobs mobs;
    private PlayerPosition player;
    private InstantSource clock;
    private BodyFades.Handle fades;
    private Subscription need;
    private Optional<Long> rodSeen = Optional.empty();
    private PlayerVitals before;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        fades = context.own(context.service(BodyFades.class).fade());
        reset();
        context.own((Subscription) this::release);
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> refresh()));
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.SERVER, SkyblockValues.PROFILE_ID)) {
            context.own(values.observe(key, ignored -> {
                reset();
                refresh();
            }));
        }
        for (Setting<?> setting : List.of(OPACITY, UP_TO, CROWD, WITH_WEAPON)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.on(MobsUpdated.class, event -> {
            if (need != null) draw();
        });
        context.on(EntityAttacked.class, event -> {
            if (need == null) return;
            crowd.hit(event.id(), event.position(), mobs.nearby(), clock.millis());
            draw();
        });
        context.scheduler().every(2, this::watchHealth);
        context.scheduler().every(20, this::refresh);
        refresh();
    }

    private void reset() {
        crowd.clear();
        rodSeen = Optional.empty();
        before = null;
    }

    private void release() {
        if (need != null) need.close();
        need = null;
        before = null;
    }

    private boolean fishing() {
        switch (values.get(SkyblockValues.ISLAND).orElse("")) {
            case "dungeon", "kuudra", "kuudras_hollow" -> {
                return false;
            }
            default -> {}
        }
        long now = clock.millis();
        var held = RodKind.of(values.get(SkyblockValues.HELD_ITEM), pattern -> pattern.compiled());
        if (held == RodKind.Kind.ROD || held == RodKind.Kind.LAVA_ROD) {
            rodSeen = Optional.of(now);
            return true;
        }
        return settings.get(WITH_WEAPON) && rodSeen.isPresent() && now - rodSeen.get() < LINGER_MS;
    }

    private void refresh() {
        if (!fishing()) {
            if (need == null) return;
            release();
            crowd.clear();
            fades.set(Set.of(), BodyFades.MAX);
            return;
        }
        if (need == null) need = mobs.need();
        draw();
    }

    /** Losing health is the only sign of an attacker the game gives us. */
    private void watchHealth() {
        if (need == null) return;
        PlayerVitals now = player.vitals().orElse(null);
        PlayerVitals last = before;
        before = now;
        if (now == null || last == null || now.life() != last.life() || now.maxHealth() != last.maxHealth()
                || now.health() + now.absorption() >= last.health() + last.absorption()) return;
        crowd.hurt(mobs.nearby(), mobs.player(), clock.millis());
        draw();
    }

    private void draw() {
        fades.set(crowd.faded(mobs.nearby(), settings.get(UP_TO), settings.get(CROWD).intValue(), clock.millis()),
                settings.get(OPACITY).intValue());
    }
}
