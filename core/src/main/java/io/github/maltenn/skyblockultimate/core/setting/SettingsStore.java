package io.github.maltenn.skyblockultimate.core.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.CallbackGuard;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Holds setting values in two layers: what the user chose, and temporary overrides on top (the
 * remote kill switch, later also per-island and conditional overrides). Overrides are never saved.
 * Session-only user values also stay in memory and never schedule a save.
 *
 * <p>User values are kept as raw JSON by id. An id that no code declares (a removed feature, an
 * uninstalled add-on, a newer mod version) is preserved untouched when saving, so nothing a user
 * configured is ever lost by switching versions or removing an add-on.
 */
public final class SettingsStore implements Settings {
    /** Key of the format version in the saved file. */
    public static final String VERSION_KEY = "_version";
    public static final int CURRENT_VERSION = 1;
    private static final int MAX_DECODED = 8192;

    private final ClientThread clientThread;
    private final Set<Id> sessionOnly = new HashSet<>();
    private final Map<Id, JsonElement> userValues = new TreeMap<>();
    private final Map<Id, Object> overrides = new HashMap<>();
    private final Map<Id, List<Listener<?>>> listeners = new HashMap<>();
    /** Decoded answers, read many times a frame; emptied by any change. Only the client thread uses it. */
    private final Map<Setting<?>, Object> decoded = new IdentityHashMap<>();
    private Runnable onUserChange = () -> { };
    private Runnable onEffect = () -> { };
    private CallbackGuard guard = CallbackGuard.NONE;

    public SettingsStore(ClientThread clientThread) {
        this.clientThread = Objects.requireNonNull(clientThread);
    }

    /** Set once at startup, before features register callbacks. */
    public void guardWith(CallbackGuard value) {
        guard = Objects.requireNonNull(value);
    }

    /** Mark before loading so even a hand-edited file cannot supply this setting. */
    public void sessionOnly(Setting<?> setting) {
        clientThread.check("SettingsStore.sessionOnly");
        sessionOnly.add(setting.id());
    }

    /** Sets what happens after a user value changed, normally "schedule a save". */
    public void onUserChange(Runnable action) {
        onUserChange = Objects.requireNonNull(action);
    }

    /** Sets what happens after any setting reads differently, after its own listeners: normally "rebuild the cards". */
    public void onEffect(Runnable action) {
        onEffect = Objects.requireNonNull(action);
    }

    @Override
    public <T> T get(Setting<T> setting) {
        if (!clientThread.isCurrent()) {
            return read(setting);
        }
        Object known = decoded.get(setting);
        if (known != null) {
            return setting.valueType().cast(known);
        }
        if (decoded.size() >= MAX_DECODED) {
            decoded.clear(); // settings made on the fly must not pile up
        }
        T value = read(setting);
        decoded.put(setting, value);
        return value;
    }

    private <T> T read(Setting<T> setting) {
        Object override = overrides.get(setting.id());
        if (setting.valueType().isInstance(override)) {
            return setting.valueType().cast(override);
        }
        return userValue(setting).orElse(setting.defaultValue());
    }

    /** The player's own value (or the default), whatever {@link #override} shows in its place. */
    public <T> T own(Setting<T> setting) {
        return userValue(setting).orElse(setting.defaultValue());
    }

    @Override
    public <T> void set(Setting<T> setting, T value) {
        clientThread.check("Settings.set");
        if (setting.validate(Objects.requireNonNull(value)).isEmpty()) {
            throw new IllegalArgumentException(value + " is not valid for " + setting);
        }
        change(setting, () -> userValues.put(setting.id(), encode(value)));
        if (!sessionOnly.contains(setting.id())) onUserChange.run();
    }

    @Override
    public void reset(Setting<?> setting) {
        clientThread.check("Settings.reset");
        change(setting, () -> userValues.remove(setting.id()));
        if (!sessionOnly.contains(setting.id())) onUserChange.run();
    }

    /**
     * Remembers what the player has stored for a setting now, also when that is nothing. Running the result puts
     * exactly that back, never the value an {@link #override} shows in its place.
     */
    public Runnable remember(Setting<?> setting) {
        clientThread.check("SettingsStore.remember");
        JsonElement stored = userValues.get(setting.id());
        return () -> {
            clientThread.check("SettingsStore.remember");
            change(setting, () -> {
                if (stored == null) {
                    userValues.remove(setting.id());
                } else {
                    userValues.put(setting.id(), stored);
                }
            });
            if (!sessionOnly.contains(setting.id())) onUserChange.run();
        };
    }

    @Override
    public <T> Subscription onChange(Setting<T> setting, Consumer<? super T> listener) {
        clientThread.check("Settings.onChange");
        Listener<T> entry = new Listener<>(setting,
                guard.guard("setting " + setting.id(), Objects.requireNonNull(listener)));
        listeners.computeIfAbsent(setting.id(), id -> new ArrayList<>()).add(entry);
        return () -> {
            List<Listener<?>> list = listeners.get(setting.id());
            if (list != null && list.remove(entry) && list.isEmpty()) {
                listeners.remove(setting.id());
            }
        };
    }

    /** Forces a value regardless of the user's choice, until {@link #clearOverride}. Not saved. */
    public <T> void override(Setting<T> setting, T value) {
        clientThread.check("SettingsStore.override");
        if (setting.validate(value).isEmpty()) {
            throw new IllegalArgumentException(value + " is not valid for " + setting);
        }
        change(setting, () -> overrides.put(setting.id(), value));
    }

    public void clearOverride(Setting<?> setting) {
        clientThread.check("SettingsStore.clearOverride");
        change(setting, () -> overrides.remove(setting.id()));
    }

    public boolean isOverridden(Setting<?> setting) {
        return overrides.containsKey(setting.id());
    }

    /** The user layer as JSON text, including values of ids that nothing declares. */
    public String toJson() {
        JsonObject root = new JsonObject();
        root.addProperty(VERSION_KEY, CURRENT_VERSION);
        userValues.forEach((id, value) -> {
            if (!sessionOnly.contains(id)) root.add(id.value(), value);
        });
        return root.toString();
    }

    /**
     * Replaces the user layer with saved content. Listeners are not called: load before features
     * start.
     *
     * @throws IllegalArgumentException if the text is not a settings file this version can read
     */
    public void loadJson(String json) {
        clientThread.check("SettingsStore.loadJson");
        Map<Id, JsonElement> loaded = parse(json);
        SettingMoves.apply(loaded);
        userValues.clear();
        loaded.keySet().removeAll(sessionOnly);
        userValues.putAll(loaded);
        decoded.clear();
    }

    /** Whether {@code json} is a complete, readable settings file; used to pick file or backup. */
    public static boolean isReadable(String json) {
        try {
            parse(json);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static Map<Id, JsonElement> parse(String json) {
        JsonElement parsed;
        try {
            parsed = JsonParser.parseString(json);
        } catch (JsonParseException e) {
            throw new IllegalArgumentException("settings are not valid JSON", e);
        }
        if (!parsed.isJsonObject()) {
            throw new IllegalArgumentException("settings must be a JSON object");
        }
        JsonObject root = parsed.getAsJsonObject();
        JsonElement version = root.get(VERSION_KEY);
        if (version == null || !version.isJsonPrimitive() || !version.getAsJsonPrimitive().isNumber()
                || version.getAsInt() > CURRENT_VERSION) {
            throw new IllegalArgumentException("settings have a missing or newer format version");
        }
        Map<Id, JsonElement> values = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            if (!entry.getKey().equals(VERSION_KEY)) {
                Id id;
                try {
                    id = Id.of(entry.getKey());
                } catch (IllegalArgumentException typo) {
                    continue; // one mistyped name in a hand-edited file must not reset everything else
                }
                values.put(id, entry.getValue());
            }
        }
        return values;
    }

    private <T> Optional<T> userValue(Setting<T> setting) {
        JsonElement raw = userValues.get(setting.id());
        if (raw == null || !raw.isJsonPrimitive()) {
            return Optional.empty();
        }
        JsonPrimitive primitive = raw.getAsJsonPrimitive();
        Object value = switch (setting.kind()) {
            case TOGGLE -> primitive.isBoolean() ? (Object) primitive.getAsBoolean() : null;
            case WHOLE_NUMBER -> primitive.isNumber() && primitive.getAsDouble() == Math.rint(primitive.getAsDouble())
                    ? (Object) primitive.getAsLong() : null;
            case NUMBER -> primitive.isNumber() ? (Object) primitive.getAsDouble() : null;
            case TEXT, CHOICE, COLOR -> primitive.isString() ? primitive.getAsString() : null;
        };
        return value == null ? Optional.empty() : setting.validate(setting.valueType().cast(value));
    }

    private static JsonElement encode(Object value) {
        if (value instanceof Boolean b) {
            return new JsonPrimitive(b);
        }
        if (value instanceof Number n) {
            return new JsonPrimitive(n);
        }
        return new JsonPrimitive((String) value);
    }

    private <T> void change(Setting<T> setting, Runnable mutation) {
        T before = get(setting);
        mutation.run();
        decoded.clear();
        T after = get(setting);
        List<Listener<?>> list = listeners.get(setting.id());
        if (list != null && !before.equals(after)) {
            for (Listener<?> listener : List.copyOf(list)) {
                listener.notifyChanged(this);
            }
        }
        if (!before.equals(after)) onEffect.run();
    }

    private record Listener<T>(Setting<T> setting, Consumer<? super T> consumer) {
        void notifyChanged(SettingsStore store) {
            consumer.accept(store.get(setting));
        }
    }
}
