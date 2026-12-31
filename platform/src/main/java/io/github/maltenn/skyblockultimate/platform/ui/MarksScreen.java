package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.ui.page.MarksPage;
import io.github.maltenn.skyblockultimate.core.world.MarkCatalog;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.screens.Screen;

/** How things in the world are marked, area by area ({@code /sbu marks}). */
public final class MarksScreen extends PageScreen<MarksPage> {
    public MarksScreen(HudHost host, Settings settings, List<MarkCatalog.Area> areas, String mode, Supplier<Screen> back) {
        super("Marks", host, new MarksPage(settings, areas, mode), back);
        page().onDone(this::onClose);
    }
}
