package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/**
 * The Ragnarock cast state shown in the action bar, posted when it changes: {@code CASTING IN} while
 * the cast winds up, {@code CASTING} while it is active, {@code CANCELLED} when a hit stopped it.
 */
@Experimental
public record RagnarockCast(String state) implements Event {}
