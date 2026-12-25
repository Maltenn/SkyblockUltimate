package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.render.DropOutlines;
import io.github.maltenn.skyblockultimate.api.render.DropSizes;
import io.github.maltenn.skyblockultimate.api.render.FarTerrain;
import io.github.maltenn.skyblockultimate.api.render.HeldItems;
import io.github.maltenn.skyblockultimate.api.text.ChatPeek;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.chat.ChatPeekHook;
import io.github.maltenn.skyblockultimate.platform.render.DropOutlineHook;
import io.github.maltenn.skyblockultimate.platform.render.DropSizeHook;
import io.github.maltenn.skyblockultimate.platform.render.HeldItemHook;
import io.github.maltenn.skyblockultimate.platform.terrain.FarTerrainHook;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** An error inside a drawing hook: that hook switches itself off, says so, and the game draws on as without us. */
final class HookFailGameTest {
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    HookFailGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    /** A drop whose item cannot be read. */
    private static final class Broken extends ItemEntity {
        private boolean broken;

        Broken(ClientLevel level, double x, double y, double z) {
            super(level, x, y, z, new ItemStack(Items.DIAMOND_SWORD));
            setId(1_800_000);
            broken = true;
        }

        @Override
        public ItemStack getItem() {
            if (broken) throw new IllegalStateException("game test");
            return super.getItem();
        }
    }

    void run() {
        context.runOnClient(c -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
        });
        context.waitTicks(5);
        float pitch = context.computeOnClient(c -> c.player.getXRot());
        try {
            drops();
            hand();
            chat();
            terrain();
        } finally {
            world.getServer().runCommand("kill @e[tag=sbu_fail]");
            world.getServer().runCommand("clear @a");
            context.runOnClient(c -> c.player.setXRot(pitch));
            context.waitTicks(5);
        }
    }

    private void drops() {
        world.getServer().runCommand("execute at @p rotated ~ 0 run summon item ^ ^ ^3 {Tags:[\"sbu_fail\"],NoGravity:1b,PickupDelay:32767,"
                + "Age:-32768,Item:{id:\"minecraft:diamond_sword\",count:1,components:{\"minecraft:tooltip_style\":\"hypixel_skyblock:legendary\"}}}");
        check.accept("a drop lies there", until(() -> drop() != null));
        var sizes = service(DropSizes.class);
        var outlines = service(DropOutlines.class);
        var size = context.computeOnClient(c -> sizes.show(Map.of(Rarity.LEGENDARY, 150)));
        var outline = context.computeOnClient(c -> outlines.show(new DropOutlines.Rules(Map.of(Rarity.LEGENDARY, 0xFFAA00), 24, 40)));
        try {
            check.accept("size and outline work", until(() -> sizes.available() && outlines.available() && scale() == 1.5f
                    && outline() == 0xFFFFAA00));
            context.runOnClient(c -> DropOutlineHook.collect(new Broken(c.level, 0, 0, 0), new ItemEntityRenderState()));
            check.accept("an error ends the outlines", client(() -> !DropOutlineHook.available() && !outlines.available() && outline() == 0));
            check.accept("and only them", client(() -> DropSizeHook.available() && scale() == 1.5f));
            context.runOnClient(c -> {
                var type = c.getEntityRenderDispatcher().getRenderer(drop()).createRenderState(drop(), 1f);
                DropSizeHook.extract(new Broken(c.level, 0, 0, 0), (ItemEntityRenderState) type);
            });
            check.accept("an error ends the sizes", client(() -> !DropSizeHook.available() && !sizes.available() && scale() == 1f));
            drawsOn("drops");
            check.accept("both stay off", client(() -> !sizes.available() && !outlines.available() && scale() == 1f && outline() == 0));
        } finally {
            context.runOnClient(c -> {
                size.close();
                outline.close();
                set(DropSizeHook.class, "failed", false);
                set(DropOutlineHook.class, "failed", false);
            });
            context.waitTicks(3);
        }
        var again = context.computeOnClient(c -> sizes.show(Map.of(Rarity.LEGENDARY, 125)));
        check.accept("the next session has them again", until(() -> sizes.available() && outlines.available() && scale() == 1.25f));
        context.runOnClient(c -> again.close());
        context.waitTicks(2);
    }

    private static ItemEntity drop() {
        for (var entity : Minecraft.getInstance().level.entitiesForRendering()) {
            if (entity instanceof ItemEntity item && item.getItem().is(Items.DIAMOND_SWORD)
                    && item.distanceTo(Minecraft.getInstance().player) < 8) return item;
        }
        return null;
    }

    private static ItemEntityRenderState state() {
        var item = drop();
        return (ItemEntityRenderState) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(item).createRenderState(item, 1f);
    }

    private static float scale() {
        return ((DropSizeHook.State) state()).sbu$dropSize();
    }

    private static int outline() {
        var state = state();
        DropOutlineHook.collect(drop(), state);
        DropOutlineHook.finish(Minecraft.getInstance().gameRenderer.mainCamera());
        return state.outlineColor;
    }

    private void hand() {
        world.getServer().runOnServer(s -> s.getPlayerList().getPlayers().getFirst()
                .setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE)));
        context.waitFor(c -> c.player.getMainHandItem().is(Items.DIAMOND_PICKAXE), 100);
        var items = service(HeldItems.class);
        var handle = context.computeOnClient(c -> items.show(new HeldItems.View(80, 0, 0, 0, 100, true, true)));
        try {
            long before = client(HeldItemHook::transformedHands);
            check.accept("the held item is drawn our way", until(() -> items.available() && HeldItemHook.transformedHands() > before));
            context.waitFor(c -> !c.player.isSwinging(), 100);
            context.runOnClient(c -> HeldItemHook.use(c.player, InteractionHand.MAIN_HAND, null));
            check.accept("an error ends that", client(() -> !HeldItemHook.available()) && until(() -> !items.available()));
            long after = client(HeldItemHook::transformedHands);
            drawsOn("hand");
            check.accept("the game draws the hand by itself", client(HeldItemHook::transformedHands) == after);
            context.runOnClient(c -> set(HeldItemHook.class, "failed", false));
            check.accept("the next session has it again", until(() -> items.available() && HeldItemHook.transformedHands() > after));
        } finally {
            context.runOnClient(c -> {
                set(HeldItemHook.class, "failed", false);
                handle.close();
            });
            context.waitTicks(3);
        }
    }

    private void chat() {
        var peek = service(ChatPeek.class);
        var key = KeyMapping.get("key.skyblockultimate.chat_peek");
        var bound = KeyMappingHelper.getBoundKeyOf(key);
        var handle = context.computeOnClient(c -> {
            key.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_J));
            KeyMapping.resetMapping();
            for (int i = 1; i <= 60; i++) c.gui.hud.getChat().addClientSystemMessage(net.minecraft.network.chat.Component.literal("Line " + i));
            return peek.apply(new ChatPeek.Config("hold", true));
        });
        try {
            check.accept("chat peek is there", until(peek::available));
            context.getInput().holdKey(InputConstants.KEY_J);
            check.accept("holding the key opens it", until(peek::open));
            context.getInput().scroll(1);
            check.accept("and it scrolls", until(() -> scrolled() > 0));
            context.runOnClient(c -> ChatPeekHook.install(mod.services().chatPeek(), () -> {
                throw new IllegalStateException("game test");
            }));
            check.accept("an error closes it", until(() -> !peek.available() && !peek.open() && !ChatPeekHook.open() && !ChatPeekHook.available()));
            check.accept("back at the newest line", client(HookFailGameTest::scrolled) == 0);
            drawsOn("chat");
            check.accept("the key does nothing any more", client(() -> !peek.open() && !ChatPeekHook.open()));
        } finally {
            context.getInput().releaseKey(InputConstants.KEY_J);
            context.runOnClient(c -> {
                ChatPeekHook.install(mod.services().chatPeek(), () -> mod.session().context().onSkyblock());
                set(ChatPeekHook.class, "failed", false);
                set(ChatPeekHook.class, "probingOrOpen", true);
            });
            context.waitTicks(3);
        }
        context.getInput().holdKey(InputConstants.KEY_J);
        check.accept("the next session peeks again", until(() -> peek.available() && peek.open()));
        context.getInput().releaseKey(InputConstants.KEY_J);
        check.accept("until the key is let go", until(() -> !peek.open()));
        context.runOnClient(c -> {
            handle.close();
            key.setKey(bound);
            KeyMapping.resetMapping();
            c.gui.hud.getChat().clearMessages(false);
        });
        context.waitTicks(2);
    }

    private static int scrolled() {
        return ((ChatPeekHook.ChatApplied) Minecraft.getInstance().gui.hud.getChat()).sbu$peekScroll();
    }

    private void terrain() {
        var terrain = service(FarTerrain.class);
        int near = 4;
        var handle = context.computeOnClient(c -> terrain.request(new FarTerrain.Request(24, false)));
        Object skyblock = context.computeOnClient(c -> get(FarTerrainHook.class, "onSkyblock"));
        try {
            check.accept("far terrain runs " + client(terrain::status), until(() -> terrain.status().state() == FarTerrain.State.ON
                    && FarTerrainHook.distance(near) == 24));
            context.runOnClient(c -> set(FarTerrainHook.class, "onSkyblock", (BooleanSupplier) () -> {
                throw new IllegalStateException("game test");
            }));
            check.accept("an error switches it off", until(() -> terrain.status().state() == FarTerrain.State.UNAVAILABLE));
            check.accept("the game's own distance counts", client(() -> FarTerrainHook.distance(near)) == near);
            drawsOn("terrain");
            context.runOnClient(c -> {
                set(FarTerrainHook.class, "onSkyblock", skyblock);
                set(FarTerrainHook.class, "blocked", null);
            });
            check.accept("the next session has it again", until(() -> terrain.status().state() == FarTerrain.State.ON));
        } finally {
            context.runOnClient(c -> {
                set(FarTerrainHook.class, "onSkyblock", skyblock);
                set(FarTerrainHook.class, "blocked", null);
                handle.close();
                terrain.forget();
            });
            context.waitTicks(10);
        }
    }

    /** Frames keep coming and the world keeps ticking. */
    private void drawsOn(String what) {
        long tick = client(() -> Minecraft.getInstance().level.getGameTime());
        long frames = client(() -> mod.hud().frames());
        check.accept("the game draws on without it (" + what + ")", until(() -> Minecraft.getInstance().level.getGameTime() > tick + 10
                && mod.hud().frames() > frames + 5));
        context.takeScreenshot("sbu-fail-" + what);
    }

    /** A failure lasts until the game restarts. The other sections still need the hooks. */
    private static void set(Class<?> hook, String name, Object value) {
        try {
            var field = hook.getDeclaredField(name);
            field.setAccessible(true);
            field.set(null, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static Object get(Class<?> hook, String name) {
        try {
            var field = hook.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private <T> T service(Class<T> type) {
        return client(() -> mod.kernel().services().get(type));
    }

    private boolean until(BooleanSupplier state) {
        for (int i = 0; i < 200; i++) {
            if (client(state::getAsBoolean)) return true;
            context.waitTick();
        }
        return false;
    }

    private <T> T client(Supplier<T> read) {
        return context.computeOnClient(c -> read.get());
    }
}
