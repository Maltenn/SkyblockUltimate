package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Static description of a feature. Normally generated at compile time from annotations; written
 * by hand until the annotation processor exists.
 *
 * @param id globally unique, stable id; by convention starts with the module id
 * @param scope where the feature runs
 * @param rating standing with Hypixel's rules; {@link RulesRating#GREY} features default to off, except those {@link RulesRating#mayStartOn} names
 * @param enabledByDefault whether a new user has it on
 * @param factory creates a fresh instance for each activation
 * @param settings the feature's own settings (its {@code public static final Setting} fields), for the
 *     settings screen; read lazily so listing them does not load the feature
 */
@Experimental
public record FeatureDescriptor(
        Id id, Scope scope, RulesRating rating, boolean enabledByDefault, Supplier<? extends Feature> factory,
        Supplier<List<Setting<?>>> settings) {
    /** A feature without settings of its own. */
    public FeatureDescriptor(Id id, Scope scope, RulesRating rating, boolean enabledByDefault,
            Supplier<? extends Feature> factory) {
        this(id, scope, rating, enabledByDefault, factory, List::of);
    }

    public FeatureDescriptor {
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(rating, "rating");
        Objects.requireNonNull(factory, "factory");
        if (enabledByDefault && !rating.mayStartOn(id.toString())) {
            throw new IllegalArgumentException("GREY feature " + id + " must be off by default");
        }
    }
}
