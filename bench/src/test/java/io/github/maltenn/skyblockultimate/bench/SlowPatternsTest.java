package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.JarURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * An override from the data repository is refused when it is too slow ({@code SlowExpressions}). Overrides are written
 * from the mod's own patterns, so each of those must pass, or the fix for it could never be sent.
 */
class SlowPatternsTest {
    private static final String ROOT = "io/github/maltenn/skyblockultimate";

    @Test
    void everyPatternOfTheModWouldPassAsAnOverride() throws Exception {
        var patterns = patterns();
        assertTrue(patterns.size() > 2000, "only " + patterns.size() + " patterns found");
        Method slow = Class.forName("io.github.maltenn.skyblockultimate.core.data.SlowExpressions")
                .getDeclaredMethod("slow", Pattern.class, List.class);
        slow.setAccessible(true);
        var refused = new ArrayList<String>();
        var took = new TreeMap<Long, String>(Collections.reverseOrder());
        for (TextPattern pattern : patterns) {
            long start = System.nanoTime();
            if ((boolean) slow.invoke(null, pattern.compiled(), pattern.examples())) refused.add(pattern.key().value());
            took.put(System.nanoTime() - start, pattern.key().value());
        }
        System.out.println(patterns.size() + " patterns, " + took.keySet().stream().mapToLong(n -> n).sum() / 1_000_000
                + " ms; slowest " + took.entrySet().stream().limit(8)
                .map(e -> e.getValue() + " " + e.getKey() / 1000 + " us").toList());
        assertEquals(List.of(), refused);
    }

    /** All pattern constants, alone or in a list or map, of every class with one. */
    private static Collection<TextPattern> patterns() throws Exception {
        var classes = new TreeSet<String>();
        for (URL root : Collections.list(SlowPatternsTest.class.getClassLoader().getResources(ROOT))) {
            if (root.openConnection() instanceof JarURLConnection jar) {
                jar.getJarFile().stream().map(e -> e.getName()).filter(n -> n.startsWith(ROOT) && n.endsWith(".class"))
                        .forEach(classes::add);
            } else {
                Path top = Path.of(URI.create(root.toString()));
                try (var files = Files.walk(top)) {
                    files.filter(f -> f.toString().endsWith(".class"))
                            .forEach(f -> classes.add(ROOT + "/" + top.relativize(f).toString().replace('\\', '/')));
                }
            }
        }
        assertFalse(classes.isEmpty());
        var found = new TreeMap<String, TextPattern>();
        for (String name : classes) {
            Class<?> owner = Class.forName(name.substring(0, name.length() - 6).replace('/', '.'), false,
                    SlowPatternsTest.class.getClassLoader());
            for (var field : owner.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers())) continue;
                if (field.getType() != TextPattern.class && !Collection.class.isAssignableFrom(field.getType())
                        && !java.util.Map.class.isAssignableFrom(field.getType())) continue;
                field.setAccessible(true);
                collect(field.get(null), found);
            }
        }
        return found.values();
    }

    private static void collect(Object value, TreeMap<String, TextPattern> into) {
        if (value instanceof TextPattern pattern) into.put(pattern.key() + " " + pattern.regex(), pattern);
        else if (value instanceof java.util.Map<?, ?> map) map.values().forEach(v -> collect(v, into));
        else if (value instanceof Collection<?> list) list.forEach(v -> collect(v, into));
    }
}
