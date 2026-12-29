package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Optional;

/** Client thread only, during a player command. Suggestions have no access. */
@Experimental
public interface ClipboardText {
    /** Empty when unavailable or larger than 64 KiB in UTF-8. */
    Optional<String> read();

    /**
     * For a file somebody copied whole. Empty when unavailable or larger than {@code mostBytes} in UTF-8, of which at most
     * 2 MiB are granted.
     */
    default Optional<String> read(int mostBytes) {
        return read();
    }

    /** False when unavailable. */
    boolean write(String text);
}
