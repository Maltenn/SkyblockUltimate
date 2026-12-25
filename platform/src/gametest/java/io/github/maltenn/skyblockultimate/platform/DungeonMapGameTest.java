package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.DungeonMaps;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;

final class DungeonMapGameTest {
    static void run(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                    BiConsumer<String, Boolean> check) {
        var id = new AtomicInteger();
        var watch = new AtomicReference<Subscription>();
        var old = new AtomicReference<ItemStack>();
        var maps = context.computeOnClient(client -> mod.kernel().services().get(DungeonMaps.class));
        int selected = context.computeOnClient(client -> client.player.getInventory().getSelectedSlot());
        var server = world.getServer();
        context.runOnClient(client -> watch.set(maps.watch()));
        try {
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                var map = MapItem.create(s.overworld(), 0, 0, (byte) 0, true, false);
                id.set(map.get(DataComponents.MAP_ID).id());
                old.set(player.getInventory().getItem(8));
                player.getInventory().setItem(8, map);
            });
            context.runOnClient(client -> client.player.getInventory().setSelectedSlot(8));
            context.waitTicks(20);
            context.runOnClient(client -> check.accept("slot nine map", maps.latest()
                    .filter(pic -> pic.mapId() == id.get() && pic.colors().length == 16384).isPresent()));
            server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().setItem(8, new ItemStack(Items.ARROW)));
            context.waitTicks(10);
            context.runOnClient(client -> check.accept("map stays behind the arrows of a bow", maps.latest()
                    .filter(pic -> pic.mapId() == id.get()).isPresent()));
            server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().setItem(8, ItemStack.EMPTY));
            context.waitTicks(10);
            context.runOnClient(client -> check.accept("map removed", maps.latest().isEmpty()));
        } finally {
            context.runOnClient(client -> {
                watch.get().close();
                client.player.getInventory().setSelectedSlot(selected);
            });
            if (old.get() != null) server.runOnServer(s ->
                    s.getPlayerList().getPlayers().getFirst().getInventory().setItem(8, old.get()));
        }
    }
}
