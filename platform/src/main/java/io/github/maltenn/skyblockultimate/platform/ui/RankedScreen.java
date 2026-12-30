package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.core.ui.page.RankedListPage;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** A feature's ranked list with details, such as {@code /sbu ap}. */
public final class RankedScreen extends PageScreen<RankedListPage> {
    private final RankedPage model;

    private RankedScreen(HudHost host, RankedPage model, Predicate<String> sender, Screen menu) {
        super(model.title(), host, new RankedListPage(model, button -> {
            if (button.state() == MenuButtons.State.NORMAL) sender.test(button.command());
        }), () -> back(menu));
        this.model = model;
    }

    /**
     * Over the open menu of the server, which stays open behind it: nothing is sent, and it is there again afterwards.
     *
     * @param sender the shared way out for one command of a press, false when it did not go out
     */
    public static void open(HudHost host, RankedPage model, Predicate<String> sender) {
        var client = Minecraft.getInstance();
        Screen now = client.gui.screen();
        Screen menu = now instanceof RankedScreen page ? page.behind() : now instanceof AbstractContainerScreen<?> ? now : null;
        client.gui.setScreen(new RankedScreen(host, model, sender, menu));
    }

    /** The menu to return to while the server still has it open. */
    private static Screen back(Screen menu) {
        var player = Minecraft.getInstance().player;
        return menu instanceof AbstractContainerScreen<?> chest && player != null && player.containerMenu == chest.getMenu()
                ? menu : null;
    }

    private Screen behind() {
        return next();
    }

    @Override
    public void tick() {
        page().refresh();
    }

    @Override
    public void removed() {
        super.removed();
        model.closed();
    }
}
