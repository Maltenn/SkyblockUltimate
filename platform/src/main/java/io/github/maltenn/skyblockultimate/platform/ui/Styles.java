package io.github.maltenn.skyblockultimate.platform.ui;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.setting.SavedStyles;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.setting.StyleCatalog;
import io.github.maltenn.skyblockultimate.core.setting.StyleCode;
import io.github.maltenn.skyblockultimate.core.setting.StyleCode.BadCode;
import io.github.maltenn.skyblockultimate.core.setting.StyleCode.Style;
import io.github.maltenn.skyblockultimate.core.setting.StyleRequest;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The player's whole look as one style: read from the settings, worn, saved by name, and passed on as
 * a code (docs/style-builder.md section 9). Also the two files shared with the launcher: the style it
 * asks for ({@code style-request.json}) and the one in use ({@code style.json}). Client thread only.
 */
public final class Styles {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    /** The saved style worn last, by name. Neither of these is listed in the settings screen. */
    private static final Setting<String> NAME = Setting.text("appearance.saved.name", "");
    private static final Setting<String> REQUEST = Setting.text("appearance.saved.request", "");

    private static StyleCode table;
    private static SavedStyles saved;
    private static Path folder;
    private static Executor io;
    /** Empty after a failed write, which happens on the writer's thread. */
    private static volatile String published = "";

    private Styles() {
    }

    /** Opens the saved styles in the mod's config folder. */
    public static void install(Path config, Executor writer) {
        folder = config;
        io = writer;
        saved = new SavedStyles(config.resolve("styles.json"), writer, problem -> LOG.warn("Skyblock Ultimate: {}", problem));
    }

    static SavedStyles saved() {
        return saved;
    }

    /** The settings a style holds, in the order of its code. */
    static synchronized StyleCode table() {
        if (table == null) {
            try (InputStream in = Styles.class.getResourceAsStream(Looks.TOUR)) {
                if (in == null) {
                    throw new IOException(Looks.TOUR + " is missing");
                }
                table = StyleCode.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
        return table;
    }

    // ---- the player's look as a style -----------------------------------------------------------

    /** What the player has now, whatever a screen is trying on. */
    static Style current(SettingsStore settings) {
        Map<String, Setting<?>> known = Looks.tourKnown();
        Map<String, JsonElement> values = new LinkedHashMap<>();
        for (String id : table().settings()) {
            values.put(id, Looks.json(settings.own(known.get(id))));
        }
        return new Style(Looks.current(settings), values);
    }

    /** The code of what the player has now. */
    static String code(SettingsStore settings) {
        return table().write(current(settings));
    }

    /** The style in a text, such as a chat message a friend sent. */
    static Style read(String text) throws BadCode {
        return table().read(text, Looks.tourKnown(), Looks::start);
    }

    static boolean wears(SettingsStore settings, Style style) {
        return StyleCatalog.chosen(new StyleCatalog.Option("", style.values()), settings, Looks.tourKnown());
    }

    /** Stores every value of a style; the mix it replaces is kept. */
    static void wear(SettingsStore settings, Style style, String name) {
        // First, or the sizes of the game's own chat options would be taken over the style's.
        ChatStyle.adoptSliders();
        keepMix(settings);
        store(settings, style, name);
    }

    /** {@link #wear} for a pack, which keeps what it replaces itself: "Last mix" stays as it is. */
    static void tryOn(SettingsStore settings, Style style) {
        ChatStyle.adoptSliders();
        store(settings, style, "");
    }

    private static void store(SettingsStore settings, Style style, String name) {
        Appearance.batch(() -> {
            settings.set(Appearance.LOOK, style.look());
            StyleCatalog.keep(style.values(), settings, Looks.tourKnown());
        });
        settings.set(NAME, name);
    }

    /** What {@link #tryOn} takes over and a code does not hold: the game's chat sliders and the name of the style worn. */
    static String rest(SettingsStore settings) {
        JsonObject json = new JsonObject();
        double[] sliders = ChatStyle.sliders();
        if (sliders.length > 0) {
            json.addProperty("chat_width", sliders[0]);
            json.addProperty("chat_scale", sliders[1]);
        }
        json.addProperty("name", settings.own(NAME));
        return json.toString();
    }

    /** Puts that back, after the look itself. */
    static void rest(SettingsStore settings, String before) {
        JsonObject json = JsonParser.parseString(before).getAsJsonObject();
        settings.set(NAME, json.get("name").getAsString());
        if (json.has("chat_width")) {
            ChatStyle.sliders(json.get("chat_width").getAsDouble(), json.get("chat_scale").getAsDouble());
        }
    }

    /** Keeps a look the player gave up as "Last mix". A plain look and a saved style need no keeping. */
    static void replaced(String code) {
        boolean plain = Looks.LEVELS.stream().anyMatch(look -> table().write(new Style(look, Looks.start(look))).equals(code));
        if (saved != null && !plain) {
            saved.keepLast(code);
        }
    }

    /** Keeps the player's mix as "Last mix" before something replaces it; a plain look needs no keeping. */
    static void keepMix(SettingsStore settings) {
        Style now = current(settings);
        boolean plain = Looks.LEVELS.stream().anyMatch(look -> {
            Map<String, JsonElement> start = new LinkedHashMap<>(Looks.start(look));
            start.keySet().retainAll(now.values().keySet());
            return wears(settings, new Style(look, start));
        });
        if (saved != null && !plain && savedAs(settings).isEmpty()) {
            saved.keepLast(table().write(now));
        }
    }

    /** The saved style that is exactly what the player has now. */
    static Optional<SavedStyles.Entry> savedAs(SettingsStore settings) {
        return saved.entries().stream().filter(entry -> !entry.last() && style(entry).filter(s -> wears(settings, s)).isPresent())
                .findFirst();
    }

    /** The saved style the player wore last and has changed since. */
    static Optional<SavedStyles.Entry> edited(SettingsStore settings) {
        String name = settings.own(NAME);
        return name.isEmpty() || savedAs(settings).isPresent() ? Optional.empty()
                : saved.entries().stream().filter(entry -> !entry.last() && entry.name().equals(name)).findFirst();
    }

    /** The player gave what they wear a name. */
    static void named(Settings settings, String name) {
        settings.set(NAME, name);
    }

    private static final Map<String, Optional<Style>> READ = new LinkedHashMap<>();

    /** A saved style's values; empty when its code is from a newer version. */
    static Optional<Style> style(SavedStyles.Entry entry) {
        if (READ.size() > 4 * SavedStyles.MOST) {
            READ.clear();
        }
        return READ.computeIfAbsent(entry.code(), code -> {
            try {
                return Optional.of(read(code));
            } catch (BadCode e) {
                return Optional.empty();
            }
        });
    }

    // ---- the launcher ---------------------------------------------------------------------------

    /** Wears the style picked in the launcher, once. Then the game's settings and options must exist. */
    public static void takeRequest(SettingsStore settings) {
        StyleRequest.take(folder.resolve("style-request.json"), problem -> LOG.warn("Skyblock Ultimate: {}", problem))
                .filter(request -> !request.id().equals(settings.own(REQUEST))).ifPresent(request -> {
                    try {
                        Style style = read(request.code());
                        wear(settings, style, "");
                        savedAs(settings).ifPresent(entry -> settings.set(NAME, entry.name()));
                        settings.set(REQUEST, request.id());
                        // Built in the launcher counts as set up.
                        settings.set(Looks.WELCOME_SEEN, true);
                        LOG.info("Skyblock Ultimate: wearing the style from the launcher");
                    } catch (BadCode e) {
                        LOG.warn("Skyblock Ultimate: the launcher's style was refused: {}", e.getMessage());
                    }
                });
        publish(settings);
    }

    /** Tells the launcher what the player wears, when that changed. */
    static void publish(SettingsStore settings) {
        byte[] bytes = inUse(settings);
        if (bytes.length > 0) {
            io.execute(() -> write(bytes));
        }
    }

    /** {@link #publish} at the end of the game, when nothing else gets to run after it. */
    public static void flush(SettingsStore settings) {
        byte[] bytes = inUse(settings);
        if (bytes.length > 0) {
            write(bytes);
        }
    }

    private static byte[] inUse(SettingsStore settings) {
        if (folder == null) {
            return new byte[0];
        }
        JsonObject json = new JsonObject();
        json.addProperty("version", 1);
        json.addProperty("look", Looks.current(settings));
        json.addProperty("code", code(settings));
        savedAs(settings).ifPresent(entry -> json.add("name", new JsonPrimitive(entry.name())));
        String text = new Gson().toJson(json);
        if (text.equals(published)) {
            return new byte[0];
        }
        published = text;
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static void write(byte[] bytes) {
        try {
            AtomicFiles.write(folder.resolve("style.json"), bytes);
        } catch (IOException e) {
            LOG.warn("Skyblock Ultimate could not write style.json: {}", e.toString());
            published = "";
        }
    }
}
