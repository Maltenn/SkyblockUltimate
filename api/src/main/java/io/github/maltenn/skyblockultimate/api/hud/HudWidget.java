package io.github.maltenn.skyblockultimate.api.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Function;

/**
 * A HUD widget, described once and drawn by the platform. The content function turns values into
 * an {@link Element} tree. It is called again only when a value it read has changed, never per
 * frame, so a visible widget costs only the replay of its cached draw list.
 *
 * <p>The same content function draws the editor preview, fed with {@link #previewValues()}, so a
 * widget can be placed even when its feature has nothing to show right now.
 *
 * @param id stable id, also the key of the widget's saved placement
 * @param name translation key of the name shown in the editor
 * @param settings id of the feature or setting group the editor opens on right-click
 * @param defaultPlacement where the widget sits until the user moves it
 * @param content builds what to show; returning {@link Element#EMPTY} hides the widget
 * @param previewValues values used in the editor instead of live ones, by key
 * @param show when the card is on screen until the player picks otherwise (density first:
 *     {@link Show#WHEN_ACTIVE} for every card except the clock)
 * @param shownByDefault false for a card the player adds in the editor (density first: at most
 *     three cards on screen by default)
 * @param activity ids of the values whose change wakes a {@link Show#WHEN_ACTIVE} card; empty
 *     means any value the content reads. Leave out values that tick on their own (a countdown, a
 *     rate that decays), or the card never goes idle
 * @param rows how many lines the card shows on the HUD, 1 or 2 (density first); the rest show
 *     while the HUD details key is held and in the editor
 * @param happening whether the card's subject is happening right now (round 4, Marc: "things should
 *     only appear if they are actually happening"): crops broken in the last seconds, pests alive,
 *     an event about to start. A {@link Show#WHEN_ACTIVE} card shows while it is true, and for
 *     {@link #IDLE_SECONDS} after a change of an activity value. Read on every rebuild of the
 *     content, with the same values; {@code null} when the card has no such signal. A card with a
 *     signal and no {@link #activity} values wakes on the signal alone
 * @param system true for a panel the mod itself owns (data notices, the recording guide): drawn
 *     on the HUD when it has something to say, never listed or placed in the HUD editor (round 5,
 *     Marc: the editor "definitely shouldn't say Mod notices")
 * @param click what a left click on the card does while the chat is open (round 5: cycle the
 *     card's choice, for example the price a profit counts at); client-side only, never a message
 *     to the server. {@code null} when a click does nothing. While the pointer is over a card, its
 *     content reads {@link #HOVERED} as {@code true} and the card opens like the details key
 * @param place the card whose place this one shares ({@link Builder#takesTurns}), or its own id
 * @param turn who goes first at a shared place: the highest with something to show
 */
@Experimental
public record HudWidget(Id id, String name, Id settings, Placement defaultPlacement,
                        Function<ValueReader, Element> content, Map<ValueKey<?>, Object> previewValues,
                        Show show, boolean shownByDefault, Set<Id> activity, int rows,
                        Predicate<ValueReader> happening, boolean system,
                        Runnable click, Id place, int turn) {
    /**
     * {@code true} while the pointer is over this card in the open chat (round 5): the card is
     * drawn expanded, with a handle, and its content may show its controls (a price source strip).
     * Never published: the HUD answers it for the card it builds.
     */
    public static final ValueKey<Boolean> HOVERED = ValueKey.of("hud.hovered", Boolean.class);
    /** Virtual value for content that should only appear while the details key is held. */
    public static final ValueKey<Boolean> EXPANDED = ValueKey.of("hud.expanded", Boolean.class);

    /**
     * True while the chat screen is open. The HUD supplies this to content and happening
     * readers without publishing it. Defaults to false when the host supplies no signal.
     */
    @Experimental
    public static final ValueKey<Boolean> CHAT_OPEN = ValueKey.of("hud.chat_open", Boolean.class);

    /** Seconds without a change before a {@link Show#WHEN_ACTIVE} card fades out. */
    public static final int IDLE_SECONDS = 10;

    public HudWidget(Id id, String name, Id settings, Placement defaultPlacement,
                     Function<ValueReader, Element> content, Map<ValueKey<?>, Object> previewValues) {
        this(id, name, settings, defaultPlacement, content, previewValues, Show.WHEN_ACTIVE, true, Set.of(),
                io.github.maltenn.skyblockultimate.api.ui.Ui.DEFAULT_ROWS, null, false, null, null, 0);
    }

    public HudWidget {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        Objects.requireNonNull(settings);
        Objects.requireNonNull(defaultPlacement);
        Objects.requireNonNull(content);
        Objects.requireNonNull(show);
        place = place == null ? id : place;
        activity = Set.copyOf(activity);
        if (rows < 1 || rows > io.github.maltenn.skyblockultimate.api.ui.Ui.DEFAULT_ROWS) {
            throw new IllegalArgumentException("a card shows 1 or 2 rows by default, not " + rows);
        }
        previewValues = Map.copyOf(previewValues);
        previewValues.forEach((key, value) -> {
            if (!key.type().isInstance(value)) {
                throw new IllegalArgumentException("preview value for " + key.id() + " is not a "
                        + key.type().getSimpleName());
            }
        });
    }

    /** Reads preview values the same way live values are read. */
    public ValueReader previewReader() {
        Map<ValueKey<?>, Object> values = previewValues;
        return new ValueReader() {
            @Override
            public <T> Optional<T> get(ValueKey<T> key) {
                return Optional.ofNullable(values.get(key)).map(key.type()::cast);
            }

            @Override
            public Optional<Object> get(Id id) {
                for (Map.Entry<ValueKey<?>, Object> entry : values.entrySet()) {
                    if (entry.getKey().id().equals(id)) {
                        return Optional.of(entry.getValue());
                    }
                }
                return Optional.empty();
            }
        };
    }

    public static Builder builder(String id) {
        return new Builder(Id.of(id));
    }

    /** Builds a {@link HudWidget}; the name key and settings link default from the id. */
    public static final class Builder {
        private final Id id;
        private String name;
        private Id settings;
        private Placement placement = Placement.screen(io.github.maltenn.skyblockultimate.api.ui.Anchor.TOP_LEFT, 4, 4);
        private Function<ValueReader, Element> content;
        private final Map<ValueKey<?>, Object> preview = new HashMap<>();
        private Show show = Show.WHEN_ACTIVE;
        private boolean shownByDefault = true;
        private final java.util.LinkedHashSet<Id> activity = new java.util.LinkedHashSet<>();
        private int rows = io.github.maltenn.skyblockultimate.api.ui.Ui.DEFAULT_ROWS;
        private Predicate<ValueReader> happening;
        private boolean system;
        private Runnable click;
        private Id place;
        private int turn;

        private Builder(Id id) {
            this.id = id;
        }

        public Builder name(String translationKey) {
            this.name = translationKey;
            return this;
        }

        public Builder settings(String settingsId) {
            this.settings = Id.of(settingsId);
            return this;
        }

        public Builder placement(Placement value) {
            this.placement = value;
            return this;
        }

        public Builder content(Function<ValueReader, Element> value) {
            this.content = value;
            return this;
        }

        public <T> Builder preview(ValueKey<T> key, T value) {
            preview.put(key, value);
            return this;
        }

        /** When the card is on screen by default; {@link Show#WHEN_ACTIVE} unless set. */
        public Builder show(Show value) {
            this.show = Objects.requireNonNull(value);
            return this;
        }

        /** Off the HUD until the player adds it in the editor (density first: at most 3 cards by default). */
        public Builder hiddenByDefault() {
            this.shownByDefault = false;
            return this;
        }

        /**
         * The values whose change wakes the card when it shows {@link Show#WHEN_ACTIVE}. Without
         * this, a change of any value the content reads does.
         */
        public Builder activity(ValueKey<?>... keys) {
            for (ValueKey<?> key : keys) {
                activity.add(key.id());
            }
            return this;
        }

        /** Lines the card shows on the HUD: 1 or 2 (2 unless set); the rest wait for the details key. */
        public Builder rows(int value) {
            this.rows = value;
            return this;
        }

        /**
         * Whether the card's subject is happening now; a {@link Show#WHEN_ACTIVE} card shows while
         * it is true (round 4: the HUD is empty while the player is idle).
         */
        public Builder happening(Predicate<ValueReader> value) {
            this.happening = Objects.requireNonNull(value);
            return this;
        }

        /**
         * A panel the mod itself owns (data notices, the recording guide): on the HUD when it has
         * something to say, never in the HUD editor's list or canvas.
         */
        public Builder system() {
            this.system = true;
            return this;
        }

        /**
         * What a left click on the card does while the chat is open (round 5): client-side only,
         * for example cycling a display choice. The card shows a handle on hover.
         */
        public Builder onClick(Runnable value) {
            this.click = Objects.requireNonNull(value);
            return this;
        }

        /**
         * Takes turns with {@code widget} (round 12, Marc: things that cannot be on screen together are one
         * card that changes): the cards that share a place show one at a time, the one with the highest
         * {@code turn} that has something to say, where the player put {@code widget}. Each keeps its own
         * switch. {@code widget} itself has turn 0: it shows when no other one does.
         */
        public Builder takesTurns(String widget, int value) {
            this.place = Id.of(widget);
            this.turn = value;
            return this;
        }

        public HudWidget build() {
            return new HudWidget(id, name != null ? name : "hud." + id, settings != null ? settings : id,
                    placement, content, preview, show, shownByDefault, activity, rows, happening, system,
                    click, place, turn);
        }
    }
}
