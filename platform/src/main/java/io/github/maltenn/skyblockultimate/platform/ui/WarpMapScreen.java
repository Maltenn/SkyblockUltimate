package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.command.WarpScreen;
import io.github.maltenn.skyblockultimate.core.ui.page.WarpPage;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** The islands and their warps ({@code /sbu warps}). One press sends one {@code /warp} and closes it. */
public final class WarpMapScreen extends PageScreen<WarpPage> {
    private WarpMapScreen(HudHost host, WarpScreen.Model model, BiPredicate<String, Consumer<String>> sender) {
        super("Warps", host, new WarpPage(model, sender), () -> null);
        page().onSent(this::onClose);
    }

    /** From a button beside a menu the menu closes first, as Esc would close it. */
    public static void open(HudHost host, WarpScreen.Model model, BiPredicate<String, Consumer<String>> sender) {
        var client = Minecraft.getInstance();
        if (client.gui.screen() instanceof AbstractContainerScreen<?> && client.player != null) client.player.closeContainer();
        client.gui.setScreen(new WarpMapScreen(host, model, sender));
    }

    @Override
    io.github.maltenn.skyblockultimate.core.ui.widget.Component first() {
        return page().first();
    }
}
