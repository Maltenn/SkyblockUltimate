package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.features.items.MuseumFixture;
import io.github.maltenn.skyblockultimate.platform.compat.RecipeStacks;
import io.github.maltenn.skyblockultimate.platform.item.ItemHooks;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.menu.ClientMenuScreen;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Items;

record RecipeBookGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                          BiConsumer<String, Boolean> check) {
    /** The recipe viewers show no price keys: every item of the bundled recipes has a name in words. */
    static void names(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
        context.runOnClient(c -> {
            check.accept("viewer names a book by its enchantment", "Looting V Book".equals(name("ENCHANTMENT_LOOTING_NEW_5")));
            check.accept("viewer names a shard by its creature", "Bogged Shard".equals(name("SHARD_SEA_ARCHER")));
            check.accept("viewer names a potion as the game does", "Speed V Potion".equals(name("POTION_SPEED;5")));
            var raw = java.util.Arrays.stream(RecipeKind.values()).flatMap(kind -> mod.services().recipes().byKind(kind).stream())
                    .flatMap(r -> java.util.stream.Stream.concat(r.inputs().stream(), r.outputs().stream()))
                    .map(part -> name(part.key())).filter(name -> name.matches(".*[_;].*")).distinct().toList();
            check.accept("no viewer item shows a raw id " + raw, raw.isEmpty());
        });
    }

    private static String name(String key) {
        return RecipeStacks.stack(new RecipeStack(key, 1, 0)).getHoverName().getString();
    }

    void run() {
        names(context, mod, check);
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var mapping = context.computeOnClient(c -> KeyMapping.get("key.skyblockultimate.item_recipe"));
        var original = context.computeOnClient(c -> KeyMappingHelper.getBoundKeyOf(mapping));
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                mapping.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_F6));
            });
            context.waitTicks(5); // features settle on the new island first
            context.runOnClient(c -> c.getConnection().sendCommand("sbu recipe hyper"));
            for (int i = 0; i < 40 && context.computeOnClient(c -> c.gui.screen() == null); i++) context.waitTick();
            context.waitTicks(2);
            int result = context.computeOnClient(c -> {
                var menu = ((ClientMenuScreen) c.gui.screen()).getMenu();
                return IntStream.range(0, 45).filter(i -> menu.getSlot(i).getItem().getHoverName()
                        .getString().equalsIgnoreCase("Hyperion")).findFirst().orElseThrow();
            });
            click(result);
            check.accept("recipe output and catalogue icon", context.computeOnClient(c -> {
                var stack = ((ClientMenuScreen) c.gui.screen()).getMenu().getSlot(25).getItem();
                return stack.getHoverName().getString().equalsIgnoreCase("Hyperion")
                        && mod.items().catalog().appearance("HYPERION").map(icon ->
                        stack.is(MinecraftPainter.build(icon).getItem())).orElseGet(() -> stack.is(Items.PAPER));
            }));
            click(20);
            check.accept("ingredient opens its recipe", !hyperion());
            click(51);
            check.accept("recipe history", hyperion());
            click(52);
            check.accept("recipe closed", context.computeOnClient(c -> c.gui.screen() == null));

            var chest = new SimpleContainer(27);
            chest.setItem(13, SbuClientGameTest.skyblockItem(Items.IRON_SWORD, "HYPERION", "Sword"));
            SbuClientGameTest.open(context, world, chest, 3, "Chest");
            var parent = context.computeOnClient(c -> c.gui.screen());
            point(13);
            context.getInput().pressKey(InputConstants.KEY_F6);
            context.waitTicks(4);
            check.accept("recipe key reads custom id", hyperion());
            click(52);
            check.accept("recipe returns to same chest", context.computeOnClient(c -> c.gui.screen() == parent));
            museumRecipe();
            crafting();
        } finally {
            context.runOnClient(c -> {
                if (c.gui.screen() instanceof ClientMenuScreen book) book.onClose();
                mapping.setKey(original);
                mod.session().accept(previous);
            });
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
            context.waitTicks(5);
        }
    }

    private void museumRecipe() {
        var chest = context.computeOnClient(c -> c.player.containerMenu);
        // Command buttons stay quiet in creative mode, which the test world is in.
        boolean creative = context.computeOnClient(c -> c.player.getAbilities().instabuild);
        context.runOnClient(c -> c.player.getAbilities().instabuild = false);
        var fixture = context.computeOnClient(c -> MuseumFixture.install(mod.services().menuPanels(),
                mod.kernel().services().get(Prices.class)));
        try {
            context.waitTicks(12);
            double[] point = context.computeOnClient(c -> {
                var card = mod.menuExtras().panelBounds().orElseThrow();
                double scale = c.getWindow().getGuiScale();
                for (int y = 0; y < card.height(); y++) {
                    var button = mod.services().menuPanels().partAt(20, y).flatMap(part -> part.click());
                    if (button.isPresent() && button.get().id().equals("museum_recipe")) {
                        return new double[] {(card.x() + 20) * scale, (card.y() + y + 3) * scale};
                    }
                }
                throw new AssertionError("Missing Museum recipe button");
            });
            context.getInput().setCursorPos(point[0], point[1]);
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            for (int i = 0; i < 40 && context.computeOnClient(c -> !(c.gui.screen() instanceof ClientMenuScreen)); i++)
                context.waitTick();
            check.accept("unpriced Museum row opens the recipe book", context.computeOnClient(c ->
                    c.gui.screen() instanceof ClientMenuScreen && !chest.getSlot(13).getItem().isEmpty()));
        } finally {
            context.runOnClient(c -> {
                fixture.close();
                c.player.getAbilities().instabuild = creative;
                if (c.gui.screen() instanceof ClientMenuScreen book) book.onClose();
            });
        }
    }

    private void crafting() {
        var chest = new SimpleContainer(54);
        chest.setItem(16, SbuClientGameTest.skyblockItem(Items.IRON_SWORD, "HYPERION", "Hyperion"));
        SbuClientGameTest.open(context, world, chest, 6, "Craft Item");
        var table = context.computeOnClient(c -> c.gui.screen());
        point(16);
        context.getInput().pressKey(InputConstants.KEY_F6);
        context.waitTicks(4);
        click(41);
        click(39);
        long before = context.computeOnClient(c -> ItemHooks.ghostsDrawn());
        context.waitTicks(8);
        check.accept("manual guide draws ghosts over empty slots on original table", context.computeOnClient(c ->
                c.gui.screen() == table && ItemHooks.ghostsDrawn() > before
                        && c.player.containerMenu.getSlot(10).getItem().isEmpty()));
        point(16);
        context.waitTicks(8);
        check.accept("crafting panel leaves quick craft tooltip clear", context.computeOnClient(c -> {
            int[] tip = TooltipStyle.lastShown(Pace.recent(200));
            Rect card = mod.menuExtras().panelBounds().orElse(null);
            return tip != null && card != null && !card.intersects(new Rect(tip[0], tip[1], tip[2], tip[3]));
        }));
        context.takeScreenshot("sbu-crafting-guide");
        point(10);
        context.getInput().pressKey(InputConstants.KEY_F6);
        context.waitTicks(4);
        check.accept("empty table slot opens crafting search", context.computeOnClient(c ->
                c.gui.screen() instanceof ClientMenuScreen));
        click(50);
        click(0);
        check.accept("pinned guide returns to same table", context.computeOnClient(c -> c.gui.screen() == table));
        context.waitTicks(12);
        double[] at = context.computeOnClient(c -> {
            var card = mod.menuExtras().panelBounds().orElseThrow();
            double scale = c.getWindow().getGuiScale();
            for (int y = 0; y < card.height(); y++) {
                var part = mod.services().menuPanels().partAt(20, y);
                if (part.flatMap(p -> p.local()).isPresent())
                    return new double[] {(card.x() + 20) * scale, (card.y() + y + 3) * scale};
            }
            throw new AssertionError("Missing clear guide control");
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
        long cleared = context.computeOnClient(c -> ItemHooks.ghostsDrawn());
        context.waitTicks(4);
        check.accept("clear guide stops ghosts without touching slots", context.computeOnClient(c ->
                c.gui.screen() == table && ItemHooks.ghostsDrawn() == cleared
                        && !c.player.containerMenu.getSlot(16).getItem().isEmpty()));
    }

    private boolean hyperion() {
        return context.computeOnClient(c -> c.gui.screen() instanceof ClientMenuScreen book
                && book.getMenu().getSlot(25).getItem().getHoverName().getString().equalsIgnoreCase("Hyperion"));
    }

    private void point(int slot) {
        var pos = SbuClientGameTest.slotCentre(context, slot, false);
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTicks(2);
    }

    private void click(int slot) {
        point(slot);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }
}
