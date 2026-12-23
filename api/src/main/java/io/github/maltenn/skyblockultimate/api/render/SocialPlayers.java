package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.function.Consumer;

/** Client-thread display filter for Social Interactions. Leaves the connection and social actions alone. */
@Experimental
public interface SocialPlayers {
    /** Filter while open. Reports hook health immediately and on changes. */
    Subscription filter(Consumer<Boolean> health);

    boolean available();
}
