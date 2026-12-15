package io.github.maltenn.skyblockultimate.platform.item;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;

/**
 * The slot widgets of an open container screen. In 26.4 a container screen's children are slot
 * groups (container, player inventory, hotbar), each holding its slot widgets; older code that
 * looked for slot widgets among the screen's own children found none.
 */
public final class SlotWidgets {
    private SlotWidgets() {
    }

    /** Every slot widget of the screen, group by group, in the screen's order. */
    public static List<SlotWidget> of(Screen screen) {
        List<SlotWidget> widgets = new ArrayList<>();
        for (var child : screen.children()) {
            if (child instanceof SlotGroup group) {
                widgets.addAll(group.children());
            } else if (child instanceof SlotWidget widget) {
                widgets.add(widget);
            }
        }
        return widgets;
    }
}
