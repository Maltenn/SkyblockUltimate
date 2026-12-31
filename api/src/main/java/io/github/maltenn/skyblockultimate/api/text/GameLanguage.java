package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/**
 * SkyBlock's short, fixed phrases in the language Minecraft is set to, from files on the PC. What is drawn changes, never
 * what a feature reads: every value, event, pattern and guard keeps the English text.
 */
@Experimental
public interface GameLanguage {
    /**
     * @param code Minecraft's language without its country, such as {@code de}
     * @param bundled phrases of ours for it, 0 when we have none
     * @param own phrases in the player's own file
     * @param file where that file is, or would be
     */
    @Experimental
    record Status(String code, int bundled, int own, String file) {}

    /** Translate what is drawn until the owner stops. */
    Subscription activate();

    Status status();

    /** Read the player's file again. */
    void reload();

    /** Put one phrase into the player's file, in place of an earlier one for the same English. */
    void add(String english, String words);

    /** Take a phrase out of the player's file. False when it has none. */
    boolean remove(String english);
}
