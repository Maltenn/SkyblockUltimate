package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Set;

/** Client-thread observations of server block changes. Either the old or new vanilla id
 * must be watched. Close the watch to release its ids. */
@Experimental
public interface BlockChanges {
    Subscription watch(Set<String> blockIds);

    boolean available();
}
