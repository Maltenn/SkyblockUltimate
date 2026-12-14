package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares a module on its root package (in {@code package-info.java}). Every
 * {@link RegisterFeature} class in that package or below belongs to it. The build generates a
 * class {@code GeneratedModule} in the package, implementing
 * {@link io.github.maltenn.skyblockultimate.api.module.ModuleProvider}.
 */
@Experimental
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.PACKAGE)
public @interface RegisterModule {
    /** Stable module id, for example {@code garden}. */
    String id();

    /** Ids of modules whose exported API this module uses. */
    String[] dependsOn() default {};
}
