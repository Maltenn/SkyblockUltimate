package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;

/** One mining feature without the others: their switches are on, but they do not run, as after too many errors. */
final class MiningAlone {
    private MiningAlone() {}

    static ReplayHarness game(Path folder, InstantSource clock, String feature) {
        var module = new GeneratedModule().modules().getFirst();
        return ReplayHarness.withServices(folder, clock, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().value().equals(feature)).toList()));
    }
}
