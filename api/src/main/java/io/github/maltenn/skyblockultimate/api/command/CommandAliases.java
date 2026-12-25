package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Short names for one command. Only the platform owns input and sending. It asks for a
 * replacement only on SkyBlock for Enter or one deliberate key or click, never for a name
 * declared by the server or another mod. The answer goes out instead of the typed command,
 * exactly once. After stripping one optional leading slash it must be one plain command
 * (1 to 256 characters, no §, control characters or line breaks). Invalid answers leave
 * the original command unchanged, and so do commands that trade, chat, kick or hand over
 * a group. All calls are on the client thread.
 */
@Experimental
public interface CommandAliases {
    Subscription add(Id owner, Provider provider);

    /** Fired when the replacement is handed back to the game. */
    Subscription onUsed(Id owner, Consumer<Use> listener);

    @Experimental
    interface Provider {
        /** Lower-case name without slash and remaining input. Empty leaves the command alone. */
        Optional<String> replace(String name, String rest);

        /** Suggested names and their destinations. */
        default Map<String, String> names() { return Map.of(); }
    }

    @Experimental
    record Use(String typed, String sent) {}
}
