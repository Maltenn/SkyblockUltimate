package io.github.maltenn.skyblockultimate.core.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Reads {@code bundle.json.gz}: {@code {format: 1, sequence, files: {path: content}}}. */
public final class BundleCodec {
    private BundleCodec() {
    }

    public static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Checks the bundle against its index, then unpacks it with a hard size limit. */
    public static Map<String, JsonElement> decode(DataIndex index, byte[] gzipped) throws DataFormatException {
        if (gzipped.length != index.bundleSize() || !sha256(gzipped).equals(index.bundleSha256())) {
            throw new DataFormatException("bundle does not match its index (size or SHA-256)");
        }
        byte[] raw;
        try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(gzipped))) {
            raw = readLimited(in, DataLimits.MAX_BUNDLE_BYTES);
        } catch (IOException e) {
            throw new DataFormatException("bundle is not valid gzip: " + e.getMessage(), e);
        }
        try {
            JsonObject root = JsonParser.parseString(new String(raw, StandardCharsets.UTF_8)).getAsJsonObject();
            if (root.get("format").getAsInt() != 1) {
                throw new DataFormatException("unknown bundle format " + root.get("format"));
            }
            if (root.get("sequence").getAsLong() != index.sequence()) {
                throw new DataFormatException("bundle sequence differs from its index");
            }
            Map<String, JsonElement> files = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> file : root.getAsJsonObject("files").entrySet()) {
                files.put(file.getKey(), file.getValue());
            }
            return files;
        } catch (RuntimeException e) {
            throw new DataFormatException("bundle does not parse: " + e.getMessage(), e);
        }
    }

    static byte[] readLimited(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int n;
        while ((n = in.read(buffer)) != -1) {
            total += n;
            if (total > limit) {
                throw new IOException("larger than " + limit + " bytes");
            }
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }
}
