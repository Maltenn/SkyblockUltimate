package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * No card writes "1000k" for a million. Every static method of every feature that turns one number into text is asked about
 * numbers just below the next unit. {@code ShortNumber} does it right: use it instead of a form of your own.
 */
class RoundNumbersTest {
    private static final Pattern WRONG = Pattern.compile("(?<![\\d.,])1,?000(?:\\.0+)?[kM]\\b");
    /** Never rounded up, or a plain count of thousands. */
    private static final List<String> MEANT = List.of(
            "MilestoneCard.number", "MilestoneCard.goal", // milestones of the game, exact numbers
            "KeyCard.compact", // what one Kuudra key costs; its own test has the step from k to M
            "FameLines.compact", "ContestTally.score", "StewStock.number");

    @Test
    void nothingIsAThousandThousand() throws IOException {
        var wrong = new TreeMap<String, String>();
        int asked = 0;
        for (String name : features()) {
            Class<?> type;
            Method[] methods;
            try {
                type = Class.forName(name, false, getClass().getClassLoader());
                methods = type.getDeclaredMethods();
            } catch (LinkageError | ClassNotFoundException e) {
                continue;
            }
            for (Method method : methods) {
                if (!writes(method)) continue;
                asked++;
                String id = type.getSimpleName() + "." + method.getName();
                if (MEANT.contains(id)) continue;
                for (double unit = 1e6; unit <= 1e9; unit *= 1000) {
                    for (double below : new double[] {.9994, .9996, .99996, .999996, .999999}) {
                        String text = ask(method, unit * below);
                        if (WRONG.matcher(text).find()) wrong.putIfAbsent(id, Math.round(unit * below) + " is " + text);
                    }
                }
            }
        }
        assertTrue(asked > 100, "found only " + asked);
        assertEquals("{}", wrong.toString());
    }

    private static boolean writes(Method method) {
        if (!Modifier.isStatic(method.getModifiers()) || method.isSynthetic() || method.getReturnType() != String.class) return false;
        var types = method.getParameterTypes();
        if (types.length == 0 || types.length > 2 || types[0] != long.class && types[0] != double.class) return false;
        return types.length == 1 || types[1] == boolean.class;
    }

    private static String ask(Method method, double number) {
        var types = method.getParameterTypes();
        Object first = types[0] == long.class ? (Object) Math.round(number) : (Object) number;
        try {
            method.setAccessible(true);
            return String.valueOf(types.length == 1 ? method.invoke(null, first) : method.invoke(null, first, true));
        } catch (InvocationTargetException | IllegalAccessException | LinkageError e) {
            return ""; // not for such a number
        }
    }

    /** The classes of all feature modules, as folders or as jars. */
    private static TreeSet<String> features() throws IOException {
        var names = new TreeSet<String>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            Path path = Path.of(entry);
            if (!path.toString().replace('\\', '/').contains("/features/") || !Files.exists(path)) continue;
            if (Files.isDirectory(path)) {
                names.addAll(under(path));
            } else {
                try (var jar = FileSystems.newFileSystem(path)) {
                    names.addAll(under(jar.getPath("/")));
                }
            }
        }
        return names;
    }

    private static List<String> under(Path root) throws IOException {
        var names = new ArrayList<String>();
        try (var files = Files.walk(root)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                String name = root.relativize(file).toString().replace('\\', '/');
                if (name.endsWith(".class")) names.add(name.substring(0, name.length() - 6).replace('/', '.'));
            }
        }
        return names;
    }
}
