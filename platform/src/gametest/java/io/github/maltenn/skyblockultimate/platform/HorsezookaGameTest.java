package io.github.maltenn.skyblockultimate.platform;

import com.mojang.authlib.GameProfile;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** One horse near, one far, one ridden: only the near one goes, and only with the Horsezooka in hand. */
final class HorsezookaGameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.horsezooka.enabled", false);
    private static final int FIRST_ID = 1_300_001;
    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    HorsezookaGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
        this.context = context;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        ItemStack hand = context.computeOnClient(c -> c.player.getMainHandItem());
        var made = new ArrayList<Entity>();
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
                island("rift");
                mod.kernel().settings().override(ENABLED, true);
                mod.kernel().features().refresh();
                made.add(horse(c, 0, 4));
                made.add(horse(c, 1, 30));
                var ridden = horse(c, 2, 7);
                made.add(ridden);
                var rider = new RemotePlayer(c.level, new GameProfile(new UUID(0x4000L, 7), "Rider"));
                rider.setId(FIRST_ID + 3);
                rider.snapTo(ridden.getX(), ridden.getY(), ridden.getZ(), 0, 0);
                c.level.addEntity(rider);
                made.add(rider);
                check.accept("the rider sits on the horse", rider.startRiding(ridden, true, false));
            });
            context.waitTicks(3);
            check.accept("every horse shows without the Horsezooka", drawn(made).equals(List.of(true, true, true, true)));
            hold(horsezooka());
            context.waitTicks(3);
            check.accept("only the near loose horse goes, not the far or the ridden one: " + drawn(made),
                    drawn(made).equals(List.of(false, true, true, true)));
            context.takeScreenshot("sbu-horsezooka-held");
            hold(new ItemStack(Items.STICK));
            context.waitTicks(1);
            check.accept("a swap brings it back", !drawn(made).contains(false));
            hold(horsezooka());
            context.waitTicks(3);
            check.accept("holding it again hides it", !drawn(made).getFirst());
            context.runOnClient(c -> {
                island("hub");
                mod.kernel().features().refresh();
            });
            context.waitTicks(3);
            check.accept("outside the Rift every horse shows", !drawn(made).contains(false));
        } finally {
            hold(hand);
            context.runOnClient(c -> {
                made.forEach(Entity::stopRiding);
                made.forEach(e -> c.level.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED));
                mod.kernel().settings().clearOverride(ENABLED);
                mod.session().accept(previous.orElse(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
                mod.kernel().features().refresh();
            });
            context.waitTicks(5);
        }
    }

    private void island(String mode) {
        mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, mode, null));
    }

    /** On both sides: the server's next word on the inventory would take back what only the client holds. */
    private void hold(ItemStack stack) {
        context.runOnClient(c -> {
            var server = c.getSingleplayerServer();
            var copy = stack.copy();
            var id = c.player.getUUID();
            server.execute(() -> server.getPlayerList().getPlayer(id).setItemInHand(InteractionHand.MAIN_HAND, copy));
            c.player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        });
    }

    private static ItemStack horsezooka() {
        return SbuClientGameTest.skyblockItem(Items.GOLDEN_HORSE_ARMOR, "HORSEZOOKA", "Horsezooka");
    }

    private static Entity horse(Minecraft client, int index, double ahead) {
        var horse = EntityTypes.HORSE.create(client.level, EntitySpawnReason.COMMAND);
        var at = client.player.position().add(client.player.getLookAngle().multiply(1, 0, 1).normalize().scale(ahead));
        horse.setId(FIRST_ID + index);
        horse.setNoGravity(true);
        horse.snapTo(at.x, at.y, at.z, 0, 0);
        horse.setOldPosAndRot();
        client.level.addEntity(horse);
        return horse;
    }

    private List<Boolean> drawn(List<Entity> made) {
        return context.computeOnClient(c -> made.stream().map(RenderLimitHook::mayRender).toList());
    }
}
