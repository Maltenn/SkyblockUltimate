package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Static description of a feature. Normally generated at compile time from annotations; written
 * by hand until the annotation processor exists.
 *
 * @param id globally unique, stable id; by convention starts with the module id
 * @param scope where the feature runs
 * @param rating standing with Hypixel's rules; {@link RulesRating#GREY} features default to off
 * @param enabledByDefault whether a new user has it on
 * @param factory creates a fresh instance for each activation
 */
@Experimental
public record FeatureDescriptor(
        Id id, Scope scope, RulesRating rating, boolean enabledByDefault, Supplier<? extends Feature> factory) {
    public FeatureDescriptor {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(rating, "rating");
        Objects.requireNonNull(factory, "factory");
        if (rating == RulesRating.GREY && enabledByDefault) {
            throw new IllegalArgumentException("GREY feature " + id + " must be off by default");
        }
    }
}
