package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * One thing a user can turn on or off.
 *
 * <p>A new instance is created each time the feature becomes active, so instance fields are
 * per-activation state and need no manual reset. There is no deactivate method on purpose:
 * everything acquired through the {@link FeatureContext} is released by the framework.
 */
@Experimental
@FunctionalInterface
public interface Feature {
    /** Called once on the client thread when the feature becomes active. */
    void activate(FeatureContext context);
}
