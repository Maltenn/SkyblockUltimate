package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import java.util.Optional;
import java.util.OptionalInt;

/** A tint on a terminal's slot, with a sign that says the same while the player wants colour-blind safe colours. */
final class TerminalMark {
    static final String CLICK = "▶", DONE = "✔", WRONG = "✖";

    private TerminalMark() {}

    static SlotDecoration of(int argb, String sign, boolean words) {
        return words ? new SlotDecoration(Optional.of(sign), 0xFFFFFF, OptionalInt.of(argb)) : SlotDecoration.highlight(argb);
    }
}
