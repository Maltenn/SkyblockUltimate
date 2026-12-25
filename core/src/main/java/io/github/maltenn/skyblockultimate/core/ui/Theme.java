package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A theme: named design tokens (colours and numbers) with inheritance. A theme only lists what it
 * changes; everything else comes from its parent. Themes are data, so they load from JSON and
 * travel in packs ({@link ThemeCodec}).
 */
public final class Theme {
    /** Drawn for a token no theme in the chain defines, so a missing token is easy to spot. */
    public static final int MISSING = 0xFFFF00FF;

    private static final AtomicInteger REVISIONS = new AtomicInteger();

    private final Id id;
    private final Theme parent;
    private final Map<Id, Integer> colors;
    private final Map<String, Float> numbers;
    private final int revision;
    /** Read once: {@link #color(ColorRef)} asks for every fixed colour. */
    private final boolean safeColors;

    public Theme(Id id, Theme parent, Map<Id, Integer> colors, Map<String, Float> numbers) {
        this.id = Objects.requireNonNull(id);
        this.parent = parent;
        this.colors = Map.copyOf(colors);
        this.numbers = Map.copyOf(numbers);
        this.revision = REVISIONS.incrementAndGet();
        this.safeColors = number(SafeColors.TOKEN, 0) != 0;
    }

    public Id id() {
        return id;
    }

    public Theme parent() {
        return parent;
    }

    /** A number that changes whenever any theme is created, so caches can tell themes apart cheaply. */
    public int revision() {
        return revision;
    }

    /** Whether this theme has the colour-blind safe colours ({@link SafeColors}). */
    public boolean safeColors() {
        return safeColors;
    }

    public int color(ColorRef ref) {
        return switch (ref) {
            case ColorRef.Fixed fixed -> safeColors ? SafeColors.map(fixed.argb()) : fixed.argb();
            case ColorRef.Token token -> color(token.token());
            case ColorRef.Clear clear -> Colors.withAlpha(color(clear.of()), Math.round(clear.percent() * 2.55f));
        };
    }

    public int color(Id token) {
        for (Theme t = this; t != null; t = t.parent) {
            Integer value = t.colors.get(token);
            if (value != null) {
                return value;
            }
        }
        return MISSING;
    }

    public boolean defines(Id token) {
        for (Theme t = this; t != null; t = t.parent) {
            if (t.colors.containsKey(token)) {
                return true;
            }
        }
        return false;
    }

    public float number(String token, float fallback) {
        for (Theme t = this; t != null; t = t.parent) {
            Float value = t.numbers.get(token);
            if (value != null) {
                return value;
            }
        }
        return fallback;
    }

    /** The tokens set by this theme alone, not inherited. */
    public Map<Id, Integer> ownColors() {
        return colors;
    }

    public Map<String, Float> ownNumbers() {
        return numbers;
    }

    /** A child of this theme that changes the given tokens, for user tweaks on top of a theme. */
    public Theme derive(Id childId, Map<Id, Integer> colorChanges, Map<String, Float> numberChanges) {
        return new Theme(childId, this, colorChanges, numberChanges);
    }

    /** Builds a theme in code. */
    public static Builder builder(String id) {
        return new Builder(Id.of(id));
    }

    public static final class Builder {
        private final Id id;
        private Theme parent;
        private final Map<Id, Integer> colors = new HashMap<>();
        private final Map<String, Float> numbers = new HashMap<>();

        private Builder(Id id) {
            this.id = id;
        }

        public Builder parent(Theme value) {
            parent = value;
            return this;
        }

        public Builder color(String token, int argb) {
            colors.put(Id.of(token), argb);
            return this;
        }

        public Builder number(String token, float value) {
            numbers.put(token, value);
            return this;
        }

        public Theme build() {
            return new Theme(id, parent, colors, numbers);
        }
    }
}
