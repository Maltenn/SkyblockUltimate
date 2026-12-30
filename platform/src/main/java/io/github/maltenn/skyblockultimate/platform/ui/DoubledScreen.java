package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.overlap.DoubledFeatures;
import io.github.maltenn.skyblockultimate.core.overlap.DoubledPage;
import java.util.function.Supplier;
import net.minecraft.client.gui.screens.Screen;

/** What another SkyBlock mod does too, with a switch for ours ({@code /sbu doubles}). */
public final class DoubledScreen extends PageScreen<DoubledPage> {
    /** @param back the screen to return to, or null for the game */
    public DoubledScreen(HudHost host, DoubledFeatures model, Supplier<Screen> back) {
        super("Doubled features", host,
                new DoubledPage(model, id -> Words.card("skyblockultimate.feature." + id, Id.of(id))), back);
    }
}
