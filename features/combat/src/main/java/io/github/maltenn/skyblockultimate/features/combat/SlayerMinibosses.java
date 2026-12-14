package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * A title and a ping when a slayer miniboss appears near you during your quest (#118), once per
 * miniboss, with its name, so it is never missed in a crowd. Fires {@code slayer.miniboss}
 * (field {@code name}). Names from the wiki; unverified until a slayer recording.
 */
@RegisterFeature(id = "combat.slayer_minibosses")
public final class SlayerMinibosses implements Feature {
    static final Set<String> NAMES = Set.of(
            "Revenant Sycophant", "Revenant Champion", "Deformed Revenant", "Atoned Champion", "Atoned Revenant",
            "Tarantula Vermin", "Tarantula Beast", "Mutant Tarantula",
            "Pack Enforcer", "Sven Follower", "Sven Alpha",
            "Voidling Devotee", "Voidling Radical", "Voidcrazed Maniac",
            "Flare Demon", "Kindleheart Demon", "Burningsoul Demon");

    private final Set<Integer> seen = new HashSet<>();

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        seen.clear();
        context.own(context.service(Mobs.class).need());
        context.on(MobsUpdated.class, e -> {
            if (values.get(SlayerTracker.BOSS).isEmpty()) {
                seen.clear();
                return;
            }
            for (Mob mob : e.mobs()) {
                if (NAMES.contains(mob.name()) && seen.add(mob.id())) {
                    alerts.title(mob.name(), 2);
                    alerts.sound(Alerts.Sound.PING);
                    triggers.fire(Id.of("slayer.miniboss"), Map.of("name", mob.name()));
                }
            }
        });
    }
}
