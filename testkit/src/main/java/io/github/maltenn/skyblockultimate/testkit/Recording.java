package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.domain.fact.FactCodec;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

/**
 * A recorded fact stream, as written by the in-game {@code /sbu record} command: one JSON fact
 * per line. Blank lines and lines starting with {@code #} are ignored, so fixtures can carry
 * comments.
 */
public record Recording(List<TimedFact> facts) {
    public Recording {
        facts = List.copyOf(facts);
    }

    public static Recording of(TimedFact... facts) {
        return new Recording(List.of(facts));
    }

    /** Reads a {@code .jsonl} file, or a gzip-compressed {@code .jsonl.gz} one (large live recordings). */
    public static Recording read(Path file) {
        try (InputStream raw = Files.newInputStream(file);
             InputStream in = file.toString().endsWith(".gz") ? new GZIPInputStream(raw) : raw;
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return read(reader, file.toString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Reads a recording from the test class path, for example {@code /recordings/hub.jsonl}. */
    public static Recording resource(String name) {
        InputStream stream = Recording.class.getResourceAsStream(name);
        if (stream == null) {
            throw new IllegalArgumentException("no recording on the class path: " + name);
        }
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return read(reader, name);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Recording read(Reader reader, String source) throws IOException {
        List<TimedFact> facts = new ArrayList<>();
        BufferedReader lines = new BufferedReader(reader);
        String line;
        int number = 0;
        while ((line = lines.readLine()) != null) {
            number++;
            String trimmed = line.strip();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            try {
                facts.add(FactCodec.decode(trimmed));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(source + " line " + number + ": " + e.getMessage(), e);
            }
        }
        return new Recording(facts);
    }
}
