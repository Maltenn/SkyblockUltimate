package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import java.util.Locale;

/** The edge the player wants on text that sits over the world: the HUD, the scoreboard and chat. */
public enum TextEdge {
    NONE(false, false),
    SHADOW(true, false),
    OUTLINE(false, true),
    BOTH(true, true);

    private final boolean shadow;
    private final boolean outline;
    private final String id = name().toLowerCase(Locale.ROOT);

    TextEdge(boolean shadow, boolean outline) {
        this.shadow = shadow;
        this.outline = outline;
    }

    public static TextEdge of(String name) {
        for (TextEdge edge : values()) {
            if (edge.id().equals(name)) {
                return edge;
            }
        }
        return BOTH;
    }

    /** The name the setting stores. */
    public String id() {
        return id;
    }

    public boolean shadow() {
        return shadow;
    }

    public boolean outline() {
        return outline;
    }

    /** This edge on text that asks for {@code own}: text with nothing behind it keeps its outline. */
    public TextEdge over(TextShadow own) {
        if (own == TextShadow.QUIET) {
            return SHADOW;
        }
        return own != TextShadow.OUTLINE || outline ? this : shadow ? BOTH : OUTLINE;
    }
}
