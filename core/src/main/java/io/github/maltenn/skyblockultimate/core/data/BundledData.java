package io.github.maltenn.skyblockultimate.core.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The copy of the data repository built into the jar, so the mod works offline and on first
 * start. The build copies the data files to {@code /skyblockultimate/data/} and lists them in
 * {@code files.txt}; {@code sequence.txt} (optional) names the data release it was taken from.
 */
public final class BundledData {
    public static final String ROOT = "/skyblockultimate/data/";

    private BundledData() {
    }

    public static GameData load() throws IOException {
        String list = resource("files.txt");
        if (list == null) {
            return GameData.EMPTY;
        }
        Map<String, JsonElement> files = new LinkedHashMap<>();
        for (String line : list.split("\n")) {
            String path = line.strip();
            if (path.isEmpty()) {
                continue;
            }
            String content = resource(path);
            if (content == null) {
                throw new IOException("bundled data file is listed but missing: " + path);
            }
            files.put(path, JsonParser.parseString(content));
        }
        String sequence = resource("sequence.txt");
        long seq = sequence == null ? 0 : Long.parseLong(sequence.strip());
        return GameDataParser.parse(files, seq, GameData.Origin.BUNDLED, GameData.EMPTY);
    }

    private static String resource(String path) throws IOException {
        try (InputStream in = BundledData.class.getResourceAsStream(ROOT + path)) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
