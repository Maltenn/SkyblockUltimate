package io.github.maltenn.skyblockultimate.platform.menu;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.platform.item.SlotWidgets;
import io.github.maltenn.skyblockultimate.platform.ui.MouseButtons;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import org.slf4j.LoggerFactory;

/** Vanilla chest rendering only. No vanilla inventory input or player menu changes. */
public final class ClientMenuScreen extends ContainerScreen implements ClientOnlyScreen {
    private static final List<MenuType<ChestMenu>> TYPES = List.of(MenuType.GENERIC_9x1, MenuType.GENERIC_9x2,
            MenuType.GENERIC_9x3, MenuType.GENERIC_9x4, MenuType.GENERIC_9x5, MenuType.GENERIC_9x6);
    private static final Set<String> UNKNOWN = new HashSet<>();
    private final ClientMenuHost.Handle handle;
    final int rows;
    private int lastSlot = -1;
    private int lastButton = -1;

    ClientMenuScreen(ClientMenuHost.Handle handle, Inventory inventory, int rows, String title) {
        super(new ChestMenu(TYPES.get(rows - 1), 0, inventory, new SimpleContainer(rows * 9), rows),
                inventory, Component.literal(title));
        this.handle = handle;
        this.rows = rows;
    }

    void fill(List<MenuItem> items) {
        var container = menu.getContainer();
        container.clearContent();
        for (MenuItem item : items) {
            if (item.slot() < 0 || item.slot() >= rows * 9) throw new IllegalArgumentException("Invalid client slot");
            var key = Identifier.tryParse(item.itemId());
            var type = key == null ? null : BuiltInRegistries.ITEM.getOptional(key).orElse(null);
            if (type == null && UNKNOWN.add(item.itemId())) {
                LoggerFactory.getLogger("skyblockultimate").warn("Unknown client item {}", item.itemId());
            }
            var stack = item.skyblockId().flatMap(handle::icon).map(MinecraftPainter::build)
                    .filter(icon -> !icon.isEmpty()).orElseGet(() -> new ItemStack(type == null ? Items.BARRIER : type));
            stack.setCount(item.count());
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(item.name()));
            if (item.glint()) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            if (!item.lore().isEmpty()) {
                stack.set(DataComponents.LORE, new ItemLore(item.lore().stream().<Component>map(Component::literal).toList()));
            }
            container.setItem(item.slot(), stack);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int previous = lastSlot;
        lastSlot = -1;
        int button = MouseButtons.toolkit(event);
        // Some input sources report held keys separately from mouse modifiers.
        if (event.hasShiftDown() || InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)
                || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT)
                || button < 0 || button > 1) return true;
        for (var widget : SlotWidgets.of(this)) {
            var slot = widget.slot();
            if (slot.container == menu.getContainer() && widget.isMouseOver(event.x(), event.y())) {
                // MouseHandler flags even rapid clicks on different slots as double clicks.
                lastSlot = slot.index;
                if (doubleClick && previous == lastSlot && lastButton == button) return true;
                lastButton = button;
                handle.click(slot.index, button);
                break;
            }
        }
        return true;
    }

    @Override protected void slotClicked(SlotWidget slot, int index, int button, ContainerInput input) {}
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) { return true; }
    @Override public boolean mouseReleased(MouseButtonEvent event) { return true; }
    @Override public boolean keyReleased(KeyEvent event) { return true; }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape() || minecraft.options.keyInventory.matches(event)) onClose();
        return true;
    }

    @Override protected void containerTick() { handle.tick(); }
    @Override public void onClose() { handle.close(); }
    @Override public void removed() { handle.removed(this); }
}
