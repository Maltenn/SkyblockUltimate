package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** A distinct mana expenditure reported in the action bar. */
@Experimental
public record AbilityUsed(String ability, long mana) implements Event {}
