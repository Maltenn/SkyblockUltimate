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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Holds setting values in four layers over the code's defaults: what the user's preset says, what the look they wear
 * says, what the user chose, and temporary overrides on top (the remote kill switch, later also per-island and
 * conditional overrides). Only what the user chose is ever saved.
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
    /**
     * Key of the last change of defaults this file went through, see {@link SettingMoves#once}. It is no format version: an
     * older version of the mod reads such a file as before.
     */
    private static final String DEFAULTS_KEY = "_defaults";
    private static final int MAX_DECODED = 8192;

    private final ClientThread clientThread;
    private final Set<Id> sessionOnly = new HashSet<>();
    private final Map<Id, JsonElement> userValues = new TreeMap<>();
    /** What the player's preset says, by id. Not theirs, and never saved. */
    private Map<Id, JsonElement> preset = Map.of();
    /** The setting that says which look the player chose, or null; what each look says; and what the chosen one says. */
    private Id lookSetting;
    private Map<String, Map<Id, JsonElement>> looks = Map.of();
    private Consumer<Runnable> together = Runnable::run;
    private Map<Id, JsonElement> worn = Map.of();
    private final Map<Id, Object> overrides = new HashMap<>();
    /** By setting, the first of a chain: an island change adds 1,500, nearly every one alone. */
    private final Map<Id, Listener<?>> listeners = new HashMap<>();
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
        return own(setting);
    }

    /** The player's own value (or what their preset says), whatever {@link #override} shows in its place. */
    public <T> T own(Setting<T> setting) {
        Optional<T> own = userValue(setting);
        return own.isPresent() ? own.get() : presetValue(setting);
    }

    @Override
    public <T> T presetValue(Setting<T> setting) {
        JsonElement raw = worn.getOrDefault(setting.id(), preset.get(setting.id()));
        return raw == null ? setting.defaultValue() : LookPreset.decode(setting, raw).orElse(setting.defaultValue());
    }

    /** What the player has, not what a kill switch shows. */
    @Override
    public boolean isChanged(Setting<?> setting) {
        return !own(setting).equals(presetValue(setting));
    }

    /** Whether the player has a value of their own here, the default included. */
    public boolean isStored(Setting<?> setting) {
        return userValues.containsKey(setting.id());
    }

    /** Lays another preset under the player's values. Those who listen hear of what reads differently now. */
    public void preset(Map<Id, JsonElement> values) {
        clientThread.check("SettingsStore.preset");
        Map<Id, JsonElement> next = Map.copyOf(values);
        lay(preset, next, () -> preset = next);
    }

    /**
     * What each look says, laid under the player's values too. Choosing a look stores its values, so a setting that is
     * newer than that choice has none stored, and would show another look's default. It reads as the chosen look has it
     * instead. Only a look that is stored counts, and whatever the player has stored of their own wins, always.
     *
     * @param setting which look the player chose
     * @param values by look, only what the look names
     * @param batch runs what a change of look sets off as one change
     */
    public void looks(Setting<String> setting, Map<String, Map<String, JsonElement>> values, Consumer<Runnable> batch) {
        clientThread.check("SettingsStore.looks");
        lookSetting = setting.id();
        Map<String, Map<Id, JsonElement>> all = new HashMap<>();
        values.forEach((look, named) -> {
            Map<Id, JsonElement> byId = new HashMap<>();
            named.forEach((id, value) -> byId.put(Id.of(id), value));
            all.put(look, Map.copyOf(byId));
        });
        looks = Map.copyOf(all);
        together = Objects.requireNonNull(batch);
        wear();
    }

    /** Lays the values of the stored look under the player's. */
    private void wear() {
        JsonElement look = lookSetting == null ? null : userValues.get(lookSetting);
        Map<Id, JsonElement> next = look instanceof JsonPrimitive name && name.isString()
                ? looks.getOrDefault(name.getAsString(), Map.of()) : Map.of();
        lay(worn, next, () -> worn = next);
    }

    private void lay(Map<Id, JsonElement> old, Map<Id, JsonElement> next, Runnable put) {
        Set<Id> touched = new HashSet<>(old.keySet());
        touched.addAll(next.keySet());
        touched.removeIf(id -> Objects.equals(old.get(id), next.get(id)));
        if (touched.isEmpty()) {
            return;
        }
        Map<Listener<?>, Object> before = new LinkedHashMap<>();
        for (Id id : touched) {
            for (Listener<?> one = listeners.get(id); one != null; one = one.next) {
                before.put(one, get(one.setting));
            }
        }
        put.run();
        decoded.clear();
        before.forEach((listener, was) -> {
            if (!was.equals(get(listener.setting))) {
                listener.notifyChanged();
            }
        });
        onEffect.run();
    }

    @Override
    public <T> void set(Setting<T> setting, T value) {
        clientThread.check("Settings.set");
        if (setting.validate(Objects.requireNonNull(value)).isEmpty()) {
            throw new IllegalArgumentException(value + " is not valid for " + setting);
        }
        change(setting, () -> {
            // What the preset says anyway is no choice of its own: the next preset may change it again.
            if (preset.containsKey(setting.id()) && !worn.containsKey(setting.id()) && value.equals(presetValue(setting))) {
                userValues.remove(setting.id());
            } else {
                userValues.put(setting.id(), encode(value));
            }
        });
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
                guard.guard("setting ", setting.id(), Objects.requireNonNull(listener)));
        Listener<?> last = listeners.putIfAbsent(setting.id(), entry);
        if (last != null) {
            while (last.next != null) {
                last = last.next;
            }
            last.next = entry;
        }
        return entry;
    }

    private void remove(Listener<?> gone) {
        Listener<?> before = listeners.get(gone.setting.id());
        if (before == gone) {
            if (gone.next == null) {
                listeners.remove(gone.setting.id());
            } else {
                listeners.put(gone.setting.id(), gone.next);
            }
            return;
        }
        while (before != null && before.next != gone) {
            before = before.next;
        }
        if (before != null) {
            before.next = gone.next;
        }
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
        int moved = SettingMoves.done(userValues);
        if (moved > 0) root.addProperty(SettingMoves.DONE_KEY, moved);
        root.addProperty(DEFAULTS_KEY, SettingMoves.DEFAULTS);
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
        SettingMoves.once(loaded, JsonParser.parseString(json).getAsJsonObject().get(DEFAULTS_KEY));
        JsonElement moved = JsonParser.parseString(json).getAsJsonObject().get(SettingMoves.DONE_KEY);
        SettingMoves.file(loaded, moved instanceof JsonPrimitive p && p.isNumber() ? p.getAsInt() : 0);
        userValues.clear();
        loaded.keySet().removeAll(sessionOnly);
        userValues.putAll(loaded);
        decoded.clear();
        wear();
    }

    /**
     * Settings of an older version under the ids of this one.
     *
     * @param values by id, where JSON null stands for the default. An id that is gone for good is still in here
     * @param lost old ids whose value could not be put anywhere safely
     */
    public record Moved(Map<String, JsonElement> values, List<String> lost) {
        public Moved {
            lost = List.copyOf(lost);
        }
    }

    /** What puts back these old values, where JSON null stands for the default. Changes nothing. */
    public Moved movedBackup(Map<String, JsonElement> part) {
        clientThread.check("SettingsStore.movedBackup");
        return SettingMoves.backup(part, userValues);
    }

    /** The settings of a pack that an older version may have made. What cannot be moved keeps its old id. */
    public static Map<String, JsonElement> movedPack(Map<String, ? extends JsonElement> part) {
        return SettingMoves.pack(part);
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
        return raw == null ? Optional.empty() : LookPreset.decode(setting, raw);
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
        if (setting.id().equals(lookSetting)) {
            // First the values under the player's, then those who hear of the look: they store the rest of it.
            together.accept(() -> changeOne(setting, () -> {
                mutation.run();
                wear();
            }));
        } else {
            changeOne(setting, mutation);
        }
    }

    private <T> void changeOne(Setting<T> setting, Runnable mutation) {
        T before = get(setting);
        mutation.run();
        decoded.clear();
        T after = get(setting);
        if (before.equals(after)) {
            return;
        }
        // Those of this moment, whatever a listener adds or closes.
        List<Listener<?>> all = new ArrayList<>();
        for (Listener<?> one = listeners.get(setting.id()); one != null; one = one.next) {
            all.add(one);
        }
        all.forEach(Listener::notifyChanged);
        onEffect.run();
    }

    /** Its own subscription, and a link in its setting's chain. */
    private final class Listener<T> implements Subscription {
        final Setting<T> setting;
        final Consumer<? super T> consumer;
        Listener<?> next;

        Listener(Setting<T> setting, Consumer<? super T> consumer) {
            this.setting = setting;
            this.consumer = consumer;
        }

        void notifyChanged() {
            consumer.accept(get(setting));
        }

        @Override
        public void close() {
            remove(this);
        }
    }
}
