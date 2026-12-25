package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.core.pack.FeaturedPack;
import io.github.maltenn.skyblockultimate.core.pack.Packs;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * The screens around packs and the ways between them: the player's own, the featured ones, and the bar while one is
 * being tried.
 *
 * @param folder where pack files are saved
 * @param featured the packs of the Featured page, as they are now
 * @param say puts one line into the chat
 * @param back the screen to return to, or null for the game
 */
public record PackDesk(HudHost host, Packs packs, Path folder, Supplier<List<FeaturedPack>> featured, Consumer<String> say,
                       Supplier<Screen> back) {
    /** What {@code /sbu pack} opens: the player's own pack, or the question that is still open. */
    public Screen start() {
        return packs.trying().isPresent() ? new TryScreen(this) : mine();
    }

    public PackScreen mine() {
        return new PackScreen(this);
    }

    public Screen browse() {
        return new FeaturedScreen(this);
    }

    /** What a featured pack would change here. */
    public PackScreen show(FeaturedPack pack) {
        PackScreen screen = mine();
        screen.page().show(pack);
        return screen;
    }

    void open(Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }
}
