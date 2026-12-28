package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The mod's own picture of the SkyBlock islands with their warps, the one behind {@code /sbu warps}. The
 * feature says what stands on it; only the platform sends, one {@code /warp} for one press of the player.
 */
@Experimental
public interface WarpScreen {
    /** Opens the screen once the chat is gone. Client thread only. False without a game window. */
    boolean open(Model model);

    /** What the screen shows and where it keeps what the player picks. Client thread only. */
    @Experimental
    interface Model {
        List<Island> islands();

        /** Whether Fast Travel was seen, so that the screen knows which warps are locked. */
        boolean accessKnown();

        /** Words of the warps the player keeps at the top, in order. */
        List<String> favorites();

        void favorite(String word, boolean on);

        /** Words of the warps used last, newest first. */
        List<String> recent();

        /** The id of the island the player is on, empty elsewhere. */
        default String here() {
            return "";
        }

        /** Where they look when the screen opens, in degrees clockwise from north; below 0 when unknown. */
        default double facing() {
            return -1;
        }

        /** What stands in the search when the screen opens. */
        String search();

        /** The command of this warp left the game. */
        void sent(String word);
    }

    /**
     * @param row 1 is the top of the picture; islands of one row stand in list order, left to right
     * @param brief a shorter name for a small screen
     * @param warps the first one is the island itself
     */
    @Experimental
    record Island(String id, int row, String name, String brief, List<Warp> warps) {
        public Island {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(brief, "brief");
            warps = List.copyOf(warps);
            if (warps.isEmpty()) throw new IllegalArgumentException("An island needs its own warp");
        }
    }

    /**
     * @param word what goes after {@code /warp}
     * @param words everything this place answers to, for the search
     * @param label the short name on its button
     * @param unlocked empty when nothing said so yet
     * @param note what opens it, or when it is open; empty when there is nothing to know
     */
    @Experimental
    record Warp(String word, List<String> words, String label, String name, String icon, Optional<Boolean> unlocked,
            String note) {
        public Warp {
            Objects.requireNonNull(word, "word");
            words = List.copyOf(words);
            Objects.requireNonNull(label, "label");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(icon, "icon");
            Objects.requireNonNull(unlocked, "unlocked");
            Objects.requireNonNull(note, "note");
        }

        /** Known to be locked; a warp nobody has seen yet is not. */
        public boolean locked() {
            return !unlocked.orElse(true);
        }
    }
}
