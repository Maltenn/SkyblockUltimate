package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemPages;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.item.ItemPagesPage;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.platform.item.TipStack;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Many remembered pages of items at once, with the game's own tooltips. Shows what a client menu says. */
public final class ItemPagesScreen extends PageScreen<ItemPagesPage> {
    public static final Id COST = Id.of("drawing.item_pages");

    /** The menu behind it. */
    public interface Owner extends ItemPagesPage.Source {
        void tick();

        void close();

        void removed(Screen screen);
    }

    private final HudHost host;
    private final Owner owner;
    private ItemTip shownTip;
    private String shownHint = "";
    private List<Component> lines = List.of();
    private ItemStack stack = ItemStack.EMPTY;

    public ItemPagesScreen(HudHost host, Owner owner, String title, ItemPages pages, String words) {
        super(title, host, new ItemPagesPage(owner, pages, words), () -> null);
        this.host = host;
        this.owner = owner;
    }

    @Override
    io.github.maltenn.skyblockultimate.core.ui.widget.Component first() {
        return page().field();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        Id before = CostMeter.enter(COST);
        try {
            super.extractRenderState(graphics);
            tooltip(graphics);
        } finally {
            CostMeter.leave(before);
        }
    }

    private void tooltip(GuiGraphicsExtractor graphics) {
        var tip = page().tip().orElse(null);
        if (tip == null) return;
        if (!tip.equals(shownTip)) {
            stack = PackPictures.tag(TipStack.of(tip, host.painter().stack(tip.itemId())), tip.itemId());
        }
        if (!tip.equals(shownTip) || !page().hint().equals(shownHint)) {
            shownHint = page().hint();
            var all = new ArrayList<>(getTooltipFromItem(minecraft, stack));
            all.add(Component.literal(shownHint)
                    .withStyle(style -> style.withColor(0xAAAAAA).withItalic(false).withInsertion(TooltipStyle.TRAY)));
            lines = List.copyOf(all);
        }
        shownTip = tip;
        var at = page().keyRect();
        graphics.setTooltipForNextFrame(font, lines, stack.getTooltipImage(),
                at.map(cell -> (int) cell.right() - 6).orElse(graphics.mouseX()),
                at.map(cell -> (int) (flips(cell) ? cell.bottom() + 16 : cell.y() + 14)).orElse(graphics.mouseY()));
    }

    /** Whether the game would put the tooltip on the other side, over the very item it is about. */
    private boolean flips(Rect cell) {
        int widest = 0;
        for (var line : lines) widest = Math.max(widest, font.width(line));
        return cell.right() + widest + 14 > width;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // A held Enter, such as the one that sent the command, must not run on into opening a page.
        return event.isConfirmation() && event.repeat() || super.keyPressed(event);
    }

    @Override public void tick() { owner.tick(); }
    @Override public void onClose() { owner.close(); }
    @Override public void removed() { owner.removed(this); }
}
