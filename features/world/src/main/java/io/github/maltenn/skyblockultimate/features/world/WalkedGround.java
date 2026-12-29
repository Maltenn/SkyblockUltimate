package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import java.util.List;
import java.util.Locale;

/**
 * Learns the ways the player walks; every guide that asks {@link WalkedPaths} follows them while this is on, and the
 * ways that come with the mod where the player has not walked yet.
 */
@RegisterFeature(id = "world.walked_paths")
public final class WalkedGround implements Feature, ModCommands.Command {
    public static final Setting<Boolean> MAPPED = Setting.toggle("world.walked_paths.mapped", true);

    public static final Setting<Boolean> GROUND = Setting.toggle("world.walked_paths.ground", true);

    private WalkedPaths paths;
    private Id owner;
    private Subscription mapped, surveyed;

    @Override
    public void activate(FeatureContext context) {
        paths = context.service(WalkedPaths.class);
        owner = context.featureId();
        context.own(paths.learn(owner));
        Settings settings = context.service(Settings.class);
        mapped(settings.get(MAPPED));
        context.own(settings.onChange(MAPPED, this::mapped));
        context.own(() -> mapped(false));
        surveyed(settings.get(GROUND));
        context.own(settings.onChange(GROUND, this::surveyed));
        context.own(() -> surveyed(false));
        context.own(context.service(ModCommands.class).add(context.featureId(), "paths", this));
    }

    private void mapped(boolean wanted) {
        if (wanted == (mapped != null)) return;
        if (wanted) mapped = paths.mapped(owner);
        else {
            mapped.close();
            mapped = null;
        }
    }

    private void surveyed(boolean wanted) {
        if (wanted == (surveyed != null)) return;
        if (wanted) surveyed = paths.surveyed(owner);
        else {
            surveyed.close();
            surveyed = null;
        }
    }

    @Override
    public String run(String input) {
        if (!input.isEmpty() && !input.equals("forget")) throw new IllegalArgumentException("/sbu paths counts what is known here, /sbu paths clear starts over");
        if (!paths.here()) return "Paths are not remembered on this island";
        if (input.isEmpty()) {
            long known = paths.known();
            var survey = paths.survey();
            String text = known == 0 ? "No paths known here yet, just walk"
                    : String.format(Locale.ROOT, "%,d blocks of paths known here", known);
            if (survey.chunks() > 0) text += String.format(Locale.ROOT, ". The ground of %,d chunks is mapped", survey.chunks());
            if (survey.ways() > 0 && survey.known() > survey.best()) {
                text += String.format(Locale.ROOT, ". It made %,d guide lines %,d blocks shorter since you started the game",
                        survey.ways(), survey.known() - survey.best());
            }
            return text;
        }
        return paths.forget() ? "Paths on this island forgotten" : "No paths known here";
    }

    @Override
    public List<String> suggest(String typed) {
        return List.of("clear");
    }
}
