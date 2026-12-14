package io.github.maltenn.skyblockultimate.platform.mixin;

import java.util.Comparator;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Gives the capture code vanilla's tab list order, which Hypixel relies on to lay out its columns. */
@Mixin(PlayerTabOverlay.class)
public interface PlayerTabOverlayAccessor {
    @Accessor("PLAYER_COMPARATOR")
    static Comparator<PlayerInfo> sbu$playerComparator() {
        throw new AssertionError("replaced by Mixin");
    }
}
