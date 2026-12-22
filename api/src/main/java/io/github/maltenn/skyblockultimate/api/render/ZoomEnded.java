package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/**
 * Posted once when an engaged camera zoom ends.
 * @param magnification requested level at release, before easing back
 */
@Experimental
public record ZoomEnded(double magnification) implements Event {}
