package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** How text is set off from what is behind it. */
@Experimental
public enum TextShadow {
    NONE, SHADOW, OUTLINE,
    /** A plain shadow that stays one where the player has an outline on HUD text: for small print on a picture. */
    QUIET
}
