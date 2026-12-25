package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Registers a {@link Feature} at compile time. The annotated class must be public, not abstract,
 * implement {@link Feature} and have a public constructor without parameters. Its package (or a
 * parent package) must carry {@link RegisterModule}, and the id must start with that module's id.
 *
 * <p>The build generates the registration code and fails on any mistake, so nothing is scanned or
 * reflected on when the game starts, and the feature class is not even loaded until the feature
 * first becomes active.
 */
@Experimental
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.TYPE)
public @interface RegisterFeature {
    /** Stable id, for example {@code garden.visitor_timer}. */
    String id();

    /** Where the feature runs when {@link #islands()} is empty. */
    Where where() default Where.SKYBLOCK;

    /** If not empty, the feature runs only on these SkyBlock islands (Hypixel Mod API mode ids). */
    String[] islands() default {};

    /**
     * The feature reads the player's own island or Garden, so it rests on another player's. The tab list,
     * menus and signs there tell the owner's state. Needs {@link #islands()}.
     */
    boolean ownOnly() default false;

    RulesRating rating() default RulesRating.SAFE;

    boolean enabledByDefault() default true;

    /** The broad scopes. Anything narrower is a list of islands. */
    enum Where { ALWAYS, HYPIXEL, SKYBLOCK }
}
