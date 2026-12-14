package io.github.maltenn.skyblockultimate.core;

import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;

/**
 * Answers whether a feature is allowed to run. Will be backed by the settings layers (user
 * profile, context overrides, kill switch); the manager only needs the final answer.
 */
@FunctionalInterface
public interface FeatureToggles {
    boolean isEnabled(FeatureDescriptor feature);

    /** Every feature at its declared default. */
    static FeatureToggles defaults() {
        return FeatureDescriptor::enabledByDefault;
    }
}
