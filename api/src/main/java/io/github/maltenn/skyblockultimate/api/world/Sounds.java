package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Set;

/** Client-thread observations before rendering limits. Close the watch to release its ids. */
@Experimental
public interface Sounds {
    Subscription watch(Set<String> ids);

    boolean available();
}
