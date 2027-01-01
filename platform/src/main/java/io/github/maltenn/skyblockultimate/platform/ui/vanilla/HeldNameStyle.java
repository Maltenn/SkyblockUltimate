package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.platform.menu.SkyblockMenus;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

/**
 * The name of the held item over the hotbar in Oxanium, wherever the action bar beside it is
 * (design-language.md 3.1: no pixel font inside our look). The game still places, fades and draws
 * it; only its characters get our font and the server colour table. Any error hands the name back
 * to the game for the session. Client thread only.
 */
public final class HeldNameStyle {
    private static Component lastIn;
    private static Component lastOut;
    private static int lastRevision = -1;
    private static int lastOversample;
    private static boolean broken;

    private HeldNameStyle() {
    }

    /** {@code name} in our font, or {@code name} itself when the game's look stays. */
    public static Component restyle(Component name) {
        if (broken || name == null || SkyblockMenus.elsewhere() || !ChatStyle.actionBarOn() || !UiFonts.smooth()) {
            return name;
        }
        try {
            Theme theme = VanillaStyle.theme();
            int oversample = UiFonts.guiScale();
            // The game builds the name anew every frame, so compare by content.
            if (!name.equals(lastIn) || theme.revision() != lastRevision || oversample != lastOversample) {
                StyledText.Look look = new StyledText.Look(ServerColors.Where.CHAT, TextStyle.MEDIUM,
                        theme.color(ThemeTokens.TEXT) & 0xFFFFFF);
                lastOut = StyledText.component(StyledText.restyle(name.getVisualOrderText(), look));
                lastIn = name;
                lastRevision = theme.revision();
                lastOversample = oversample;
            }
            return lastOut;
        } catch (RuntimeException | LinkageError e) {
            broken = true;
            LoggerFactory.getLogger("skyblockultimate").warn("The held item's name keeps the game's font", e);
            return name;
        }
    }
}
