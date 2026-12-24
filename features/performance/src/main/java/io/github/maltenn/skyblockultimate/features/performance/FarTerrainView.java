package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.FarTerrain;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;

/** Ground the server has sent once stays in view beyond its own view distance. */
@RegisterFeature(id = "performance.far_terrain", enabledByDefault = false)
public final class FarTerrainView implements Feature {
    private static final String ID = "performance.far_terrain";
    public static final Setting<Long> DISTANCE = Setting.wholeNumber(ID + ".distance", 16, 8, 32);
    public static final Setting<Boolean> KEEP = Setting.toggle(ID + ".keep", true);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of(ID + "_available", Boolean.class);

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var terrain = context.service(FarTerrain.class);
        var handle = context.own(terrain.request(request(settings)));
        context.own(settings.onChange(DISTANCE, ignored -> handle.set(request(settings))));
        context.own(settings.onChange(KEEP, ignored -> handle.set(request(settings))));
        var health = context.own(context.service(Values.class).publish(AVAILABLE));
        health.set(available(terrain));
        context.scheduler().every(20, () -> health.set(available(terrain)));
        context.own(context.service(ModCommands.class).add(context.featureId(), "terrain", command(terrain)));
    }

    private static FarTerrain.Request request(Settings settings) {
        return new FarTerrain.Request(settings.get(DISTANCE).intValue(), settings.get(KEEP));
    }

    private static boolean available(FarTerrain terrain) {
        return switch (terrain.status().state()) {
            case OTHER_MOD, UNAVAILABLE -> false;
            case OFF, ON, NOT_HERE -> true;
        };
    }

    private static ModCommands.Command command(FarTerrain terrain) {
        return new ModCommands.Command() {
            @Override
            public String run(String input) {
                if (input.isEmpty()) return line(terrain.status());
                if (!input.equals("forget")) throw new IllegalArgumentException("Use /sbu terrain or /sbu terrain forget");
                terrain.forget();
                return "All remembered terrain is deleted.";
            }

            @Override
            public List<String> suggest(String typed) {
                return List.of("forget");
            }
        };
    }

    static String line(FarTerrain.Status status) {
        return switch (status.state()) {
            case ON -> "Remembered here: " + status.known() + " chunks, " + status.shown() + " in view.";
            case OFF, NOT_HERE -> "No terrain is remembered in this place.";
            case OTHER_MOD -> "Another mod already keeps far terrain, so ours stays off.";
            case UNAVAILABLE -> "Far terrain does not work with this version of the game or Sodium.";
        };
    }
}
