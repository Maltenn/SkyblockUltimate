package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.capture.SidebarLinesHook;
import java.util.Collection;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The player's choice of scoreboard lines, only while the scoreboard is drawn. Without it the server's lines show. */
@Mixin(Scoreboard.class)
abstract class ScoreboardLinesMixin implements SidebarLinesHook.Applied {
    @ModifyReturnValue(method = "listPlayerScores(Lnet/minecraft/world/scores/Objective;)Ljava/util/Collection;",
            at = @At("RETURN"), require = 0)
    private Collection<PlayerScoreEntry> sbu$lines(Collection<PlayerScoreEntry> scores, Objective objective) {
        return SidebarLinesHook.arrange((Scoreboard) (Object) this, objective, scores);
    }
}
