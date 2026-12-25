package io.github.maltenn.skyblockultimate.core.custom;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** The wrapping every share code has: a prefix, then Base64 of zipped JSON, whose checksum finds a cut or changed code. */
public final class CodeText {
    public static final String DAMAGED = "This code is damaged. Copy all of it";
    public static final String NEWER = "This code needs a newer version of the mod";

    private CodeText() {
    }

    public static String pack(String prefix, JsonObject root) {
        var out = new ByteArrayOutputStream();
        try (var zip = new GZIPOutputStream(out)) {
            zip.write(root.toString().getBytes(UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return prefix + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
    }

    /** Without the quotes a chat program puts around code, and without line breaks. */
    public static String bare(String text) {
        String code = text.strip();
        for (String quote : List.of("```", "`", "\"", "'")) {
            if (code.length() > 2 * quote.length() && code.startsWith(quote) && code.endsWith(quote)) {
                code = code.substring(quote.length(), code.length() - quote.length()).strip();
                break;
            }
        }
        return code;
    }

    /**
     * What stands after the prefix. Never more than {@code maxJson} bytes are unpacked, however much the code promises.
     *
     * @throws IllegalArgumentException when it cannot be read, with one short line for the player
     */
    public static JsonObject unpack(String packed, int maxJson) {
        byte[] zipped;
        try {
            zipped = Base64.getUrlDecoder().decode(packed.replaceAll("\\s+", ""));
        } catch (IllegalArgumentException wrong) {
            throw new IllegalArgumentException(DAMAGED);
        }
        try (var zip = new GZIPInputStream(new ByteArrayInputStream(zipped))) {
            byte[] raw = zip.readNBytes(maxJson + 1);
            if (raw.length > maxJson) throw new IllegalArgumentException("This code holds too much");
            return JsonParser.parseString(new String(raw, UTF_8)).getAsJsonObject();
        } catch (IOException | JsonParseException | IllegalStateException wrong) {
            throw new IllegalArgumentException(DAMAGED);
        }
    }
}
