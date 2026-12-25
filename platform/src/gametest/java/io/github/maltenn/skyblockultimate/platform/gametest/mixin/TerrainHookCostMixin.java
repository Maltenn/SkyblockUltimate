package io.github.maltenn.skyblockultimate.platform.gametest.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.maltenn.skyblockultimate.platform.gametest.TerrainMeter;
import io.github.maltenn.skyblockultimate.platform.terrain.FarTerrainHook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FarTerrainHook.class, remap = false)
abstract class TerrainHookCostMixin {
    @WrapMethod(method = "tick")
    private static void sbu$tick(Minecraft client, Operation<Void> original) {
        TerrainMeter.run("tick", () -> original.call(client));
    }

    @WrapMethod(method = "frame")
    private static void sbu$frame(Operation<Void> original) {
        TerrainMeter.run("frame", original::call);
    }

    @WrapMethod(method = "window")
    private static void sbu$window(ClientLevel in, int x, int z, int radius, Operation<Void> original) {
        TerrainMeter.run("window", () -> original.call(in, x, z, radius));
    }

    @WrapMethod(method = "unloading")
    private static void sbu$unloading(ClientLevel in, LevelChunk chunk, Operation<Void> original) {
        TerrainMeter.run("unloading", () -> original.call(in, chunk));
    }

    @WrapMethod(method = "arrived")
    private static void sbu$arrived(ClientLevel in, LevelChunk chunk, Operation<Void> original) {
        TerrainMeter.run("arrived", () -> original.call(in, chunk));
    }

    @WrapMethod(method = "lit")
    private static void sbu$lit(ClientLevel in, int x, int z, Operation<Void> original) {
        TerrainMeter.run("lit", () -> original.call(in, x, z));
    }

    @WrapMethod(method = "dropped")
    private static void sbu$dropped(ClientLevel in, int x, int z, Operation<Void> original) {
        TerrainMeter.run("dropped", () -> original.call(in, x, z));
    }

    /** Not in every version that is measured. */
    @WrapMethod(method = "ready", require = 0)
    private static boolean sbu$ready(ClientLevel in, long section, Operation<Boolean> original) {
        boolean[] ready = new boolean[1];
        TerrainMeter.run("ready", () -> ready[0] = original.call(in, section));
        return ready[0];
    }

    @Inject(method = "known", at = @At("HEAD"))
    private static void sbu$known(ClientLevel in, int x, int z, CallbackInfoReturnable<Boolean> cir) {
        TerrainMeter.count("known (count)");
    }

    @Inject(method = "distance", at = @At("HEAD"))
    private static void sbu$distance(int original, CallbackInfoReturnable<Integer> cir) {
        TerrainMeter.count("distance (count)");
    }
}
