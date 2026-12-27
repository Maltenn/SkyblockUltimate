package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;

/**
 * Lets a feature answer {@code /sbu <word> ...}. The command runs locally, sends nothing to the server
 * and can sit on a command key. It exists while the feature is on: hand the subscription to
 * {@code context.own(...)}, and the player is told where to switch it on when it is not.
 */
@Experimental
public interface ModCommands {
    /**
     * Client thread only. The mod's own words always win over a feature's. {@code chat} can be shared: a
     * feature may own it and gets everything but {@code /sbu chat hidden} and {@code history}.
     *
     * @param word 2 to 16 lowercase letters or digits, not used by another running feature
     */
    Subscription add(Id owner, String word, Command command);

    /**
     * Writes a line to the player's own chat that ends in a button for a command this feature added. Nothing runs before
     * the player clicks, and then only that command, on the player's own computer.
     *
     * @param word a word this feature added
     * @param input what follows the word, or empty
     */
    default void offer(Id owner, String line, String button, String word, String input) {
    }

    @Experimental
    @FunctionalInterface
    interface Command {
        /**
         * Does what was typed and returns one short line for the player, or an empty text for none.
         * Throw {@link IllegalArgumentException} with a message for the player when the input is wrong.
         *
         * @param input everything after the word, without surrounding spaces
         */
        String run(String input);

        /**
         * Whole inputs to offer, such as {@code start a}. They are filtered by what is typed.
         *
         * @param typed what is typed after the word so far
         */
        default List<String> suggest(String typed) {
            return List.of();
        }
    }
}
