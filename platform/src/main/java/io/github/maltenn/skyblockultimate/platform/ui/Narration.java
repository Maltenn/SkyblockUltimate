package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import net.minecraft.client.GameNarrator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.language.I18n;

/**
 * Bridges the toolkit's accessibility description of a component ({@link Role}, label, value) to
 * the game's narrator, so our screens read out the same way vanilla ones do.
 */
public final class Narration {
    private Narration() {
    }

    /** "Label, button" or "Volume, slider, 40%": what the narrator reads for a component. */
    public static String describe(Component component) {
        StringBuilder out = new StringBuilder();
        append(out, translate(component.label()));
        append(out, roleName(component.role()));
        append(out, translate(component.valueText()));
        if (!component.enabled()) {
            append(out, I18n.get("skyblockultimate.narration.disabled"));
        }
        return out.toString();
    }

    /** Adds a component's description to a screen's narration, as vanilla widgets do. */
    public static void describe(Component component, NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, describe(component));
    }

    /** Reads text out now if the narrator is on, queued after what it is saying. */
    public static void say(String text) {
        GameNarrator narrator = Minecraft.getInstance().getNarrator();
        if (narrator != null && narrator.isActive() && !text.isEmpty()) {
            narrator.saySystemQueued(net.minecraft.network.chat.Component.literal(text));
        }
    }

    static String roleName(Role role) {
        return switch (role) {
            case GROUP, LABEL -> "";
            default -> I18n.get("skyblockultimate.narration.role." + role.name().toLowerCase(java.util.Locale.ROOT));
        };
    }

    private static String translate(String keyOrText) {
        return keyOrText == null || keyOrText.isEmpty() ? "" : I18n.get(keyOrText);
    }

    private static void append(StringBuilder out, String part) {
        if (part.isEmpty()) {
            return;
        }
        if (!out.isEmpty()) {
            out.append(", ");
        }
        out.append(part);
    }
}
