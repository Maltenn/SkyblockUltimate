package io.github.maltenn.skyblockultimate.api.setting;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * One user-adjustable value, declared once. The settings screen, search, storage, presets and
 * packs are all generated from these declarations.
 *
 * <p>Values are stored under the {@link #id()}, never under a Java name, so code can be renamed
 * freely. A stored value that is no longer valid (out of range, unknown choice) is ignored and the
 * default applies.
 *
 * @param <T> {@link Boolean}, {@link Long}, {@link Double} or {@link String}
 */
@Experimental
public final class Setting<T> {
    /** How a value is stored and edited. */
    public enum Kind { TOGGLE, WHOLE_NUMBER, NUMBER, TEXT, CHOICE, COLOR }

    /** Where the settings screen lists a setting of a feature that has many. */
    public enum Place {
        /** Switches and choices in sight; numbers, colours and free text under "more". */
        AUTO,
        /** Always in sight: what most players come for. */
        MAIN,
        /** Under "more": fine tuning. */
        MORE
    }

    /**
     * What has to be so for a setting to count: {@code setting} is on, or holds one of {@code values}.
     *
     * @param setting the id of the other setting; a feature's own switch is {@code <feature id>.enabled}
     * @param values the choices that fit, empty when the other setting is a switch
     */
    public record Need(Id setting, List<String> values) {
        public Need {
            Objects.requireNonNull(setting);
            values = List.copyOf(values);
        }
    }

    private final Id id;
    private final Kind kind;
    private final Class<T> valueType;
    private final T defaultValue;
    private final double min;
    private final double max;
    private final List<String> choices;
    private final Place place;
    private final List<Need> needs;

    private Setting(Id id, Kind kind, Class<T> valueType, T defaultValue, double min, double max, List<String> choices) {
        this(id, kind, valueType, defaultValue, min, max, choices, Place.AUTO, List.of());
    }

    private Setting(Id id, Kind kind, Class<T> valueType, T defaultValue, double min, double max, List<String> choices,
            Place place, List<Need> needs) {
        this.id = Objects.requireNonNull(id);
        this.kind = kind;
        this.valueType = valueType;
        this.defaultValue = Objects.requireNonNull(defaultValue);
        this.min = min;
        this.max = max;
        this.choices = choices;
        this.place = place;
        this.needs = needs;
        if (validate(defaultValue).isEmpty()) {
            throw new IllegalArgumentException("default of setting " + id + " is not a valid value: " + defaultValue);
        }
    }

    public static Setting<Boolean> toggle(String id, boolean defaultValue) {
        return new Setting<>(Id.of(id), Kind.TOGGLE, Boolean.class, defaultValue, 0, 0, List.of());
    }

    public static Setting<Long> wholeNumber(String id, long defaultValue, long min, long max) {
        return new Setting<>(Id.of(id), Kind.WHOLE_NUMBER, Long.class, defaultValue, min, max, List.of());
    }

    public static Setting<Double> number(String id, double defaultValue, double min, double max) {
        return new Setting<>(Id.of(id), Kind.NUMBER, Double.class, defaultValue, min, max, List.of());
    }

    public static Setting<String> text(String id, String defaultValue) {
        return new Setting<>(Id.of(id), Kind.TEXT, String.class, defaultValue, 0, 0, List.of());
    }

    /** One of a fixed list of choices, stored by name so the list can be reordered or extended. */
    public static Setting<String> choice(String id, String defaultValue, String... choices) {
        return new Setting<>(Id.of(id), Kind.CHOICE, String.class, defaultValue, 0, 0, List.of(choices));
    }

    /**
     * A color, stored as a code: {@code AARRGGBB} or {@code RRGGBB}. The settings screen shows it with named colors to
     * pick from and takes a typed name or code. Anything can be stored, as with {@link #text}: read the value through
     * {@link ColorCode}, which gives the default for what is no color.
     *
     * @param standard the usual color as a code, or empty when it depends on something (the color of a mob's name)
     */
    public static Setting<String> color(String id, String standard) {
        if (!standard.isEmpty() && ColorCode.parse(standard).isEmpty()) {
            throw new IllegalArgumentException("default of setting " + id + " is no color: " + standard);
        }
        return new Setting<>(Id.of(id), Kind.COLOR, String.class, standard, 0, 0, List.of());
    }

    /**
     * This setting, which only counts while {@code other} is on. The settings screen dims it and says why; what a
     * feature does stays the same. More than one call: all of them have to be so.
     */
    public Setting<T> onlyIf(Setting<Boolean> other) {
        return needing(new Need(other.id(), List.of()));
    }

    /** This setting, which only counts while the choice {@code other} is one of {@code values}. */
    public Setting<T> onlyIf(Setting<String> other, String... values) {
        List<String> fits = List.of(values);
        if (fits.isEmpty() || !other.choices().containsAll(fits)) {
            throw new IllegalArgumentException(id + " needs a choice that " + other.id() + " does not have: " + fits);
        }
        return needing(new Need(other.id(), fits));
    }

    /** This setting, which only counts while the choice {@code other} is none of {@code values}, such as "off". */
    public Setting<T> onlyIfNot(Setting<String> other, String... values) {
        List<String> rest = new ArrayList<>(other.choices());
        if (values.length == 0 || !rest.removeAll(Arrays.asList(values)) || rest.isEmpty()) {
            throw new IllegalArgumentException(id + " needs a choice that " + other.id() + " does not have");
        }
        return needing(new Need(other.id(), rest));
    }

    /** The same by id, for a setting declared later or in another feature: a switch, or a choice with {@code values}. */
    public Setting<T> onlyIf(String other, String... values) {
        return needing(new Need(Id.of(other), List.of(values)));
    }

    private Setting<T> needing(Need need) {
        List<Need> all = new ArrayList<>(needs);
        all.add(need);
        return new Setting<>(id, kind, valueType, defaultValue, min, max, choices, place, List.copyOf(all));
    }

    /** What has to be so for this setting to count, empty for most. */
    public List<Need> needs() {
        return needs;
    }

    /** This setting, always in sight on the settings screen ({@link Place#MAIN}). */
    public Setting<T> main() {
        return new Setting<>(id, kind, valueType, defaultValue, min, max, choices, Place.MAIN, needs);
    }

    /** This setting, under "more" on the settings screen ({@link Place#MORE}): fine tuning most players never need. */
    public Setting<T> more() {
        return new Setting<>(id, kind, valueType, defaultValue, min, max, choices, Place.MORE, needs);
    }

    public Place place() {
        return place;
    }

    public Id id() {
        return id;
    }

    public Kind kind() {
        return kind;
    }

    public Class<T> valueType() {
        return valueType;
    }

    public T defaultValue() {
        return defaultValue;
    }

    public double min() {
        return min;
    }

    public double max() {
        return max;
    }

    public List<String> choices() {
        return choices;
    }

    /** Returns {@code value} if it is acceptable for this setting, otherwise empty. */
    public Optional<T> validate(T value) {
        boolean ok = switch (kind) {
            case TOGGLE, TEXT, COLOR -> true;
            case WHOLE_NUMBER -> (Long) value >= min && (Long) value <= max;
            case NUMBER -> !((Double) value).isNaN() && (Double) value >= min && (Double) value <= max;
            case CHOICE -> choices.contains(value);
        };
        return ok ? Optional.of(value) : Optional.empty();
    }

    @Override
    public String toString() {
        return "Setting[" + id + "]";
    }
}
