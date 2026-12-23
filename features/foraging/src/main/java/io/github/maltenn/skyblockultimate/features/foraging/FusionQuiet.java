package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.util.OptionalDouble;
import java.util.Set;

@RegisterFeature(id = "foraging.fusion_quiet", islands = {"galatea", "foraging_2"}, enabledByDefault = false)
public final class FusionQuiet implements Feature {
    @Override public void activate(FeatureContext context) {
        context.own(context.service(Sounds.class).quiet(new Sounds.Level(Set.of(
                "minecraft:entity.firework_rocket.blast", "minecraft:entity.firework_rocket.blast_far"),
                OptionalDouble.of(20), 0)));
    }
}
