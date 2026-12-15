package io.github.maltenn.skyblockultimate.platform.mixin;

import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Gives the capture code vanilla's tab list order, which Hypixel relies on to lay out its columns,
 * and our tab list sheet the entries, header and footer it draws (design-language.md 9.8).
 */
@Mixin(PlayerTabOverlay.class)
public interface PlayerTabOverlayAccessor {
    @Accessor("PLAYER_COMPARATOR")
    static Comparator<PlayerInfo> sbu$playerComparator() {
        throw new AssertionError("replaced by Mixin");
    }

    @Invoker("getPlayerInfos")
    List<PlayerInfo> sbu$playerInfos();

    @Accessor("header")
    Component sbu$header();

    @Accessor("footer")
    Component sbu$footer();
}