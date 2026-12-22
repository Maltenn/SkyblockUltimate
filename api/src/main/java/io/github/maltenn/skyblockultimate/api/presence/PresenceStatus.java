package io.github.maltenn.skyblockultimate.api.presence;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** Local Discord connection state. */
@Experimental
public enum PresenceStatus {
    /** No active handle. */
    OFF,
    /** No application id configured. */
    NO_APP,
    /** Discord unavailable, retry scheduled. */
    WAITING,
    /** Opening the connection. */
    CONNECTING,
    /** Discord is ready. */
    CONNECTED,
    /** Application refused until manual retry or an id change. */
    REJECTED
}
