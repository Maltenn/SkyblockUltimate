package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/** Local image clipboard for the normal screenshot key. Client thread only. */
@Experimental
public interface Screenshots {
    Subscription copyOnSave();
    boolean available();
}
