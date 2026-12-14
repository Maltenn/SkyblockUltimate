package io.github.maltenn.skyblockultimate.api.module;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

/**
 * Entry point through which a jar contributes modules. Add-ons will declare an implementation
 * under the {@code skyblockultimate} Fabric entrypoint; the kernel never scans the classpath.
 */
@Experimental
@FunctionalInterface
public interface ModuleProvider {
    List<ModuleDescriptor> modules();
}
