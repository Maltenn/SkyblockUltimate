package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.OptionalLong;

record BreakerCard(long charges, long max, OptionalLong seconds) {
    Element render() {
        return Ui.card(Ui.row("Breaker", charges + "/" + max),
                seconds.isPresent() ? Ui.hint("full in " + seconds.getAsLong() + "s") : Element.EMPTY);
    }
}
