package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.List;

/**
 * Display copies only. Readers and recordings keep originals. Owners contribute in registration
 * order. Overlaps are dropped and reported once per owner. Unsupported lines draw unchanged.
 * Keeping UTF-16 lengths preserves style offsets and keeps measured widths close.
 */
@Experimental
public interface DisplayMasks {
    /** Present and true while streaming. */
    ValueKey<Boolean> STREAMER = ValueKey.of("privacy.streamer", Boolean.class);

    /** Where a line is being drawn. */
    @Experimental
    enum Surface {
        /** Composed scoreboard row. */
        SIDEBAR,
        /** Player list display name. */
        TAB_LIST,
        /** Incoming chat. */
        CHAT,
        /** Local SBU output. */
        COMMAND_OUTPUT
    }

    /** Replace [start, end) with equal-length text, retaining each character's style. */
    @Experimental
    record Mask(int start, int end, String with) {
        /** Reject empty, negative or length-changing ranges. */
        public Mask {
            if (start < 0 || start >= end || with == null || with.length() != end - start)
                throw new IllegalArgumentException("Invalid display mask");
        }
    }

    /** Fast client-thread transformation of plain text. */
    @Experimental
    @FunctionalInterface
    interface Masker {
        /** Return up to sixteen replacements or an empty list. Never throw for ordinary lines. */
        List<Mask> masks(Surface surface, String line);
    }

    /** Display-only switches. Debug accepts coords, hide or off. */
    @Experimental
    record Blocks(boolean tabList, String debug, boolean bossBar) {
        /** Draw all overlays as usual. */
        public static final Blocks NONE = new Blocks(false, "off", false);
    }

    /** Own the returned handle with the feature context. */
    Subscription add(Id owner, Masker masker);
    /** Last active registration wins. Conflicts are reported. */
    Subscription block(Id owner, Blocks blocks);
    /** Discard cached decisions after settings change. */
    void invalidate();
    /** Masked cache misses across surfaces since startup. */
    long masked();

    /** Active replacements for plain local output, applied before splitting a line into UI cells. */
    default List<Mask> masks(Surface surface, String line) {
        return List.of();
    }
}
