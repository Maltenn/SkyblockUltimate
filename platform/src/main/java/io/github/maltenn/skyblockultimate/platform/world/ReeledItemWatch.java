package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.world.ReeledItem;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.core.world.CoinHeads;
import io.github.maltenn.skyblockultimate.core.world.ReelMatch;
import io.github.maltenn.skyblockultimate.core.world.ReeledItemRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.LoggerFactory;

/** Finds the player's own catches among new dropped items, only while a feature asks. Reading only. */
public final class ReeledItemWatch {
    private record Read(ItemStack stack, Optional<SkyblockItem> item) {}

    private final ReeledItemRegistry registry;
    private final Function<ItemStack, Optional<SkyblockItem>> reader;
    private final ReelMatch match = new ReelMatch();
    private final Map<Integer, Read> reads = new HashMap<>();
    private ClientLevel world;
    private boolean on;
    private boolean failed;

    public ReeledItemWatch(ReeledItemRegistry registry, Function<ItemStack, Optional<SkyblockItem>> reader) {
        this.registry = registry;
        this.reader = reader;
        try {
            ClientEntityEvents.ENTITY_LOAD.register(this::loaded);
        } catch (RuntimeException | LinkageError error) {
            fail(error);
        }
    }

    private void loaded(Entity entity, ClientLevel level) {
        if (!on || level != world || !(entity instanceof ItemEntity)) return;
        try {
            var motion = entity.getDeltaMovement();
            match.appeared(entity.getId(), new Vec3(entity.getX(), entity.getY(), entity.getZ()),
                    new Vec3(motion.x, motion.y, motion.z));
        } catch (RuntimeException | LinkageError error) {
            fail(error);
        }
    }

    public void tick(Minecraft client, boolean skyblock) {
        registry.report(!failed);
        if (failed) return;
        try {
            boolean next = skyblock && client.level != null && client.player != null && registry.wanted();
            if (!next || client.level != world) {
                match.clear();
                reads.clear();
                registry.update(List.of());
            }
            on = next;
            world = next ? client.level : null;
            if (!on) return;
            var player = client.player;
            var hook = player.fishing;
            boolean out = hook != null && !hook.isRemoved();
            var caught = match.tick(out ? hook.getId() : -1,
                    out ? new Vec3(hook.getX(), hook.getY(), hook.getZ()) : null,
                    new Vec3(player.getX(), player.getY(), player.getZ()));
            if (caught.isEmpty()) {
                reads.clear();
                registry.update(List.of());
                return;
            }
            List<ReeledItem> items = new ArrayList<>();
            for (int id : List.copyOf(caught)) {
                if (!(world.getEntity(id) instanceof ItemEntity item) || item.isRemoved()) {
                    match.gone(id);
                    reads.remove(id);
                    continue;
                }
                ItemStack stack = item.getItem();
                Read read = reads.get(id);
                if (read == null || read.stack() != stack) {
                    read = new Read(stack, stack.isEmpty() ? Optional.empty()
                            : reader.apply(stack).or(() -> coins(stack)));
                    reads.put(id, read);
                }
                read.item().ifPresent(found -> items.add(new ReeledItem(id, found)));
            }
            registry.update(items);
        } catch (RuntimeException | LinkageError error) {
            fail(error);
        }
    }

    /** Coins are a head without SkyBlock data. */
    private static Optional<SkyblockItem> coins(ItemStack stack) {
        var profile = stack.is(Items.PLAYER_HEAD) ? stack.get(DataComponents.PROFILE) : null;
        if (profile == null) return Optional.empty();
        return profile.partialProfile().properties().get("textures").stream().findFirst()
                .flatMap(property -> ItemCatalog.textureHash(property.value())).flatMap(CoinHeads::item);
    }

    private void fail(Throwable error) {
        failed = true;
        on = false;
        match.clear();
        reads.clear();
        registry.update(List.of());
        LoggerFactory.getLogger("skyblockultimate").warn("Reeled-in items unavailable this session", error);
    }
}
