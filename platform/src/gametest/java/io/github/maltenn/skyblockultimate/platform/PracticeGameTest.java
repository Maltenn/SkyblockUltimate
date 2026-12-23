package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.alert.SoundLibrary;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.features.dungeons.TermPractice;
import io.github.maltenn.skyblockultimate.platform.item.SlotWidgets;
import io.github.maltenn.skyblockultimate.platform.menu.ClientMenuScreen;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import io.netty.channel.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

record PracticeGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                        BiConsumer<String, Boolean> check) {
    void run() {
        var packets = new AtomicInteger();
        var pipeline = context.computeOnClient(c -> monitor(c.getConnection().getConnection(), packets));
        var before = context.computeOnClient(PracticeGameTest::inventory);
        try {
            long panels = context.computeOnClient(c -> ContainerStyle.panelsDrawn());
            context.getInput().setCursorPos(1, 1);
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_MIDDLE);
            context.waitTicks(2);
            command(" order");
            check.accept("practice Order chest", context.computeOnClient(c -> {
                var screen = screen(c);
                screen.resize(screen.width, screen.height);
                return screen.getMenu().containerId == 0 && screen.getTitle().getString().equals("Click in order!")
                        && screen.getMenu().slots.stream().filter(s -> s.container == screen.getMenu().getContainer()
                        && s.getItem().is(Items.STAINED_GLASS_PANE.red())).count() == 14;
            }));
            context.waitTicks(3);
            isolated();
            check.accept("practice container skin drawn", context.computeOnClient(c -> ContainerStyle.panelsDrawn()) > panels);
            context.takeScreenshot("sbu-practice-order");
            int first = red(1);
            point(first);
            context.getInput().holdShift();
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.getInput().releaseShift();
            check.accept("practice Shift alone leaves pane 1 red", first == red(1));
            context.getInput().pressKey(InputConstants.KEY_1);
            context.waitTicks(2);
            check.accept("practice shift and hotbar ignored", first == red(1));
            solveOrder();
            check.accept("practice order time", context.computeOnClient(c -> mod.session().values()
                    .get(ValueKey.of("dungeon.practice_best_order", Double.class)).isPresent()));
            context.takeScreenshot("sbu-practice-start");
            click(10);
            int second = red(2);
            var enabled = Setting.toggle("dungeons.term_sounds.enabled", false);
            var notes = new java.util.ArrayList<String>();
            var restore = context.computeOnClient(c -> {
                var settings = mod.kernel().settings();
                boolean overridden = settings.isOverridden(enabled);
                boolean previous = settings.get(enabled);
                settings.override(enabled, true);
                var listener = mod.services().alerts().listen(new SoundLibrary.Listener() {
                    public void played(SoundChoice choice) { notes.add(choice.name()); }
                    public void missing(String name, String route) {}
                    public void rescanned(long files) {}
                });
                return (Runnable) () -> {
                    listener.close();
                    if (overridden) settings.override(enabled, previous);
                    else settings.clearOverride(enabled);
                };
            });
            try {
                click(second);
                check.accept("practice wrong click unchanged and silent", second == red(2) && notes.isEmpty());
                solveOrder();
                check.accept("practice 13 clicks then one finish", notes.size() == 14
                        && notes.subList(0, 13).stream().allMatch("ping"::equals)
                        && notes.getLast().equals("level_up"));
            } finally {
                context.runOnClient(c -> restore.run());
            }
            check.accept("practice one miss", context.computeOnClient(c ->
                    mod.session().values().get(TermPractice.MISSES).orElseThrow() == 1L));
            escape();

            command(" panes 100");
            int pane = red(0);
            // Keep both tick boundaries inside one client callback, independent of test runner speed.
            check.accept("practice 100 ms takes two ticks", context.computeOnClient(c -> {
                var screen = screen(c);
                var widget = SlotWidgets.of(screen).stream().filter(w -> w.slot().index == pane).findFirst().orElseThrow();
                screen.mouseClicked(new MouseButtonEvent(widget.getX() + 9, widget.getY() + 9,
                        new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
                var slot = widget.slot();
                if (!slot.getItem().is(Items.STAINED_GLASS_PANE.red())) return false;
                screen.tick();
                if (!slot.getItem().is(Items.STAINED_GLASS_PANE.red())) return false;
                screen.tick();
                return slot.getItem().is(Items.STAINED_GLASS_PANE.lime());
            }));
            isolated();
            escape();
            command("");
            isolated();
            escape();
            check.accept("practice inventory untouched", context.computeOnClient(c ->
                    IntStream.range(0, before.size()).allMatch(i ->
                            ItemStack.matches(before.get(i), c.player.getInventory().getItem(i)))
                            && c.player.containerMenu == c.player.inventoryMenu
                            && c.player.containerMenu.getCarried().isEmpty()));
            check.accept("practice no container clicks", packets.get() == 0);
        } finally {
            context.runOnClient(c -> {
                pipeline.remove("sbu-practice-test");
                if (c.gui.screen() instanceof ClientMenuScreen menu) menu.onClose();
            });
        }
        normalChest();
    }

    private void normalChest() {
        world.getServer().runOnServer(server -> {
            var chest = new SimpleContainer(27);
            chest.setItem(0, new ItemStack(Items.APPLE));
            server.getPlayerList().getPlayers().getFirst().openMenu(new SimpleMenuProvider(
                    (id, inventory, player) -> ChestMenu.threeRows(id, inventory, chest), Component.literal("Chest")));
        });
        context.waitTicks(10);
        check.accept("normal chest still captured", context.computeOnClient(c ->
                mod.session().menu().isPresent() && mod.session().menuContents().isPresent()));
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().closeContainer());
        context.waitTicks(5);
    }

    private static List<ItemStack> inventory(Minecraft client) {
        var inventory = client.player.getInventory();
        return IntStream.range(0, inventory.getContainerSize()).mapToObj(i -> inventory.getItem(i).copy()).toList();
    }

    // Test-only observer on the integrated connection, before packets are encoded.
    private static ChannelPipeline monitor(Connection connection, AtomicInteger clicks) {
        try {
            var field = Connection.class.getDeclaredField("channel");
            field.setAccessible(true);
            var pipeline = ((Channel) field.get(connection)).pipeline();
            pipeline.addBefore(pipeline.context(connection).name(), "sbu-practice-test", new ChannelOutboundHandlerAdapter() {
                @Override
                public void write(ChannelHandlerContext ctx, Object message, ChannelPromise promise) {
                    if (message instanceof ServerboundContainerClickPacket) clicks.incrementAndGet();
                    ctx.write(message, promise);
                }
            });
            return pipeline;
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private void isolated() {
        // After the capture queue drains, GameSession retains the raw facts even outside SkyBlock.
        check.accept("practice no menu facts or live state", context.computeOnClient(c ->
                c.gui.screen() instanceof ClientMenuScreen && mod.session().menu().isEmpty()
                        && mod.session().menuContents().isEmpty()
                        && mod.kernel().services().get(SkyblockState.class).menu().isEmpty()));
    }

    private void command(String args) {
        context.runOnClient(c -> c.getConnection().sendCommand("sbu practice" + args));
        context.waitTicks(5);
    }

    private void escape() {
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
        check.accept("practice released", context.computeOnClient(c -> c.gui.screen() == null
                && !mod.session().values().get(TermPractice.ACTIVE).orElseThrow()));
    }

    private static ClientMenuScreen screen(Minecraft client) { return (ClientMenuScreen) client.gui.screen(); }

    private int red(int number) {
        return context.computeOnClient(c -> {
            var menu = screen(c).getMenu();
            return menu.slots.stream().filter(s -> s.container == menu.getContainer()
                    && s.getItem().is(Items.STAINED_GLASS_PANE.red())
                    && (number == 0 || s.getItem().getCount() == number)).findFirst().orElseThrow().index;
        });
    }

    private void solveOrder() {
        for (int number = 1; number <= 14; number++) {
            int index = red(number);
            click(index);
            if (number < 14) check.accept("practice lime " + number, context.computeOnClient(c ->
                    screen(c).getMenu().getSlot(index).getItem().is(Items.STAINED_GLASS_PANE.lime())));
        }
        check.accept("practice returned to start", context.computeOnClient(c ->
                screen(c).getTitle().getString().equals("Terminal practice")));
        isolated();
    }

    private void point(int index) {
        var xy = context.computeOnClient(c -> {
            var slot = SlotWidgets.of(screen(c)).stream().filter(w -> w.slot().index == index).findFirst().orElseThrow();
            double scale = c.getWindow().getGuiScale();
            return new double[]{(slot.getX() + 9) * scale, (slot.getY() + 9) * scale};
        });
        context.getInput().setCursorPos(xy[0], xy[1]);
        context.waitTicks(2);
    }

    private void click(int index) {
        point(index);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }
}
