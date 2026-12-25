package io.github.maltenn.skyblockultimate.api.hud;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/**
 * The game's own HUD parts the player may move in the HUD editor: the hotbar, the bars over it, the action
 * bar, the held item's name and the scoreboard. A part offered here is listed in the editor, switched off; it
 * is drawn where the game draws it until the player switches it on there and drags it. Only where a part is
 * drawn changes, never what it shows or how it is used. Client thread only.
 */
@Experimental
public interface HudParts {
    /**
     * Offers a part in the HUD editor until the returned handle is closed; the part is back at the game's own
     * place then, and the player's place for it is kept. A part the platform cannot move is offered and stays.
     */
    Subscription movable(VanillaElement part);
}
