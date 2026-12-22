package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.List;

final class CopilotCard {
    private CopilotCard() {}

    static Element render(CopilotStep step) {
        if (step == null) return Element.EMPTY;
        return Ui.card(Ui.header("Next", Ui.value(step.text(), step.tone())),
                step.detail().isEmpty() ? List.of() : List.of(Ui.hint(step.detail())));
    }
}
