package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.render.BreakCracks;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.render.BreakCrackHook;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/**
 * Obsidian by hand takes minutes, so the game itself has no cracks yet. The server sends one, as Hypixel does for the
 * block it lets the player mine, and leaves it there while ours run through.
 */
final class BreakCracksGameTest {
    private static final int SENT = 2;
    private static final int BREAKER = 987_654;

    private BreakCracksGameTest() {}

    private static PlayerPosition position(SkyblockUltimateClient mod) {
        return mod.kernel().services().get(PlayerPosition.class);
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                    BiConsumer<String, Boolean> check) {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        float pitch = context.computeOnClient(c -> c.player.getXRot());
        var pos = context.computeOnClient(c -> c.player.blockPosition().above(3));
        var server = world.getServer();
        var original = context.computeOnClient(c -> c.level.getBlockState(pos));
        var mode = context.computeOnClient(c -> c.gameMode.getPlayerMode());
        var held = context.computeOnClient(c -> c.player.getMainHandItem().copy());
        BreakCracks.Handle handle = context.computeOnClient(c -> mod.services().breakCracks().show());
        try {
            server.runCommand("gamemode survival @a");
            server.runOnServer(s -> s.overworld().setBlockAndUpdate(pos, Blocks.OBSIDIAN.defaultBlockState()));
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "mining_3", null));
                c.player.setXRot(-90);
            });
            context.waitTicks(10);
            check.accept("Block crack hook is there", context.computeOnClient(c -> mod.services().breakCracks().available()));
            context.getInput().holdKey(options -> options.keyAttack);
            server.runOnServer(s -> s.overworld().destroyBlockProgress(BREAKER, pos, SENT));
            context.waitTicks(5);
            var dig = context.computeOnClient(c -> position(mod).digging());
            check.accept("The block being mined is known, " + dig, dig.isPresent()
                    && dig.get().target().block().equals("minecraft:obsidian")
                    && dig.get().target().position().equals(new Vec3(pos.getX(), pos.getY(), pos.getZ())));
            context.waitTicks(35);
            check.accept("Its start does not move while the key stays down",
                    context.computeOnClient(c -> position(mod).digging()).equals(dig));
            int vanilla = context.computeOnClient(c -> BreakCrackHook.drawn());
            check.accept("The server's crack stays without a pace, " + vanilla, vanilla == SENT);
            context.runOnClient(c -> handle.set(new BreakCracks.Pace("minecraft:obsidian", 40)));
            context.waitTicks(20);
            int half = context.computeOnClient(c -> BreakCrackHook.drawn());
            check.accept("Halfway through the pace the cracks are too, " + half, half >= 3 && half <= 8);
            context.waitTicks(40);
            int full = context.computeOnClient(c -> BreakCrackHook.drawn());
            check.accept("They end at the last crack, " + full, full == 9);
            check.accept("The block still stands",
                    context.computeOnClient(c -> c.level.getBlockState(pos).is(Blocks.OBSIDIAN)));
            context.runOnClient(c -> handle.set(new BreakCracks.Pace("minecraft:stone", 40)));
            context.waitTicks(5);
            int other = context.computeOnClient(c -> BreakCrackHook.drawn());
            check.accept("Another block's pace changes nothing, " + other, other == SENT);
            var before = context.computeOnClient(c -> position(mod).digging());
            context.runOnClient(c -> {
                var swapped = new ItemStack(Items.STICK);
                swapped.set(DataComponents.CUSTOM_NAME, Component.literal("Fuel: 2,999"));
                c.player.getInventory().setSelectedItem(swapped);
            });
            context.waitTicks(3);
            var again = context.computeOnClient(c -> position(mod).digging());
            check.accept("Another item in the hand starts the same block again, " + again,
                    before.isPresent() && again.isPresent() && again.get().target().equals(before.get().target())
                            && again.get().sinceMillis() > before.get().sinceMillis());
            context.getInput().releaseKey(options -> options.keyAttack);
            context.waitTicks(3);
            check.accept("Nothing is mined once the key is up",
                    context.computeOnClient(c -> position(mod).digging()).isEmpty());
        } finally {
            context.getInput().releaseKey(options -> options.keyAttack);
            server.runOnServer(s -> s.overworld().destroyBlockProgress(BREAKER, pos, -1));
            server.runCommand("gamemode " + mode.getName() + " @a");
            server.runOnServer(s -> s.overworld().setBlockAndUpdate(pos, original));
            context.runOnClient(c -> {
                c.player.getInventory().setSelectedItem(held);
                handle.close();
                c.player.setXRot(pitch);
                mod.session().accept(previous);
            });
            context.waitTicks(5);
        }
    }
}
