package io.github.maltenn.skyblockultimate.domain.text;

import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import com.google.gson.Gson;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Optional Items declarations. A reader-only session can run without that module on the classpath. */
public final class FactoryCatalog {
    private FactoryCatalog() {}

    private record Entry(String key, Confidence confidence, String source, String regex, String[] examples) {}

    private static final List<PatternCatalog.Entry> ENTRIES = load().stream()
            .map(e -> new PatternCatalog.Entry(TextPattern.of(e.key, e.regex, e.examples), e.confidence, e.source))
            .toList();

    private static List<Entry> load() {
        var stream = FactoryCatalog.class.getResourceAsStream("/skyblockultimate/chocolate-factory-patterns.json");
        if (stream == null) return List.of();
        try (var in = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return List.of(new Gson().fromJson(in, Entry[].class));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static final TextPattern TITLE = MenuTypes.ALL.stream()
            .filter(type -> type.id().equals("chocolate_factory")).findFirst().orElseThrow().pattern();

    public static boolean matches(PatternCatalog catalog, String title) {
        return catalog.contains(TITLE.key()) && catalog.compiled(TITLE).matcher(title).matches();
    }

    public static void register(PatternCatalog catalog) {
        for (var e : ENTRIES) catalog.add(e.declared(), e.confidence(), e.source());
    }
}
