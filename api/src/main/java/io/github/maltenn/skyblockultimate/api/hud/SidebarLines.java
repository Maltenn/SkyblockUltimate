package io.github.maltenn.skyblockultimate.api.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Which lines the scoreboard shows, and in what order. It works on the lines before they are drawn, so every look
 * and the game's own scoreboard follow it. Only the picture changes: readers, values and recordings keep the
 * server's lines. In SkyBlock only. Client thread only.
 */
@Experimental
public interface SidebarLines {
    /** The game shows no more. */
    int MAX = 15;

    /** One line to show. */
    @Experimental
    sealed interface Row permits Kept, Own, Gap {}

    /** A line of the server, by its place in {@link Sidebar#lines()}. Each may be used once. */
    @Experimental
    record Kept(int index) implements Row {}

    /** A line of the player's. {@code §} codes colour it. */
    @Experimental
    record Own(String text) implements Row {
        public Own {
            Objects.requireNonNull(text, "text");
        }
    }

    /** A blank line. */
    @Experimental
    record Gap() implements Row {}

    @Experimental
    @FunctionalInterface
    interface Arranger {
        /** The lines to show, at most {@link #MAX}. Called up to 20 times a second. */
        List<Row> arrange(Sidebar board);
    }

    /** The one added last counts. If it fails or names a line twice, the server's lines show as they are. */
    Subscription arrange(Id owner, Arranger arranger);

    /**
     * Fills in a line as the player's own widgets do ({@code Bank: {skyblock.bank:short}}, with {@code &a} for a
     * colour). Empty while it names values and each of them is unknown or zero.
     *
     * @throws IllegalArgumentException with a line for the player when the text is not valid
     */
    Optional<String> fill(String template);

    /** Whether the game's scoreboard can be changed in this version. */
    boolean available();
}
