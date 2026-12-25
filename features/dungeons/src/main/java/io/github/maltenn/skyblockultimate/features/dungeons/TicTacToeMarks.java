package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TicTacToe.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.TicTacToeSolver.Cell.*;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.List;

final class TicTacToeMarks {
    private record View(TicTacToeBoard.Read board, TicTacToeSolver.Answer answer, boolean label,
            boolean alternatives, boolean through) {}

    private final WorldShapes.Handle handle;
    private final Settings settings;
    private View previous;

    TicTacToeMarks(FeatureContext context, Settings settings) {
        handle = context.own(context.service(WorldShapes.class).add(List.of()));
        handle.meaning(0x55FF55, Tone.SUCCESS);
        this.settings = settings;
    }

    void clear() {
        if (previous != null) {
            previous = null;
            handle.set(List.of());
        }
    }

    void update(TicTacToeBoard.Read board, TicTacToeSolver.Answer answer) {
        var view = new View(board, answer, settings.get(LABEL), settings.get(ALTERNATIVES), settings.get(THROUGH_WALLS));
        if (view.equals(previous)) {
            return;
        }
        previous = view;
        var shapes = new ArrayList<Shape>();
        int first = answer.best().getFirst();
        for (int index : answer.best()) {
            if (index != first && !view.alternatives()) {
                break;
            }
            var p = board.blocks().get(index);
            var box = Box.block((int) p.x(), (int) p.y(), (int) p.z()).grow(-0.05);
            shapes.add(new Shape.Outline(box, index == first ? 0xFF55FF55 : 0xFFFFFFFF, index == first, view.through()));
        }
        if (view.label()) {
            String text = switch (answer.outcome()) {
                case WIN -> "Win";
                case LOSS -> "Lost";
                case DRAW -> "Draw";
            };
            if (TicTacToeSolver.completes(board.cells(), first, THEIRS)
                    && !TicTacToeSolver.completes(board.cells(), first, MINE)) {
                text = "Block";
            }
            shapes.add(new Shape.Label(board.center().add(0.5, 2.25, 0.5), text, 0xFF55FF55, view.through(), false));
        }
        handle.set(shapes);
    }
}
