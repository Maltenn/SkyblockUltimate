package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

@Experimental
public interface CommandCompletions {
    /** Register on the client thread, using a command name without the slash. */
    Registration register(String command, CompletionSource source);

    @Experimental
    interface Registration extends AutoCloseable {
        @Override
        void close();
    }
}
