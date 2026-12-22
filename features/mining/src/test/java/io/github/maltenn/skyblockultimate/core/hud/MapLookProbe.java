package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Element;

/** Test-only access to the HUD's package-private card transformation. */
public final class MapLookProbe {
    private MapLookProbe() {}

    public static Element open(CardLook look, Element.Box card) {
        return look.apply(card, Id.of("mining.hollows_map"), true);
    }
}
