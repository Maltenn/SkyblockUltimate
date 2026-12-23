package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.combat.Etherwarp;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;

/** After WalkedPathGameTest, in its empty test area with a live Hub session. */
record EtherwarpGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                         SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    void run() {
        var server = world.getServer();
        var saved = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getMainHandItem().copy());
        var back = context.computeOnClient(c -> c.player.position());
        float yaw = context.computeOnClient(c -> c.player.getYRot());
        float pitch = context.computeOnClient(c -> c.player.getXRot());
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        try {
            WorldShapeRenderer.drawAnywhere = true;
            server.runCommand("setblock 0 149 0 stone");
            server.runCommand("setblock 0 155 0 stone_slab[type=bottom]");
            server.runCommand("tp @a 0.5 150 0.5 0 -90");
            server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND,
                    SbuClientGameTest.skyblockItem(Items.STICK, "ETHERWARP_CONDUIT", "Etherwarp Conduit")));
            expect("Ready", Tone.ACCENT);
            server.runCommand("setblock 0 157 0 stone");
            expect("No room", Tone.WARNING);
            server.runCommand("setblock 0 155 0 air");
            server.runCommand("setblock 0 157 0 air");
            server.runCommand("setblock 0 211 0 stone");
            expect("Too far", null);
        } finally {
            server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND, saved));
            server.runCommand("tp @a " + back.x + " " + back.y + " " + back.z + " " + yaw + " " + pitch);
            for (int y : new int[]{149, 155, 157, 211}) server.runCommand("setblock 0 " + y + " 0 air");
            WorldShapeRenderer.drawAnywhere = anywhere;
            context.waitTicks(10);
        }
    }

    private void expect(String state, Tone tone) {
        context.waitTicks(12);
        check.accept("Etherwarp " + state, context.computeOnClient(c -> {
            if (!mod.session().values().get(Etherwarp.STATE).orElse("").equals(state)) return false;
            var targets = mod.services().worldShapes().tagged().stream().filter(g -> g.target() != null).toList();
            if (tone == null) return targets.isEmpty();
            var slab = new Box(new Vec3(0, 155, 0), new Vec3(1, 155.5, 1));
            return targets.size() == 1 && targets.getFirst().target() == tone
                    && targets.getFirst().shapes().getFirst() instanceof Shape.Outline box
                    && box.box().equals(slab) && !box.throughWalls();
        }));
    }
}
