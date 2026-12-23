package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import java.util.List;
import java.util.Locale;

/** Learns the ways the player walks; every guide that asks {@link WalkedPaths} follows them while this is on. */
@RegisterFeature(id = "world.walked_paths")
public final class WalkedGround implements Feature, ModCommands.Command {
    private WalkedPaths paths;

    @Override
    public void activate(FeatureContext context) {
        paths = context.service(WalkedPaths.class);
        context.own(paths.learn(context.featureId()));
        context.own(context.service(ModCommands.class).add(context.featureId(), "paths", this));
    }

    @Override
    public String run(String input) {
        if (!input.isEmpty() && !input.equals("forget")) throw new IllegalArgumentException("Use /sbu paths or /sbu paths forget");
        if (!paths.here()) return "Paths are not kept here";
        if (input.isEmpty()) {
            long known = paths.known();
            return known == 0 ? "No paths known here yet, just walk"
                    : String.format(Locale.ROOT, "%,d blocks of paths known here", known);
        }
        return paths.forget() ? "Paths on this island forgotten" : "No paths known here";
    }

    @Override
    public List<String> suggest(String typed) {
        return List.of("forget");
    }
}
