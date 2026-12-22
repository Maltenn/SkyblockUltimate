package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Optional;

/** Client thread only, during a player command. Suggestions have no access. */
@Experimental
public interface ClipboardText {
    /** Empty when unavailable or larger than 64 KiB in UTF-8. */
    Optional<String> read();

    /** False when unavailable. */
    boolean write(String text);
}
