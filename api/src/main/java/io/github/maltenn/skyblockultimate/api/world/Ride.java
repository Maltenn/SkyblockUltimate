package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/** What a mob sits on in the latest read: the seat's entity id, its type id such as {@code minecraft:armor_stand}, and how many client ticks the seat has existed. */
@Experimental
public record Ride(int vehicleId, String vehicle, long ageTicks) {
    public Ride {
        Objects.requireNonNull(vehicle, "vehicle");
    }
}
