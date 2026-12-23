package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.platform.item.SlotWidgets;
import io.github.maltenn.skyblockultimate.platform.item.TooltipScrollHost;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/** Exercises real screen input. Fabric calls the before listeners only after all allow checks pass. */
final class TooltipScrollGameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("items.tooltip_scroll.enabled", true);
    private static final Setting<Long> STEP = Setting.wholeNumber("items.tooltip_scroll.step", 20, 5, 60);
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final AtomicInteger wheels = new AtomicInteger();
    private final AtomicInteger keys = new AtomicInteger();

    TooltipScrollGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        int scale = context.computeOnClient(client -> client.options.guiScale().get());
        String look = context.computeOnClient(client -> mod.kernel().settings().get(Appearance.LOOK));
        boolean enabled = context.computeOnClient(client -> mod.kernel().settings().get(ENABLED));
        try {
            configure("classic", true);
            check.accept("stored enchantment is hidden only while matching lore is visible", context.computeOnClient(client -> {
                var book = SbuClientGameTest.skyblockItem(Items.ENCHANTED_BOOK, "ENCHANTED_BOOK",
                        "Enchanted Book", "Efficiency 5, Silk Touch I", "", "RARE");
                var enchants = client.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                var efficiency = enchants.getOrThrow(Enchantments.EFFICIENCY);
                book.enchant(efficiency, 5);
                var vanilla = Enchantment.getFullname(efficiency, 5);
                var calls = new AtomicInteger();
                var probe = mod.services().tooltips().filterEnchantments(Id.of("test.enchant_cache"), (lore, entries) -> {
                    calls.incrementAndGet();
                    return java.util.Set.of();
                });
                try {
                    for (int i = 0; i < 2; i++) {
                        var lines = Screen.getTooltipFromItem(client, book);
                        if (lines.contains(vanilla) || lines.stream().noneMatch(c -> c.getString().contains("Efficiency 5"))) {
                            return false;
                        }
                    }
                    book.remove(DataComponents.LORE);
                    return calls.get() == 1 && Screen.getTooltipFromItem(client, book).contains(vanilla);
                } finally {
                    probe.close();
                }
            }));
            scale(4);
            open();
            hover(0);
            int[] top = placed();
            int height = context.computeOnClient(client -> client.getWindow().getGuiScaledHeight());
            int overflow = top[3] + 8 - height;
            checkPlacement("a tall tooltip opens at its top", top[1] == 4 && top[4] < 0 && overflow > 0, height);
            context.takeScreenshot("tooltip-scroll-top");
            wheel(-1);
            long step = context.computeOnClient(client -> mod.kernel().settings().get(STEP));
            check.accept("the wheel moves a tall tooltip, not the menu", target() == step && wheels.get() == 0);
            check.accept("overlays follow the moved tooltip", context.computeOnClient(client -> {
                int[] at = TooltipScrollHost.lastPlaced();
                return at[1] < 4 && TooltipStyle.covers(at[0], at[1], 1, 1)
                        && !TooltipStyle.covers(at[0], at[4], 1, 1);
            }));
            // The first notch was already sent. Check input independently of the eased position.
            for (long remaining = overflow - step; remaining > 0; remaining -= step) {
                context.getInput().scroll(-1);
            }
            checkPlacement("the wheel burst reaches the exact scroll limit",
                    target() == overflow && wheels.get() == 0, height);
            try {
                context.waitFor(client -> {
                    int[] at = TooltipScrollHost.lastPlaced();
                    return at[2] > 0 && at[3] == top[3] && at[1] + at[3] == height - 4;
                }, 100);
            } catch (AssertionError timeout) {
                throw new AssertionError("Tooltip did not settle at the bottom. " + placementDetails(height), timeout);
            }
            int[] bottom = placed();
            check.accept("the last line fits above the bottom frame", bottom[1] + bottom[3] == height - 4);
            context.takeScreenshot("tooltip-scroll-bottom");
            wheel(-1);
            check.accept("the menu stays still at the bottom", wheels.get() == 0);
            double before = target();
            page(InputConstants.KEY_PAGEUP);
            check.accept("Page Up pages the tooltip only",
                    target() == Math.max(0, before - (height - 28)) && keys.get() == 0);
            page(InputConstants.KEY_PAGEDOWN);
            check.accept("Page Down moves the game tooltip only", target() == before && keys.get() == 0);

            hover(1);
            int[] shortBox = placed();
            wheel(-1);
            page(InputConstants.KEY_PAGEDOWN);
            check.accept("a fitting tooltip keeps its place and leaves input to the menu",
                    shortBox[2] > 0 && shortBox[1] == shortBox[4] && wheels.get() == 1 && keys.get() == 1);
            hover(0);
            check.accept("changing slots resets the tooltip", target() == 0 && placed()[1] == 4);
            wheel(-1);
            context.getInput().setCursorPos(8, 8);
            double leftAt = context.computeOnClient(client -> mod.hud().clock().now());
            context.waitTicks(10);
            context.waitFor(client -> mod.hud().clock().now() - leftAt > 200, 100);
            hover(0);
            check.accept("leaving the item resets the tooltip", target() == 0 && placed()[1] == 4);

            configure("classic", false);
            hover(0);
            int[] off = placed();
            wheel(-1);
            check.accept("disabled scrolling leaves placement and wheel to the game",
                    off[1] == off[4] && off[4] < 0 && wheels.get() == 2);
            configure("overhaul", true);
            hover(2);
            int previous = keys.get();
            page(InputConstants.KEY_PAGEDOWN);
            check.accept("the tall item card takes Page Down",
                    keys.get() == previous && placed()[2] == 0 && target() == 0);
        } finally {
            context.setScreen(() -> null);
            configure(look, enabled);
            scale(scale);
        }
    }

    private void checkPlacement(String label, boolean ok, int height) {
        check.accept(ok ? label : label + " " + placementDetails(height), ok);
    }

    private String placementDetails(int height) {
        return context.computeOnClient(client -> TooltipScrollHost.status()
                + ", height=" + height + ", placement=" + Arrays.toString(TooltipScrollHost.lastPlaced())
                + ", target=" + TooltipScrollHost.scrollY() + ", menu wheels=" + wheels.get());
    }

    private void configure(String look, boolean enabled) {
        context.runOnClient(client -> {
            mod.kernel().settings().set(Appearance.LOOK, look);
            mod.kernel().settings().set(ENABLED, enabled);
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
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
        for (int i = 1; i <= count; i++) lore.add(Component.literal("Scroll line " + i));
        item.set(DataComponents.LORE, new ItemLore(lore));
        item.set(DataComponents.TOOLTIP_STYLE, Identifier.fromNamespaceAndPath("other_pack", "fancy"));
        return item;
    }

    private void open() {
        var chest = new SimpleContainer(27);
        chest.setItem(0, stick(40));
        chest.setItem(1, stick(2));
        String[] lore = new String[41];
        for (int i = 0; i < 40; i++) lore[i] = "A long description for the scrolling card, line " + (i + 1);
        lore[40] = "LEGENDARY SWORD";
        chest.setItem(2, SbuClientGameTest.skyblockItem(Items.IRON_SWORD, "HYPERION", "Hyperion", lore));
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().openMenu(
                new SimpleMenuProvider((id, inventory, player) -> ChestMenu.threeRows(id, inventory, chest),
                        Component.literal("Tooltip scroll"))));
        context.waitTicks(20);
        context.runOnClient(client -> {
            var screen = client.gui.screen();
            ScreenMouseEvents.beforeMouseScroll(screen).register((s, x, y, h, v) -> wheels.incrementAndGet());
            ScreenKeyboardEvents.beforeKeyPress(screen).register((s, key) -> keys.incrementAndGet());
        });
    }

    private void hover(int slot) {
        double[] point = context.computeOnClient(client -> {
            var screen = (AbstractContainerScreen<?>) client.gui.screen();
            var widget = SlotWidgets.of(screen).stream()
                    .filter(w -> !(w.slot().container instanceof Inventory) && w.slot().getContainerSlot() == slot)
                    .findFirst().orElseThrow();
            double factor = client.getWindow().getGuiScale();
            return new double[] {(widget.getX() + 8) * factor, (widget.getY() + 8) * factor};
        });
        context.getInput().setCursorPos(point[0], point[1]);
        context.waitTicks(8);
    }

    private void wheel(int amount) {
        context.getInput().scroll(amount);
        context.waitTicks(10);
    }

    private void page(int key) {
        context.getInput().pressKey(key);
        context.waitTicks(5);
    }

    private double target() {
        return context.computeOnClient(client -> TooltipScrollHost.scrollY());
    }

    private int[] placed() {
        return context.computeOnClient(client -> TooltipScrollHost.lastPlaced());
    }
}
