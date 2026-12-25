package io.github.maltenn.skyblockultimate.core.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.function.BiConsumer;

/**
 * Reads a large JSON object a row at a time. A list of several megabytes read as one tree takes about ten times
 * its size in memory until it is read out: a peak every few minutes, for a table of two megabytes.
 */
public final class JsonRows {
    private JsonRows() {
    }

    /**
     * Hands every row of the list or object {@code member} to {@code row}, with its name (null in a list), as it comes.
     * The rest may stand before or behind it, so what it says counts only once this returns.
     *
     * @param what names the text in the error
     * @return the object, with {@code member} emptied if it is a list or an object and as it is otherwise
     */
    public static JsonObject read(Reader json, String what, String member, BiConsumer<String, JsonElement> row)
            throws DataFormatException {
        var root = new JsonObject();
        try (var in = new JsonReader(json)) {
            in.setStrictness(Strictness.LENIENT); // as JsonParser reads
            if (in.peek() != JsonToken.BEGIN_OBJECT) {
                throw new DataFormatException(what + " is not a JSON object");
            }
            in.beginObject();
            while (in.hasNext()) {
                String name = in.nextName();
                JsonToken kind = in.peek();
                if (!name.equals(member) || kind != JsonToken.BEGIN_ARRAY && kind != JsonToken.BEGIN_OBJECT) {
                    root.add(name, JsonParser.parseReader(in));
                } else if (kind == JsonToken.BEGIN_ARRAY) {
                    in.beginArray();
                    while (in.hasNext()) row.accept(null, JsonParser.parseReader(in));
                    in.endArray();
                    root.add(name, new JsonArray());
                } else {
                    in.beginObject();
                    while (in.hasNext()) row.accept(in.nextName(), JsonParser.parseReader(in));
                    in.endObject();
                    root.add(name, new JsonObject());
                }
            }
            in.endObject();
            if (in.peek() != JsonToken.END_DOCUMENT) {
                throw new DataFormatException(what + " is not valid JSON");
            }
            return root;
        } catch (IOException | JsonParseException | IllegalStateException e) {
            throw new DataFormatException(what + " is not valid JSON", e);
        }
    }

    public static JsonObject read(byte[] json, String what, String member, BiConsumer<String, JsonElement> row)
            throws DataFormatException {
        return read(new InputStreamReader(new ByteArrayInputStream(json), StandardCharsets.UTF_8), what, member, row);
    }
}
