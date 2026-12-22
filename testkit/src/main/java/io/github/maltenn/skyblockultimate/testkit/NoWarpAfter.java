package io.github.maltenn.skyblockultimate.testkit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Leaves a test out of {@link AfterEveryTest}, for one that ends on a screen no server would show
 * again, such as the tab list of a run that is over. The value says why.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface NoWarpAfter {
    String value();
}
