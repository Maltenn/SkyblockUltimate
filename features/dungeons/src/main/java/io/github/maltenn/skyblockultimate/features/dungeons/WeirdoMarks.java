package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ThreeWeirdos.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.WeirdoSolver.State.*;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class WeirdoMarks {
    private final WorldShapes.Handle handle;
    private final Settings settings;
    private View previous;

    private record View(WeirdoSolver.Result result, List<WeirdoPlaces.Body> bodies, boolean chest, boolean wrong) {}

    WeirdoMarks(WorldShapes shapes, FeatureContext context, Settings settings) {
        this.handle = context.own(shapes.add(List.of()));
        handle.meaning(0x55FF55, Tone.SUCCESS);
        handle.meaning(0xFF5555, Tone.DANGER);
        this.settings = settings;
    }

    void update(WeirdoSolver.Result result, Set<String> names, List<Mob> mobs) {
        if (result == null || result.state() == OPEN || result.state() == CONFLICT || !settings.get(MARK_WORLD)) {
            if (previous != null) {
                handle.set(List.of());
                previous = null;
            }
            return;
        }
        var bodies = WeirdoPlaces.nearby(mobs, names);
        View view = new View(result, bodies, settings.get(MARK_CHEST), settings.get(MARK_WRONG));
        if (view.equals(previous)) {
            return;
        }
        previous = view;
        Map<String, Box> guesses = view.chest() ? WeirdoPlaces.chests(bodies) : Map.of();
        List<Shape> shapes = new ArrayList<>();
        for (var body : bodies) {
            boolean reward = result.holder().filter(body.name()::equals).isPresent();
            boolean wrong = result.ruledOut().contains(body.name());
            if (wrong && !view.wrong()) {
                continue;
            }
            int color = reward ? 0xFF55FF55 : wrong ? 0xFFFF5555 : 0xFFFFFFFF;
            String label = wrong ? "Not here" : !reward ? "Maybe" : result.state() == SOLVED_LOOSE ? "Reward?" : "Reward";
            // Walls hide people, but not the place of a chest they told about.
            shapes.add(new Shape.Outline(body.box(), color, false, false));
            shapes.add(new Shape.Label(body.feet().add(0, body.box().max().y() - body.feet().y() + 0.5, 0),
                    label, color, false, false));
            if ((reward || wrong) && guesses.containsKey(body.name())) {
                shapes.add(new Shape.Outline(guesses.get(body.name()), color, reward, true));
            }
        }
        handle.set(shapes);
    }
}
