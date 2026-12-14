package io.github.maltenn.skyblockultimate.api.module;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * A build and packaging unit holding related features. Built-in modules and add-on jars are
 * described the same way.
 *
 * @param id unique module id, for example {@code garden}
 * @param dependsOn modules whose exported API this module uses; the graph must be acyclic
 * @param features the features this module contributes
 */
@Experimental
public record ModuleDescriptor(Id id, Set<Id> dependsOn, List<FeatureDescriptor> features) {
    public ModuleDescriptor {
        Objects.requireNonNull(id, "id");
        dependsOn = Set.copyOf(dependsOn);
        features = List.copyOf(features);
    }
}
