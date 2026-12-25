package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.core.update.ReleasesPage;
import io.github.maltenn.skyblockultimate.core.update.UpdateNotifier;
import java.util.function.Supplier;
import net.minecraft.client.gui.screens.Screen;

/** What each version changed ({@code /sbu update notes}). */
public final class ReleasesScreen extends PageScreen<ReleasesPage> {
    /** @param back the screen to return to, or null for the game */
    public ReleasesScreen(HudHost host, UpdateNotifier notifier, Supplier<Screen> back) {
        super("What's new", host, new ReleasesPage(notifier.notes(), notifier.running()), back);
    }
}
