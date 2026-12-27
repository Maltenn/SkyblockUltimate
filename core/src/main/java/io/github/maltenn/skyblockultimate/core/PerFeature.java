package io.github.maltenn.skyblockultimate.core;

import io.github.maltenn.skyblockultimate.api.Id;

/** A service that has to know which feature uses it: each feature gets its own view. */
public interface PerFeature<S> {
    S forFeature(Id id);
}
