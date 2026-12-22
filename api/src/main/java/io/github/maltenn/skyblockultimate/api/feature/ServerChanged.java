package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** A change of Hypixel server, including transfers within the same island mode. */
@Experimental
public record ServerChanged() implements Event {}
