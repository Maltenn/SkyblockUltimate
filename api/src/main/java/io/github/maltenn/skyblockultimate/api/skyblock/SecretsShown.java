package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** The action bar's secret count for the dungeon room, with every repeat. Just after a door it may still be the last room's. */
@Experimental
public record SecretsShown(int found, int total) implements Event {
}
