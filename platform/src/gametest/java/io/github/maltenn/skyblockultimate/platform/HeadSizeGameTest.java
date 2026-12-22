package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.items.HeadSize;
import io.github.maltenn.skyblockultimate.platform.item.SlotWidgets;
import io.github.maltenn.skyblockultimate.platform.render.HeadSizeHook;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

record HeadSizeGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                        SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    private static final Setting<Boolean> ENABLED = Setting.toggle("items.head_size.enabled", false);

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        boolean creative = context.computeOnClient(c -> c.player.getAbilities().instabuild);
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> List.of(restore(settings, ENABLED),
                restore(settings, HeadSize.SIZE), restore(settings, HeadSize.MENUS), restore(settings, HeadSize.HOTBAR)));
        var server = world.getServer();
        var saved = server.computeOnServer(s -> {
            var inventory = s.getPlayerList().getPlayers().getFirst().getInventory();
            return List.of(inventory.getItem(0).copy(), inventory.getItem(1).copy());
        });
        try {
            if (creative) server.runCommand("gamemode survival @a");
            server.runOnServer(s -> {
                var inventory = s.getPlayerList().getPlayers().getFirst().getInventory();
                inventory.setItem(0, new ItemStack(Items.PLAYER_HEAD, 17));
                inventory.setItem(1, new ItemStack(Items.APPLE));
            });
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                settings.override(HeadSize.SIZE, 115L);
                settings.override(HeadSize.MENUS, true);
                settings.override(HeadSize.HOTBAR, true);
            });
            context.waitTicks(8);
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            verify(false);
            verify(true);
            check.accept("Both head icon paths fired", context.computeOnClient(c -> HeadSizeHook.available()));
        } finally {
            context.setScreen(() -> null);
            server.runOnServer(s -> {
                var inventory = s.getPlayerList().getPlayers().getFirst().getInventory();
                inventory.setItem(0, saved.get(0));
                inventory.setItem(1, saved.get(1));
            });
            context.runOnClient(c -> {
                mod.session().accept(previous);
                restore.forEach(Runnable::run);
                mod.kernel().features().refresh();
            });
            if (creative) server.runCommand("gamemode creative @a");
            context.waitTicks(5);
        }
    }

    private void verify(boolean enabled) {
        context.runOnClient(c -> {
            mod.kernel().settings().override(ENABLED, enabled);
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
        check.accept("Head size " + enabled + " preserves apple and count", context.computeOnClient(c -> {
            var probe = new Probe(c);
            probe.pose().scale(.75f); // Simulate a scaled menu beneath the slot transform.
            for (var widget : SlotWidgets.of(c.gui.screen())) {
                if (widget.slot().container == c.player.getInventory() && widget.slot().getContainerSlot() < 2) {
                    widget.extractRenderState(probe);
                }
            }
            return probe.centred && probe.head == .75f * (enabled ? 1.15f : 1f)
                    && probe.apple == .75f && probe.count == .75f;
        }));
        double[] point = SbuClientGameTest.slotCentre(context, 0, true);
        check.accept("Head slot visible", point != null);
        if (point == null) return;
        context.getInput().setCursorPos(point[0], point[1]);
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
        check.accept("Pick up heads " + enabled, context.computeOnClient(c ->
                c.player.containerMenu.getCarried().is(Items.PLAYER_HEAD)));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
        check.accept("Return heads " + enabled, context.computeOnClient(c ->
                c.player.containerMenu.getCarried().isEmpty() && c.player.getInventory().getItem(0).getCount() == 17));
    }

    private static <T> Runnable restore(SettingsStore settings, Setting<T> key) {
        T previous = settings.get(key);
        return settings.isOverridden(key) ? () -> settings.override(key, previous) : () -> settings.clearOverride(key);
    }

    /** Observe actual widget calls, including vanilla's stack count text, without submitting another frame. */
    private static final class Probe extends GuiGraphicsExtractor {
        private boolean centred;
        private float head;
        private float apple;
        private float count;

        Probe(Minecraft client) {
            super(client, new GuiRenderState(), -1, -1);
        }

        @Override
        public void item(ItemStack stack, int x, int y, int seed) {
            if (stack.is(Items.PLAYER_HEAD)) {
                head = pose().m00();
                var centre = pose().transformPosition(x + 8f, y + 8f, new org.joml.Vector2f());
                centred = Math.abs(centre.x - .75f * (x + 8)) < .001f
                        && Math.abs(centre.y - .75f * (y + 8)) < .001f;
            }
            if (stack.is(Items.APPLE)) apple = pose().m00();
        }

        @Override
        public void text(Font font, String text, int x, int y, int color, boolean shadow) {
            if ("17".equals(text)) count = pose().m00();
        }
    }
}
