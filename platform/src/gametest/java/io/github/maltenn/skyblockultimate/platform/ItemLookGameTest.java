package io.github.maltenn.skyblockultimate.platform;

import com.mojang.authlib.GameProfile;
import io.github.maltenn.skyblockultimate.core.item.ItemAppearance;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.item.ItemLookHook;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.PackPictures;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

record ItemLookGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                        SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    /** Hypixel's pack is not here, so a model the game does have stands in for one of the pack's. */
    private void packs() {
        check.accept("A pack model shows only while its pack is loaded", context.computeOnClient(c -> {
            var missing = pictureWith("hypixel_skyblock:item/slayer/enderman/weapons/terminator");
            var loaded = pictureWith("minecraft:diamond");
            return missing.get(DataComponents.ITEM_MODEL).equals(new ItemStack(Items.PAPER).get(DataComponents.ITEM_MODEL))
                    && loaded.is(Items.PAPER)
                    && loaded.get(DataComponents.ITEM_MODEL).equals(Identifier.withDefaultNamespace("diamond"));
        }));
        check.accept("A Catharsis pack is told which item a picture shows", context.computeOnClient(c -> {
            var told = new ArrayList<Identifier>();
            BiConsumer<ItemStack, Identifier> catharsis = (stack, id) -> told.add(id);
            for (Consumer<Object> entry : entrypoints()) entry.accept(catharsis);
            PackPictures.tag(new ItemStack(Items.PAPER), "TERMINATOR");
            PackPictures.itemIds(null);
            return told.equals(List.of(Identifier.fromNamespaceAndPath("skyblock", "terminator")));
        }));
    }

    /** Asked for the way Catharsis does it. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static List<Consumer<Object>> entrypoints() {
        return (List) FabricLoader.getInstance().getEntrypoints("catharsis:imc/item_id", Consumer.class);
    }

    private static ItemStack pictureWith(String model) {
        return MinecraftPainter.build(new ItemAppearance("minecraft:paper", Optional.empty(), OptionalInt.empty(),
                false, Optional.of(model)));
    }

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var server = world.getServer();
        boolean creative = context.computeOnClient(c -> c.player.getAbilities().instabuild);
        int slot = context.computeOnClient(c -> c.player.getInventory().getSelectedSlot());
        var saved = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst()
                .getInventory().getItem(slot).copy());
        var real = SbuClientGameTest.skyblockItem(Items.STICK, "LOOK_TEST", "Real Rod", "LEGENDARY");
        var tag = new CompoundTag();
        tag.putString("id", "LOOK_TEST");
        tag.putString("uuid", "c3e33642-1d14-4f06-a300-6dbbaa136768");
        real.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        try {
            if (creative) server.runCommand("gamemode survival @a");
            context.runOnClient(c -> mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
            server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().setItem(slot, real.copy()));
            context.waitTicks(10);
            context.setScreen(() -> new ChatScreen("", false));
            context.waitTicks(3);
            context.getInput().typeChars("/sbu look glint o");
            context.waitTicks(5);
            check.accept("Look completes both glint choices", context.computeOnClient(c ->
                    mod.services().modCommands().suggest("look glint o").size() == 2));
            context.setScreen(() -> null);
            long hand = context.computeOnClient(c -> ItemLookHook.handDraws());
            long hotbar = context.computeOnClient(c -> ItemLookHook.hotbarDraws());
            context.runOnClient(c -> {
                c.getConnection().sendCommand("sbu look name &bBlue Rod");
                c.getConnection().sendCommand("sbu look glint on");
                c.getConnection().sendCommand("sbu look model minecraft:diamond");
            });
            context.waitTicks(12);
            check.accept("Custom model reached hand and hotbar", context.computeOnClient(c ->
                    ItemLookHook.handDraws() > hand && ItemLookHook.hotbarDraws() > hotbar));
            long inventory = context.computeOnClient(c -> ItemLookHook.inventoryDraws());
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(6);
            check.accept("Custom model, glint and both names leave slot data intact", context.computeOnClient(c -> {
                var stack = c.player.getInventory().getItem(slot);
                var lines = Screen.getTooltipFromItem(c, stack);
                var picture = ItemLookHook.picture(stack, ItemDisplayContext.GUI);
                return ItemLookHook.inventoryDraws() > inventory && picture.is(Items.DIAMOND) && picture.hasFoil()
                        && lines.getFirst().getString().equals("Blue Rod")
                        && lines.get(1).getString().contains("Real Rod")
                        && ItemStack.matches(real, stack) && !stack.hasFoil()
                        && stack.getHoverName().getString().equals("Real Rod");
            }));
            packs();
            armor();
            context.setScreen(() -> {
                var inv = Minecraft.getInstance().player.getInventory();
                return new ContainerScreen(ChestMenu.threeRows(1, inv), inv, Component.literal("Auction House"));
            });
            check.accept("Server menus always show real items", context.computeOnClient(c -> {
                var stack = c.player.getMainHandItem();
                return ItemLookHook.picture(stack, ItemDisplayContext.GUI) == stack
                        && Screen.getTooltipFromItem(c, stack).getFirst().getString().equals("Real Rod");
            }));
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                mod.services().modCommands().run("look reset");
                mod.session().accept(previous);
            });
            server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().setItem(slot, saved));
            if (creative) server.runCommand("gamemode creative @a");
            context.waitTicks(5);
        }
    }

    private static ItemStack piece(Item item, String id) {
        var real = SbuClientGameTest.skyblockItem(item, id, id);
        var tag = new CompoundTag();
        tag.putString("id", id);
        tag.putString("uuid", UUID.randomUUID().toString());
        real.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return real;
    }

    private static ItemCatalog fixture() {
        String texture = """
                {"textures":{"SKIN":{"url":"https://textures.minecraft.net/texture/%s"}}}
                """.formatted("a".repeat(64));
        String json = """
                {"items":[{"id":"LOOK_MASK","material":"SKULL_ITEM","name":"Mask","skin":"%s"}]}
                """.formatted(Base64.getEncoder().encodeToString(texture.getBytes(StandardCharsets.UTF_8)));
        try {
            return ItemCatalog.parse(json.getBytes(StandardCharsets.UTF_8));
        } catch (Exception invalid) {
            throw new AssertionError(invalid);
        }
    }

    private void armor() {
        var server = world.getServer();
        var chest = piece(Items.LEATHER_CHESTPLATE, "LOOK_CHEST");
        var helmet = piece(Items.IRON_HELMET, "LOOK_HELMET");
        var catalog = fixture();
        var saved = server.computeOnServer(s -> {
            var player = s.getPlayerList().getPlayers().getFirst();
            return new ItemStack[]{player.getItemBySlot(EquipmentSlot.HEAD).copy(),
                    player.getItemBySlot(EquipmentSlot.CHEST).copy()};
        });
        try {
            context.setScreen(() -> null);
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                player.setItemSlot(EquipmentSlot.CHEST, chest.copy());
                player.setItemSlot(EquipmentSlot.HEAD, helmet.copy());
            });
            context.waitTicks(10);
            check.accept("A held stick rejects all armor looks", context.computeOnClient(c -> {
                var commands = mod.services().modCommands();
                return !commands.run("look dye #445566").done() && !commands.run("look trim gold spire").done()
                        && !commands.run("look head LOOK_MASK").done();
            }));
            context.runOnClient(c -> {
                ItemLookHook.armorCatalog(() -> catalog);
                c.getConnection().sendCommand("sbu look chestplate dye #123456");
                c.getConnection().sendCommand("sbu look chestplate trim gold spire");
                c.getConnection().sendCommand("sbu look helmet head LOOK_MASK");
            });
            check.accept("Worn completion offers a real trim and catalogue head", context.computeOnClient(c ->
                    mod.services().modCommands().suggest("look chestplate trim gold sp").contains("look chestplate trim gold spire")
                    && mod.services().modCommands().suggest("look helmet head LOOK_").contains("look helmet head LOOK_MASK")));
            long beforeChest = context.computeOnClient(c -> ItemLookHook.chestDraws());
            long beforeHead = context.computeOnClient(c -> ItemLookHook.headDraws());
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(8);
            check.accept("Inventory avatar draws local dye, trim and skull", context.computeOnClient(c ->
                    ItemLookHook.chestDraws() > beforeChest && ItemLookHook.headDraws() > beforeHead));
            check.accept("Avatar looks leave both real stacks and a second player intact", context.computeOnClient(c -> {
                var other = new RemotePlayer(c.level, new GameProfile(UUID.randomUUID(), "LookOther"));
                other.setId(-1123); // the renderer refuses an entity without one
                other.setItemSlot(EquipmentSlot.HEAD, helmet.copy());
                other.setItemSlot(EquipmentSlot.CHEST, chest.copy());
                var renderer = c.getEntityRenderDispatcher();
                var local = (AvatarRenderState) renderer.getRenderer(c.player).createRenderState(c.player, 1f);
                var remote = (AvatarRenderState) renderer.getRenderer(other).createRenderState(other, 1f);
                var color = local.chestEquipment.get(DataComponents.DYED_COLOR);
                return color != null && color.rgb() == 0x123456 && local.chestEquipment.has(DataComponents.TRIM)
                        && local.wornHeadProfile != null && local.headEquipment.isEmpty()
                        && ItemStack.matches(c.player.getItemBySlot(EquipmentSlot.CHEST), chest)
                        && ItemStack.matches(c.player.getItemBySlot(EquipmentSlot.HEAD), helmet)
                        && ItemStack.matches(remote.chestEquipment, chest)
                        && ItemStack.matches(remote.headEquipment, helmet) && remote.wornHeadProfile == null;
            }));
            context.setScreen(() -> {
                var inv = Minecraft.getInstance().player.getInventory();
                return new ContainerScreen(ChestMenu.threeRows(1, inv), inv, Component.literal("Auction House"));
            });
            check.accept("Server screens also suppress equipment pictures", context.computeOnClient(c -> {
                var stack = c.player.getItemBySlot(EquipmentSlot.CHEST);
                var state = (AvatarRenderState) c.getEntityRenderDispatcher().getRenderer(c.player)
                        .createRenderState(c.player, 1f);
                return ItemLookHook.picture(stack, ItemDisplayContext.GUI) == stack
                        && ItemStack.matches(state.chestEquipment, chest) && state.wornHeadProfile == null;
            }));
        } finally {
            context.runOnClient(c -> {
                mod.services().modCommands().run("look chestplate reset");
                mod.services().modCommands().run("look helmet reset");
                ItemLookHook.armorCatalog(mod.items()::catalog);
            });
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                player.setItemSlot(EquipmentSlot.HEAD, saved[0]);
                player.setItemSlot(EquipmentSlot.CHEST, saved[1]);
            });
        }
    }
}
