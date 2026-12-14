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
 */
@Experimental
public record HudWidget(Id id, String name, Id settings, Placement defaultPlacement,
                        Function<ValueReader, Element> content, Map<ValueKey<?>, Object> previewValues) {
    public HudWidget {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        Objects.requireNonNull(settings);
        Objects.requireNonNull(defaultPlacement);
        Objects.requireNonNull(content);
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

        public HudWidget build() {
            return new HudWidget(id, name != null ? name : "hud." + id, settings != null ? settings : id,
                    placement, content, preview);
        }
    }
}
