package io.github.maltenn.skyblockultimate.core.world;

import static io.github.maltenn.skyblockultimate.core.world.WaypointFormat.*;
import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Group;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Clipboard envelope and detection. No clipboard, clock or game access here. */
public final class WaypointCodec {
    private static final String OURS = "SBU-WP1:";
    private static final String BLOCKER = "[Skyblocker-Waypoint-Data-V1]";
    private static final String OLD = "[Skyblocker::OrderedWaypoints::v1]";
    private static final String TILS = "<Skytils-Waypoint-Data>(V";
    private static final Pattern VERSION = Pattern.compile(Pattern.quote(TILS) + "(\\d+)\\):");
    private static final String TRIED = "Not a waypoint export. Tried: sbu, skyblocker, skytils, coleweight, text";
    private static final int MAX_TEXT = 256 * 1024;
    private static final int MAX_JSON = 1024 * 1024;

    private WaypointCodec() {}

    public sealed interface Read {
        record Ok(String formatLabel, List<Group> groups, List<String> notes) implements Read {
            public Ok {
                groups = List.copyOf(groups);
                notes = List.copyOf(notes);
            }
        }
        record Failed(String reason) implements Read {}
    }

    public static Read read(String text, Optional<WaypointFormat> forced, IslandNames islands) {
        try {
            checkSize(text.length(), MAX_TEXT);
            String input = text.strip();
            for (String quote : List.of("```", "`", "\"", "'")) {
                if (input.length() >= 2 * quote.length() && input.startsWith(quote) && input.endsWith(quote)) {
                    input = input.substring(quote.length(), input.length() - quote.length()).strip();
                    break;
                }
            }
            return decode(input, forced.orElse(null), new WaypointReader(islands));
        } catch (IllegalArgumentException ex) {
            return new Read.Failed(ex.getMessage());
        } catch (RuntimeException ex) {
            return new Read.Failed("damaged data");
        }
    }

    private static Read decode(String input, WaypointFormat forced, WaypointReader reader) {
        if (forced == SBU || forced == null && input.startsWith(OURS)) {
            return reader.sbu(unpack(input, OURS).getAsJsonObject());
        }
        boolean old = input.startsWith(OLD);
        if (forced == SKYBLOCKER || forced == null && (old || input.startsWith(BLOCKER))) {
            return reader.skyblocker(unpack(input, old ? OLD : BLOCKER), old);
        }
        if ((forced == null || forced == SKYTILS) && input.startsWith(TILS)) {
            var version = VERSION.matcher(input);
            if (!version.lookingAt()) throw new IllegalArgumentException("damaged Skytils header");
            if (!version.group(1).equals("1")) {
                throw new IllegalArgumentException("unsupported Skytils version " + WaypointSet.cut(version.group(1), 12));
            }
            return reader.skytils(unpack(input, version.group()));
        }
        if (forced == TEXT) return reader.text(input);
        if (forced == COLEWEIGHT) return reader.coleweight(json(input).getAsJsonArray());
        if (!looksJson(input) && (forced == SKYTILS || input.matches("[A-Za-z0-9+/=]{16,}"))) {
            byte[] bytes = base64(input);
            String decoded = new String(bytes, UTF_8).strip();
            if (forced == SKYTILS || looksJson(decoded)) input = utf8(bytes).strip();
        }
        if (forced == SKYTILS) return reader.skytils(json(input));
        if (looksJson(input)) {
            JsonElement root = json(input);
            if (root.isJsonObject() && root.getAsJsonObject().has("categories")) return reader.skytils(root);
            if (root.isJsonArray() && !root.getAsJsonArray().isEmpty()) {
                JsonObject first = root.getAsJsonArray().get(0).getAsJsonObject();
                if (!first.has("name") && (first.has("options") || first.has("r") || first.has("g") || first.has("b"))) {
                    return reader.coleweight(root.getAsJsonArray());
                }
                if (first.has("name") && first.has("x")) return reader.skytils(root);
                if (first.has("pos")) throw new IllegalArgumentException("Skyblocker data without its header");
            }
            throw new IllegalArgumentException(TRIED);
        }
        if (input.isEmpty() || !input.matches("(?is)[x+\\d-].*") && !input.matches("(?s).*?[;\\r\\n].*")) {
            throw new IllegalArgumentException(TRIED);
        }
        return reader.text(input);
    }

    private static boolean looksJson(String text) {
        return text.startsWith("{") || text.startsWith("[");
    }

    private static void checkSize(int size, int limit) {
        if (size > limit) throw new IllegalArgumentException("too large");
    }

    private static byte[] base64(String input) {
        try {
            return Base64.getDecoder().decode(input);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("damaged Base64");
        }
    }

    private static String utf8(byte[] bytes) {
        try {
            return UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException ex) {
            throw new IllegalArgumentException("damaged data");
        }
    }

    private static JsonElement unpack(String text, String prefix) {
        if (!text.startsWith(prefix)) throw new IllegalArgumentException("expected " + prefix);
        byte[] data = base64(text.substring(prefix.length()));
        try (var stream = new SingleMember(data)) {
            byte[] bytes = stream.readNBytes(MAX_JSON + 1);
            checkSize(bytes.length, MAX_JSON);
            return json(utf8(bytes));
        } catch (IOException ex) {
            throw new IllegalArgumentException("damaged data");
        }
    }

    // JDK 25 recursively calls read for concatenated gzip members. A string of
    // empty members can exhaust the stack without ever reaching the byte limit.
    private static final class SingleMember extends GZIPInputStream {
        private boolean reading;

        SingleMember(byte[] bytes) throws IOException {
            super(new ByteArrayInputStream(bytes));
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            if (reading) throw new IOException("multiple gzip members");
            reading = true;
            try {
                return super.read(buffer, offset, length);
            } finally {
                reading = false;
            }
        }
    }

    private static JsonElement json(String input) {
        boolean quoted = false;
        int depth = 0;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (quoted && c == '\\') i++;
            else if (c == '"') quoted = !quoted;
            else if (!quoted && (c == '[' || c == '{')) {
                if (++depth > 16) throw new IllegalArgumentException("too deeply nested");
            } else if (!quoted && (c == ']' || c == '}')) {
                if (--depth < 0) throw new IllegalArgumentException("damaged data");
            }
        }
        try (var reader = new JsonReader(new StringReader(input))) {
            reader.setNestingLimit(16);
            JsonElement parsed = JsonParser.parseReader(reader);
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new IllegalArgumentException("damaged data");
            return parsed;
        } catch (IOException | RuntimeException ex) {
            throw new IllegalArgumentException("damaged data");
        }
    }

    public static String write(WaypointFormat format, List<Group> groups, IslandNames islands) {
        if (groups.size() > 64 || groups.stream().mapToLong(g -> g.points().size()).sum() > 1000) {
            throw new IllegalArgumentException("maximum 64 groups and 1000 points");
        }
        String output = switch (format) {
            case SBU -> pack(OURS, WaypointWriter.sbu(groups));
            case SKYBLOCKER -> pack(BLOCKER, WaypointWriter.skyblocker(groups, islands));
            case SKYTILS -> pack(TILS + "1):", WaypointWriter.skytils(groups, islands));
            case COLEWEIGHT -> WaypointWriter.coleweight(groups).toString();
            case TEXT -> WaypointWriter.text(groups);
        };
        checkSize(output.length(), MAX_TEXT);
        return output;
    }

    private static String pack(String prefix, JsonElement json) {
        byte[] bytes = json.toString().getBytes(UTF_8);
        checkSize(bytes.length, MAX_JSON);
        var out = new ByteArrayOutputStream();
        try (var stream = new GZIPOutputStream(out)) {
            stream.write(bytes);
        } catch (IOException ex) {
            throw new IllegalArgumentException("could not compress waypoints");
        }
        return prefix + Base64.getEncoder().encodeToString(out.toByteArray());
    }
}
