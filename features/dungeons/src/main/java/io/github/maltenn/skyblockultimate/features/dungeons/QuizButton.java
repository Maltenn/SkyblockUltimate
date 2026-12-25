package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

/** Marks where to press for the answer, once the room and its rotation are known. Blocks in front hide it. */
final class QuizButton {
    /** Room coordinates of the three answers. Source: Skyblocker Trivia.java and Odin QuizSolver.kt, which agree. */
    private static final Map<Character, Vec3> SPOTS = Map.of('ⓐ', new Vec3(20, 70, 6), 'ⓑ', new Vec3(15, 70, 9),
            'ⓒ', new Vec3(10, 70, 6));
    private static final int ARGB = 0xFF000000 | QuizFilter.RIGHT;

    private final Settings settings;
    private final Values values;
    private final WorldShapes.Handle shapes;
    private QuizRound.Option answer;
    private List<Shape> shown = List.of();

    QuizButton(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.meaning(QuizFilter.RIGHT, Tone.SUCCESS);
        context.own(values.observe(DungeonRooms.INFO, ignored -> draw()));
        context.own(settings.onChange(Quiz.BUTTON, ignored -> draw()));
    }

    void answer(QuizRound.Option option) {
        answer = option;
        draw();
    }

    private void draw() {
        var room = answer == null || !settings.get(Quiz.BUTTON) ? null : values.get(DungeonRooms.INFO).orElse(null);
        var spot = room == null || room.frame() == null || !room.name().equals("Quiz") ? null
                : SPOTS.get(answer.letter());
        List<Shape> next = spot == null ? List.of() : marks(block(room.frame(), spot));
        if (next.equals(shown)) return;
        shown = next;
        shapes.set(next);
    }

    /** Both sources give the height in the world, not from the clay block. */
    static Vec3 block(RoomFrame frame, Vec3 spot) {
        return frame.toWorld(spot.add(0, -frame.top(), 0));
    }

    /** One box around the post, wide enough to hold the buttons on its sides. */
    private List<Shape> marks(Vec3 block) {
        var box = new Box(block.add(0, -1, 0), block.add(1, 1, 1)).grow(.15);
        return List.of(new Shape.Outline(box, ARGB, false, false),
                new Shape.Outline(box, ARGB & 0x40FFFFFF, true, false),
                new Shape.Label(block.add(.5, 1.9, .5), answer.label(), ARGB, false, false));
    }
}
