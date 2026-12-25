package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.features.items.GuiScale;
import io.github.maltenn.skyblockultimate.platform.item.MenuScaleHook;
import io.github.maltenn.skyblockultimate.platform.item.SlotWidgets;
import io.github.maltenn.skyblockultimate.platform.item.TooltipScrollHost;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractContainerScreenInvoker;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/** Exercises real screen input. Fabric calls the before listeners only after all allow checks pass. */
final class MenuScaleGameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("items.tooltip_scroll.enabled", true);
    private static final Setting<Boolean> SCALE = Setting.toggle("items.gui_scale.enabled", true);
    private static final Setting<Long> STEP = Setting.wholeNumber("items.tooltip_scroll.step", 20, 5, 60);
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final AtomicInteger wheels = new AtomicInteger();
    private volatile boolean overlay;

    MenuScaleGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        boolean creative = context.computeOnClient(client -> client.player.isCreative());
        int original = context.computeOnClient(client -> client.options.guiScale().get());
        var restore = new ArrayList<Runnable>();
        context.runOnClient(client -> {
            for (Setting<?> key : List.of(SCALE, GuiScale.MENU, GuiScale.MENUS, GuiScale.TOOLTIP,
                    GuiScale.WHERE, GuiScale.FIT, GuiScale.MIN, GuiScale.PIXELS, ENABLED, Appearance.LOOK)) {
                restore.add(restore(key));
            }
        });
        try {
            configure(true, 1, "", 1, false);
            scale(2);
            int width = width();
            open();
            checkWidth(1);
            click(13, Items.DIAMOND);
            configure(true, .75, "", 1, false);
            checkWidth(.75);
            observeChest();
            click(13, Items.DIAMOND);
            click(53, Items.APPLE);
            hover(13, 1);
            check.accept("unscaled cursor misses scaled slot 13", hovered() != 13);
            check.accept("afterExtract marker lands on the scaled corner slot", overlay);
            context.takeScreenshot("sbu-menu-scale-075");

            configure(true, 1.5, "", 1, false);
            checkWidth(1.5);
            click(0, Items.STICK);
            click(53, Items.APPLE);
            panel(false);
            context.takeScreenshot("sbu-menu-scale-150");
            scale(4);
            configure(true, 2, "", 1, false);
            check.accept("large chest clamped", factor() > 1 && factor() < 2);
            panel(false);
            click(53, Items.APPLE);
            scale(2);

            close();
            configure(true, 1, "bazaar_item=1.25", 1, false);
            open();
            checkWidth(1);
            check.accept("unknown title leaves overrides alone", context.computeOnClient(client -> {
                var settings = mod.kernel().settings();
                var r = mod.services().menuScale();
                return r.lastMenuType().isEmpty() && GuiScale.command(settings, r, "last 0.8").startsWith("Open a menu and close it")
                        && settings.get(GuiScale.MENUS).equals("bazaar_item=1.25");
            }));
            close();
            if (creative) {
                world.getServer().runCommand("gamemode survival @a");
                context.waitFor(client -> !client.player.hasInfiniteMaterials(), 100);
            }
            configure(true, 1, "player_inventory=1.25", 1, false);
            context.runOnClient(client -> client.gui.setScreen(new InventoryScreen(client.player)));
            context.waitTicks(8);
            checkWidth(1.25);
            check.accept("player inventory recorded", context.computeOnClient(client ->
                    mod.services().menuScale().lastMenuType().orElse("").equals("player_inventory")));
            panel(true);
            context.takeScreenshot("sbu-menu-scale-inventory");
            close();

            configure(true, .75, "", 1.5, false);
            open();
            hover(9, .75);
            int[] box = placed();
            int height = context.computeOnClient(client -> client.getWindow().getGuiScaledHeight());
            check.accept("wide tooltip stays inside window", tooltip() == 1.5 && hovered() == 9
                    && box[0] >= 0 && box[1] >= 0 && box[2] > 0 && box[3] > 0
                    && (box[0] + box[2]) * 1.5 <= width && (box[1] + box[3]) * 1.5 <= height);
            context.takeScreenshot("sbu-tooltip-scale");
            configure(true, .75, "", 1.5, true);
            observeChest();
            hover(8, .75);
            double fit = tooltip();
            check.accept("tall tooltip shrinks before scrolling", hovered() == 8 && fit >= .5 && fit < 1.5);
            if (fit == .5 && placed()[3] + 8 > height / fit) scroll();
            context.getInput().setCursorPos(8, 8);
            context.waitTicks(10);
            configure(true, .75, "", 1.5, false);
            observeChest();
            hover(8, .75);
            check.accept("unfitted tooltip starts at top", tooltip() == 1.5 && placed()[1] == 4);
            scroll();
            close();
            check.accept("HUD width unchanged", width() == width);
            context.setScreen(() -> new ChatScreen("", false));
            check.accept("chat width unchanged", context.computeOnClient(client -> client.gui.screen().width == width));
            context.setScreen(() -> null);
            configure(false, .75, "", 1.5, false);
            open();
            checkWidth(1);
            click(13, Items.DIAMOND);
            check.accept("both scaling hooks healthy", context.computeOnClient(client ->
                    MenuScaleHook.menusApplied() && MenuScaleHook.tooltipsApplied()));
        } finally {
            try {
                close();
            } finally {
                context.runOnClient(client -> {
                    restore.forEach(Runnable::run);
                    mod.kernel().features().refresh();
                });
                if (creative) world.getServer().runCommand("gamemode creative @a");
                scale(original);
            }
        }
    }

    private <T> Runnable restore(Setting<T> key) {
        var settings = mod.kernel().settings();
        T previous = settings.get(key);
        return () -> settings.set(key, previous);
    }

    private void configure(boolean enabled, double menu, String overrides, double tooltip, boolean fit) {
        context.runOnClient(client -> {
            var settings = mod.kernel().settings();
            settings.set(Appearance.LOOK, "classic");
            settings.set(ENABLED, true);
            settings.set(SCALE, enabled);
            settings.set(GuiScale.MENU, menu);
            settings.set(GuiScale.MENUS, overrides);
            settings.set(GuiScale.TOOLTIP, tooltip);
            settings.set(GuiScale.WHERE, "menus");
            settings.set(GuiScale.FIT, fit);
            settings.set(GuiScale.MIN, .5);
            settings.set(GuiScale.PIXELS, false);
            mod.kernel().features().refresh();
        });
        context.waitTicks(3);
    }

    private void close() {
        world.getServer().runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            player.containerMenu.setCarried(ItemStack.EMPTY);
            player.closeContainer();
        });
        context.setScreen(() -> null);
        context.waitTicks(5);
    }

    private int width() {
        return context.computeOnClient(client -> client.getWindow().getGuiScaledWidth());
    }

    private double factor() {
        return context.computeOnClient(client -> (double) MenuScaleHook.factor(client.gui.screen()));
    }

    private double tooltip() {
        return context.computeOnClient(client -> MenuScaleHook.lastTooltipFactor());
    }

    private void checkWidth(double expected) {
        int w = width();
        check.accept("screen layout at " + expected, factor() == expected && context.computeOnClient(client ->
                client.gui.screen().width == Math.ceil(w / expected)));
    }

    private void panel(boolean inventory) {
        check.accept(inventory ? "inventory preview inside panel" : "chest fits at " + factor(),
                context.computeOnClient(client -> {
                    var frame = (ContainerStyle.Frame) client.gui.screen();
                    double f = MenuScaleHook.factor(client.gui.screen());
                    double left = frame.sbuLeft() * f, top = frame.sbuTop() * f;
                    double right = left + frame.sbuWidth() * f, bottom = top + frame.sbuHeight() * f;
                    var entity = MenuScaleHook.lastEntityBounds();
                    return left >= 0 && top >= 0 && right <= client.getWindow().getGuiScaledWidth()
                            && bottom <= client.getWindow().getGuiScaledHeight()
                            && (!inventory || entity[0] >= left && entity[1] >= top && entity[2] <= right
                            && entity[3] <= bottom && entity[2] > entity[0] && entity[3] > entity[1]);
                }));
    }

    private int hovered() {
        return context.computeOnClient(client -> {
            var widget = ((AbstractContainerScreenInvoker) client.gui.screen()).sbu$hoveredSlot();
            return widget == null ? -1 : widget.slot().index;
        });
    }

    private void click(int slot, Item item) {
        double f = factor();
        hover(slot, f);
        check.accept("hover " + slot + " at " + f, hovered() == slot);
        try {
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(5);
            check.accept("pickup " + slot + " at " + f,
                    context.computeOnClient(client -> client.player.containerMenu.getCarried().is(item)));
        } finally {
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(5);
            check.accept("return " + slot + " at " + f,
                    context.computeOnClient(client -> client.player.containerMenu.getCarried().isEmpty()));
        }
    }

    private void scroll() {
        int before = wheels.get();
        long step = context.computeOnClient(client -> mod.kernel().settings().get(STEP));
        context.getInput().scroll(-1);
        context.waitTicks(10);
        check.accept("only tooltip takes wheel", wheels.get() == before
                && context.computeOnClient(client -> TooltipScrollHost.scrollY() == step));
    }

    private void scale(int value) {
        context.runOnClient(client -> {
            client.options.guiScale().set(value);
            client.resizeGui();
            if (value > 0 && client.getWindow().getGuiScale() != value) client.getWindow().setGuiScale(value);
        });
        context.waitTicks(5);
    }

    private static ItemStack stick(int count) {
        var item = new ItemStack(Items.STICK);
        var lore = new ArrayList<Component>();
        for (int i = 1; i <= count; i++) lore.add(Component.literal(count == 1 ? "t".repeat(70) : "Scroll line " + i));
        item.set(DataComponents.LORE, new ItemLore(lore));
        item.set(DataComponents.TOOLTIP_STYLE, Identifier.fromNamespaceAndPath("other_pack", "fancy"));
        return item;
    }

    private void open() {
        var chest = new SimpleContainer(54);
        chest.setItem(0, new ItemStack(Items.STICK));
        chest.setItem(13, new ItemStack(Items.DIAMOND));
        chest.setItem(53, new ItemStack(Items.APPLE));
        chest.setItem(8, stick(40));
        chest.setItem(9, stick(1));
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().openMenu(
                new SimpleMenuProvider((id, inventory, player) -> ChestMenu.sixRows(id, inventory, chest),
                        Component.literal("Gui scale"))));
        context.waitTicks(20);
    }

    // Fabric replaces per-screen events on resize. Attach after the settings tick.
    private void observeChest() {
        context.runOnClient(client -> {
            var screen = client.gui.screen();
            ScreenMouseEvents.beforeMouseScroll(screen).register((s, x, y, h, v) -> wheels.incrementAndGet());
            ScreenEvents.afterExtract(screen).register((s, graphics) -> {
                if (MenuScaleHook.factor(s) != .75f) return;
                for (var widget : SlotWidgets.of(s)) {
                    if (widget.slot().index != 53) continue;
                    int x = widget.getX() + 8, y = widget.getY() + 8;
                    var centre = graphics.pose().transformPosition(x, y, new org.joml.Vector2f());
                    graphics.fill(x - 2, y - 2, x + 2, y + 2, 0xff4488ff);
                    overlay = Math.abs(centre.x - x * .75) < .01 && Math.abs(centre.y - y * .75) < .01;
                }
            });
        });
    }

    private void hover(int slot, double size) {
        double[] point = context.computeOnClient(client -> {
            var screen = client.gui.screen();
            var widget = SlotWidgets.of(screen).stream()
                    .filter(w -> !(w.slot().container instanceof Inventory) && w.slot().getContainerSlot() == slot)
                    .findFirst().orElseThrow();
            double factor = size * client.getWindow().getGuiScale();
            return new double[] {(widget.getX() + 8) * factor, (widget.getY() + 8) * factor};
        });
        context.getInput().setCursorPos(point[0], point[1]);
        context.waitTicks(3);
    }

    private int[] placed() {
        return context.computeOnClient(client -> TooltipScrollHost.lastPlaced());
    }
}
