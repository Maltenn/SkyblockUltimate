package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Loadout confirmations. A custom name needs independent evidence from the player's click. */
@Experimental
public final class LoadoutChatPatterns {
    private LoadoutChatPatterns() {}

    public static final TextPattern EQUIPPED = TextPattern.anchored("chat.loadout.equipped", "You equipped Loadout ",
            "You equipped Loadout (?<number>[1-9][0-9]{0,8})!",
            "You equipped Loadout 1!", "You equipped Loadout 2!", "You equipped Loadout 3!");

    public static final TextPattern RENAMED = TextPattern.anchored("chat.loadout.renamed", "You equipped ",
            "You equipped (?!an? |Loadout [0-9]+!$)(?<name>.+)!", "You equipped Mining!");
}
