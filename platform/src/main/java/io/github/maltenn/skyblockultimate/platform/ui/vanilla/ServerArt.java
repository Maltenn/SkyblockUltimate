package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * Whether what the server shows is a picture of its own that has to stay as it is. Hypixel's other games draw their HUD
 * with a resource pack: scoreboard lines, boss bar names, the action bar and menu titles are signs of a font of that
 * pack, put in place by signs that step back, and some of the game's own HUD pictures are replaced. Read as words they
 * come out as empty boxes in a card as wide as the screen (Marc, 2026-12-31). On SkyBlock nothing is asked here: there our
 * look knows every line. Client thread only.
 */
public final class ServerArt {
    private static final long KEEP_NANOS = 1_000_000_000L;
    /** The game's id for a pack the server sent. */
    private static final String SENT = "server/";
    private static final Map<Identifier, Boolean> REPLACED = new HashMap<>();
    private static long askedAt = System.nanoTime() - KEEP_NANOS;
    private static Component lastIn;
    private static boolean lastOut;

    private ServerArt() {
    }

    /** Whether {@code text} is drawn with a font of the server's or steps back, outside SkyBlock. */
    static boolean in(FormattedCharSequence text) {
        return !StatBars.onSkyblock() && drawn(text);
    }

    /** The same for a message that is drawn for many frames. */
    public static boolean in(Component text) {
        if (text == null || StatBars.onSkyblock()) {
            return false;
        }
        if (text != lastIn) {
            lastOut = drawn(text.getVisualOrderText());
            lastIn = text;
        }
        return lastOut;
    }

    private static boolean drawn(FormattedCharSequence text) {
        Font font = Minecraft.getInstance().font;
        boolean[] found = {false};
        text.accept((index, style, codepoint) -> {
            found[0] = !FontDescription.DEFAULT.equals(style.getFont())
                    || codepoint > 0x7F && font.width(FormattedCharSequence.codepoint(codepoint, style)) < 0;
            return !found[0];
        });
        return found[0];
    }

    /** Whether the server's pack has its own picture for this part of the game's HUD, outside SkyBlock. */
    static boolean replaces(Identifier sprite) {
        if (StatBars.onSkyblock()) {
            return false;
        }
        long now = System.nanoTime();
        if (now - askedAt >= KEEP_NANOS) {
            REPLACED.clear(); // a pack comes and goes with the game the player is in
            askedAt = now;
        }
        return REPLACED.computeIfAbsent(sprite, id -> Minecraft.getInstance().getResourceManager()
                .getResource(id.withPath(path -> "textures/gui/sprites/" + path + ".png"))
                .filter(found -> found.sourcePackId().startsWith(SENT)).isPresent());
    }
}
