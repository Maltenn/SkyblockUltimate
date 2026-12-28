package io.github.maltenn.skyblockultimate.core.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import io.github.maltenn.skyblockultimate.core.storage.SaveSlot;
import io.github.maltenn.skyblockultimate.core.storage.SingleMemberGzip;
import io.github.maltenn.skyblockultimate.core.ui.ThemeCodec;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.zip.GZIPOutputStream;

/**
 * Saves and loads HUD layouts: the layout file, pack sections and copy-paste share strings. Kept
 * apart from feature settings, in its own versioned file ({@code hud_layout.json}).
 *
 * <pre>{@code
 * {"format": 1, "hud_scale": 1.0, "constant_pixel_size": false,
 *  "base": {"garden.visitors": {"target": "screen", "at": "top_right", "self": "top_right",
 *                               "x": -4, "y": 4, "scale": 1.0}},
 *  "contexts": {"island.garden": {"garden.visitors": {...}}}}
 * }</pre>
 *
 * {@code card_scale} is the size of all cards, there when it is not 1; {@code sized} marks a card the player set to
 * exactly 100 %. Targets are {@code screen}, {@code widget:<id>} or {@code vanilla:<element>}. One broken entry
 * is skipped and reported, never the whole file; entries for widgets that are not installed are
 * kept as they are.
 */
public final class LayoutCodec {
    public static final int FORMAT = 1;
    public static final String SHARE_PREFIX = "SBU-HUD1:";
    /** A few cards of a layout: they are placed into another one instead of replacing it. */
    public static final String CARDS_PREFIX = "SBU-CARDS1:";

    private LayoutCodec() {
    }

    /** A loaded layout and the entries that could not be read. */
    public record Loaded(HudLayout layout, List<String> problems) {
    }

    public static String write(HudLayout layout) {
        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT);
        root.addProperty("hud_scale", layout.hudScale());
        root.addProperty("constant_pixel_size", layout.constantPixelSize());
        if (layout.cardScale() != 1) {
            root.addProperty("card_scale", layout.cardScale());
        }
        root.add("base", writeLayer(layout.base()));
        JsonObject contexts = new JsonObject();
        layout.overrides().forEach((context, layer) -> contexts.add(context.value(), writeLayer(layer)));
        root.add("contexts", contexts);
        return root.toString();
    }

    public static Loaded read(String json) {
        JsonObject root;
        try {
            root = JsonParser.parseString(json).getAsJsonObject();
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("HUD layout is not a JSON object", e);
        }
        int format;
        try {
            format = root.has("format") ? root.get("format").getAsInt() : FORMAT;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("HUD layout has no readable format", e);
        }
        if (format > FORMAT) {
            throw new IllegalArgumentException("HUD layout format " + format + " is newer than supported " + FORMAT);
        }
        // Migrations from older formats go here, one step per format version.
        HudLayout layout = new HudLayout();
        List<String> problems = new ArrayList<>();
        readPart(root, "hud_scale", problems, e -> {
            float scale = e.getAsFloat();
            if (!Float.isFinite(scale)) throw new IllegalArgumentException("not a size");
            layout.setHudScale(scale);
        });
        readPart(root, "card_scale", problems, e -> {
            float scale = e.getAsFloat();
            if (!Float.isFinite(scale)) throw new IllegalArgumentException("not a size");
            layout.setCardScale(scale);
        });
        readPart(root, "constant_pixel_size", problems, e -> layout.setConstantPixelSize(e.getAsBoolean()));
        readPart(root, "base", problems, e -> readLayer(e.getAsJsonObject(), null, layout, problems));
        readPart(root, "contexts", problems, all -> {
            for (Map.Entry<String, JsonElement> e : all.getAsJsonObject().entrySet()) {
                try {
                    readLayer(e.getValue().getAsJsonObject(), Id.of(e.getKey()), layout, problems);
                } catch (RuntimeException ex) {
                    problems.add("context " + e.getKey() + ": " + ex.getMessage());
                }
            }
        });
        return new Loaded(layout, problems);
    }

    private static void readPart(JsonObject root, String name, List<String> problems, Consumer<JsonElement> read) {
        if (!root.has(name)) {
            return;
        }
        try {
            read.accept(root.get(name));
        } catch (RuntimeException e) {
            problems.add(name + ": " + e.getMessage());
        }
    }

    /** A compact string to paste in chat or Discord: gzip, then URL-safe Base64. */
    public static String toShareString(HudLayout layout) {
        return pack(SHARE_PREFIX, layout);
    }

    /** A share string of single cards, for another island or another player. */
    public static String cardsToShareString(Map<Id, WidgetLayout> cards) {
        HudLayout layout = new HudLayout();
        cards.forEach((id, entry) -> layout.put(null, id, entry));
        return pack(CARDS_PREFIX, layout);
    }

    public static boolean isCards(String text) {
        return text != null && text.strip().startsWith(CARDS_PREFIX);
    }

    /** The cards of {@link #cardsToShareString}. */
    public static Map<Id, WidgetLayout> cardsFromShareString(String text) {
        return unpack(CARDS_PREFIX, text).layout().base();
    }

    private static String pack(String prefix, HudLayout layout) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
            gzip.write(write(layout).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return prefix + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
    }

    /** At most this many bytes once unpacked, so a pasted string cannot exhaust memory. */
    public static final int MAX_SHARE_BYTES = 1 << 20;

    public static Loaded fromShareString(String text) {
        return unpack(SHARE_PREFIX, text);
    }

    private static Loaded unpack(String prefix, String text) {
        String trimmed = text.strip();
        if (!trimmed.startsWith(prefix)) {
            throw new IllegalArgumentException("not a Skyblock Ultimate HUD layout");
        }
        byte[] packed;
        try {
            packed = Base64.getUrlDecoder().decode(trimmed.substring(prefix.length()));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("the layout string is damaged", e);
        }
        try (var in = new SingleMemberGzip(packed)) {
            byte[] json = in.readNBytes(MAX_SHARE_BYTES + 1);
            if (json.length > MAX_SHARE_BYTES) {
                throw new IllegalArgumentException("the layout string is too large");
            }
            return read(new String(json, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalArgumentException("the layout string is damaged", e);
        }
    }

    /** Writes the file crash-safely. Call from a background worker. */
    public static void save(Path file, HudLayout layout) throws IOException {
        AtomicFiles.write(file, write(layout).getBytes(StandardCharsets.UTF_8));
    }

    /** Loads the file, or its backup if the file is damaged; empty if neither exists or parses. */
    public static Optional<Loaded> load(Path file) throws IOException {
        return AtomicFiles.read(file, LayoutCodec::isReadable).map(b -> read(new String(b, StandardCharsets.UTF_8)));
    }

    /** As {@link #load(Path)}, so that saving through {@code saves} never replaces a file that was not used. */
    public static Optional<Loaded> load(Path file, SaveSlot saves) throws IOException {
        return saves.read(file, LayoutCodec::isReadable).map(b -> read(new String(b, StandardCharsets.UTF_8)));
    }

    private static boolean isReadable(byte[] content) {
        try {
            read(new String(content, StandardCharsets.UTF_8));
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static JsonObject writeLayer(Map<Id, WidgetLayout> layer) {
        JsonObject out = new JsonObject();
        layer.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(e -> out.add(e.getKey().value(), writeEntry(e.getValue())));
        return out;
    }

    private static JsonObject writeEntry(WidgetLayout entry) {
        Placement p = entry.placement();
        JsonObject o = new JsonObject();
        o.addProperty("target", switch (p.target()) {
            case Placement.Target.Screen s -> "screen";
            case Placement.Target.Widget w -> "widget:" + w.id().value();
            case Placement.Target.Vanilla v -> "vanilla:" + v.element().name().toLowerCase(Locale.ROOT);
        });
        o.addProperty("at", p.at().name().toLowerCase(Locale.ROOT));
        o.addProperty("self", p.self().name().toLowerCase(Locale.ROOT));
        o.addProperty("x", p.offsetX());
        o.addProperty("y", p.offsetY());
        o.addProperty("scale", p.scale());
        if (entry.atDefault()) {
            o.addProperty("default", true);
        }
        if (entry.sized() && p.scale() == 1) {
            o.addProperty("sized", true); // any other size says so itself
        }
        if (entry.hidden()) {
            o.addProperty("hidden", true);
        }
        if (entry.locked()) {
            o.addProperty("locked", true);
        }
        if (entry.show() != null) {
            o.addProperty("show", entry.show().name().toLowerCase(Locale.ROOT));
        }
        WidgetStyle s = entry.style();
        if (!s.isEmpty()) {
            JsonObject style = new JsonObject();
            if (s.background() != null) {
                style.addProperty("background", writeColor(s.background()));
            }
            if (s.padding() != null) {
                style.addProperty("padding", s.padding());
            }
            if (s.radius() != null) {
                style.addProperty("radius", s.radius());
            }
            if (s.shadow() != null) {
                style.addProperty("shadow", s.shadow().name().toLowerCase(Locale.ROOT));
            }
            o.add("style", style);
        }
        return o;
    }

    private static void readLayer(JsonObject layer, Id scope, HudLayout out, List<String> problems) {
        for (Map.Entry<String, JsonElement> e : CardMoves.apply(layer).entrySet()) {
            try {
                out.put(scope, Id.of(e.getKey()), readEntry(e.getValue().getAsJsonObject()));
            } catch (RuntimeException ex) {
                problems.add((scope == null ? "" : scope + "/") + e.getKey() + ": " + ex.getMessage());
            }
        }
    }

    private static WidgetLayout readEntry(JsonObject o) {
        String target = o.get("target").getAsString();
        Placement.Target t;
        if (target.equals("screen")) {
            t = Placement.Target.SCREEN;
        } else if (target.startsWith("widget:")) {
            t = new Placement.Target.Widget(Id.of(target.substring(7)));
        } else if (target.startsWith("vanilla:")) {
            t = new Placement.Target.Vanilla(VanillaElement.valueOf(target.substring(8).toUpperCase(Locale.ROOT)));
        } else {
            throw new IllegalArgumentException("unknown target " + target);
        }
        Placement p = new Placement(t, anchor(o, "at"), anchor(o, "self"), o.get("x").getAsFloat(),
                o.get("y").getAsFloat(), o.has("scale") ? o.get("scale").getAsFloat() : 1f);
        WidgetStyle style = WidgetStyle.NONE;
        if (o.has("style")) {
            JsonObject s = o.getAsJsonObject("style");
            style = new WidgetStyle(
                    s.has("background") ? readColor(s.get("background").getAsString()) : null,
                    s.has("padding") ? bounded(s.get("padding").getAsFloat()) : null,
                    s.has("radius") ? bounded(s.get("radius").getAsFloat()) : null,
                    s.has("shadow") ? TextShadow.valueOf(s.get("shadow").getAsString().toUpperCase(Locale.ROOT)) : null);
        }
        Show show = o.has("show") ? Show.valueOf(o.get("show").getAsString().toUpperCase(Locale.ROOT)) : null;
        return new WidgetLayout(p, o.has("hidden") && o.get("hidden").getAsBoolean(),
                o.has("locked") && o.get("locked").getAsBoolean(), style, show,
                o.has("default") && o.get("default").getAsBoolean(),
                p.scale() != 1 || o.has("sized") && o.get("sized").getAsBoolean());
    }

    /** A layout can come from a stranger: a panel edge has no more than this. */
    private static float bounded(float size) {
        return Float.isFinite(size) ? Math.clamp(size, 0f, 64f) : 0;
    }

    private static Anchor anchor(JsonObject o, String field) {
        return Anchor.valueOf(o.get(field).getAsString().toUpperCase(Locale.ROOT));
    }

    private static String writeColor(ColorRef color) {
        return switch (color) {
            case ColorRef.Fixed f -> ThemeCodec.formatColor(f.argb());
            case ColorRef.Token t -> "token:" + t.token().value();
            case ColorRef.Clear t -> "token:" + t.of().token().value(); // the editor never offers one
        };
    }

    private static ColorRef readColor(String text) {
        return text.startsWith("token:") ? new ColorRef.Token(Id.of(text.substring(6)))
                : ColorRef.argb(ThemeCodec.parseColor(text));
    }
}
