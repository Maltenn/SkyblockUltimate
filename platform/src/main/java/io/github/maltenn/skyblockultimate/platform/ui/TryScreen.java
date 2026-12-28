package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.core.studio.TryPage;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The game with a pack on, and a small bar to decide about it. Nothing dims the game: it is what they look at. */
public final class TryScreen extends PageScreen<TryPage> {
    private TryScreen(PackDesk desk, Way way) {
        super("Trying a pack", desk.host(), new TryPage(desk.packs(), way), () -> null);
        way.screen = this;
        way.desk = desk;
    }

    TryScreen(PackDesk desk) {
        this(desk, new Way());
    }

    /** What stands in the chat afterwards. */
    private static final class Way implements TryPage.Host {
        private TryScreen screen;
        private PackDesk desk;

        @Override
        public void done(String line) {
            screen.onClose();
            desk.say().accept(line);
        }
    }

    /** A pack is tried on the real cards. */
    @Override
    public boolean clearsCards() {
        return false;
    }

    @Override
    Component first() {
        return page().first();
    }

    @Override
    void keep() {
        page().leave();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
    }
}
