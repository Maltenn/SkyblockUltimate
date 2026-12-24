package io.github.maltenn.skyblockultimate.platform.compat.rrv;

import cc.cassian.rrv.api.ReliableRecipeViewerClientPlugin;
import cc.cassian.rrv.api.client.ExclusionAreaManager;
import cc.cassian.rrv.api.event.OverlayManagementEvents;
import cc.cassian.rrv.common.overlay.BlockingGuiComponent;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.platform.RecipeAccess;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

/**
 * Keeps Reliable Recipe Viewer's item list off our cards. It has no recipes from us: only JEI and REI show those.
 * It asks before every frame and remembers each place by name, so a place that is gone has to be taken back.
 */
public final class SbuRrvPlugin implements ReliableRecipeViewerClientPlugin {
    private int told;

    @Override
    public void onIntegrationInitialize() {
        OverlayManagementEvents.registerExclusionArea((screen, areas, partialTick) -> tell(screen, areas));
    }

    private void tell(Screen screen, ExclusionAreaManager areas) {
        List<Rect> now = RecipeAccess.around(screen);
        for (int i = 0; i < now.size(); i++) {
            Rect at = now.get(i);
            // The same place again changes nothing there, so its list is laid out only when a card moves.
            areas.setExclusionArea(new BlockingGuiComponent(name(i), (int) at.x(), (int) at.y(),
                    (int) Math.ceil(at.width()) + 1, (int) Math.ceil(at.height()) + 1));
        }
        for (int i = now.size(); i < told; i++) areas.removeExclusionArea(name(i), true);
        told = now.size();
    }

    private static Identifier name(int i) {
        return Identifier.fromNamespaceAndPath("skyblockultimate", "menu_card_" + i);
    }
}
