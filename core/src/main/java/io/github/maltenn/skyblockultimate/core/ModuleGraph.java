package io.github.maltenn.skyblockultimate.core;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Validates the set of modules at startup: unique ids, known dependencies, no cycles. Produces
 * the modules in dependency order (providers before their users).
 */
public final class ModuleGraph {
    private ModuleGraph() {
    }

    /** @throws IllegalArgumentException describing the first problem found */
    public static List<ModuleDescriptor> validateAndSort(List<ModuleDescriptor> modules) {
        Map<Id, ModuleDescriptor> byId = new LinkedHashMap<>();
        Set<Id> featureIds = new HashSet<>();
        for (ModuleDescriptor module : modules) {
            if (byId.putIfAbsent(module.id(), module) != null) {
                throw new IllegalArgumentException("duplicate module id: " + module.id());
            }
            for (FeatureDescriptor feature : module.features()) {
                if (!featureIds.add(feature.id())) {
                    throw new IllegalArgumentException("duplicate feature id: " + feature.id());
                }
            }
        }
        for (ModuleDescriptor module : modules) {
            for (Id dependency : module.dependsOn()) {
                if (!byId.containsKey(dependency)) {
                    throw new IllegalArgumentException(
                            "module " + module.id() + " depends on unknown module " + dependency);
                }
            }
        }
        List<ModuleDescriptor> sorted = new ArrayList<>();
        Set<Id> done = new HashSet<>();
        for (ModuleDescriptor module : modules) {
            visit(module, byId, done, new ArrayList<>(), sorted);
        }
        return List.copyOf(sorted);
    }

    private static void visit(
            ModuleDescriptor module, Map<Id, ModuleDescriptor> byId, Set<Id> done, List<Id> path,
            List<ModuleDescriptor> sorted) {
        if (done.contains(module.id())) {
            return;
        }
        if (path.contains(module.id())) {
            path.add(module.id());
            throw new IllegalArgumentException(
                    "module dependency cycle: " + path.subList(path.indexOf(module.id()), path.size()));
        }
        path.add(module.id());
        module.dependsOn().stream().sorted().forEach(dep -> visit(byId.get(dep), byId, done, path, sorted));
        path.remove(path.size() - 1);
        done.add(module.id());
        sorted.add(module);
    }
}
