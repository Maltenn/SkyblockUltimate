package io.github.maltenn.skyblockultimate.api.event;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** Order in which handlers of the same event run. Deliberately coarse. */
@Experimental
public enum EventPriority {
    EARLY,
    NORMAL,
    LATE
}
