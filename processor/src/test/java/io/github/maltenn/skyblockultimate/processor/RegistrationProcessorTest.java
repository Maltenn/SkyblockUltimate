package io.github.maltenn.skyblockultimate.processor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleProvider;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RegistrationProcessorTest {
    private static final String API = "io.github.maltenn.skyblockultimate.api.feature.";
    private static final String MODULE = "@" + API + "RegisterModule(id = \"garden\", dependsOn = {\"prices\"})\n"
            + "package demo.garden;\n";

    @TempDir
    Path out;

    private List<String> errors;

    private boolean compile(String... namesAndSources) {
        List<JavaFileObject> files = new ArrayList<>();
        for (int i = 0; i < namesAndSources.length; i += 2) {
            String source = namesAndSources[i + 1];
            files.add(new SimpleJavaFileObject(
                    URI.create("string:///" + namesAndSources[i].replace('.', '/') + ".java"),
                    JavaFileObject.Kind.SOURCE) {
                @Override
                public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                    return source;
                }
            });
        }
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        JavaCompiler.CompilationTask task = compiler.getTask(null, null, diagnostics,
                List.of("-d", out.toString(), "-classpath", System.getProperty("java.class.path"),
                        "-Xlint:all", "-Xlint:-processing", "-Werror"),
                null, files);
        task.setProcessors(List.of(new RegistrationProcessor()));
        boolean ok = task.call();
        errors = diagnostics.getDiagnostics().stream()
                .filter(d -> d.getKind() == Diagnostic.Kind.ERROR || d.getKind() == Diagnostic.Kind.WARNING)
                .map(d -> d.getMessage(null))
                .toList();
        return ok;
    }

    private static String feature(String annotationArgs, String declaration) {
        return "package demo.garden.timer;\n"
                + "@" + API + "RegisterFeature(" + annotationArgs + ")\n"
                + declaration + " {\n"
                + "    public static int created;\n"
                + "    public Timer() { created++; }\n"
                + "    public void activate(" + API + "FeatureContext context) { }\n"
                + "}\n";
    }

    @Test
    void generatesAProviderThatLoadsFeatureClassesLazily() throws Exception {
        boolean ok = compile(
                "demo.garden.package-info", MODULE,
                "demo.garden.timer.Timer", feature("id = \"garden.timer\", islands = {\"garden\"}",
                        "public final class Timer implements " + API + "Feature"),
                "demo.garden.Radar", "package demo.garden;\n"
                        + "@" + API + "RegisterFeature(id = \"garden.radar\", where = " + API
                        + "RegisterFeature.Where.ALWAYS, rating = " + API + "RulesRating.GREY, enabledByDefault = false)\n"
                        + "public final class Radar implements " + API + "Feature {\n"
                        + "    public void activate(" + API + "FeatureContext context) { }\n}\n");
        assertTrue(ok, () -> errors.toString());
        assertEquals(List.of(), errors);
        assertEquals("demo.garden.GeneratedModule\n", Files.readString(
                out.resolve("META-INF/services/" + ModuleProvider.class.getName())));

        try (URLClassLoader loader = new URLClassLoader(new URL[] {out.toUri().toURL()}, getClass().getClassLoader())) {
            ModuleProvider provider = (ModuleProvider) loader.loadClass("demo.garden.GeneratedModule")
                    .getDeclaredConstructor().newInstance();
            ModuleDescriptor module = provider.modules().getFirst();
            assertEquals(Id.of("garden"), module.id());
            assertEquals(Set.of(Id.of("prices")), module.dependsOn());
            assertEquals(List.of("garden.radar", "garden.timer"),
                    module.features().stream().map(f -> f.id().value()).toList());

            FeatureDescriptor radar = module.features().get(0);
            assertEquals(RulesRating.GREY, radar.rating());
            assertFalse(radar.enabledByDefault());
            assertTrue(radar.scope().matches(GameContext.NOWHERE));

            FeatureDescriptor timer = module.features().get(1);
            assertTrue(timer.scope().matches(GameContext.skyblock("garden")));
            assertFalse(timer.scope().matches(GameContext.skyblock("hub")));
            Class<?> timerClass = loader.loadClass("demo.garden.timer.Timer");
            assertEquals(0, timerClass.getField("created").getInt(null));
            timer.factory().get();
            assertEquals(1, timerClass.getField("created").getInt(null));
        }
    }

    private void assertRejected(String expectedMessagePart, String... namesAndSources) {
        assertFalse(compile(namesAndSources), "expected a compile error");
        assertTrue(errors.stream().anyMatch(e -> e.contains(expectedMessagePart)), () -> errors.toString());
    }

    @Test
    void mistakesAreCompileErrors() throws IOException {
        String good = "public final class Timer implements " + API + "Feature";
        assertRejected("no @RegisterModule",
                "demo.garden.timer.Timer", feature("id = \"garden.timer\"", good));
        assertRejected("must start with its module id",
                "demo.garden.package-info", MODULE,
                "demo.garden.timer.Timer", feature("id = \"mining.timer\"", good));
        assertRejected("invalid feature id",
                "demo.garden.package-info", MODULE,
                "demo.garden.timer.Timer", feature("id = \"garden.Timer\"", good));
        assertRejected("must implement Feature",
                "demo.garden.package-info", MODULE,
                "demo.garden.timer.Timer", feature("id = \"garden.timer\"", "public final class Timer"));
        assertRejected("public, non-abstract",
                "demo.garden.package-info", MODULE,
                "demo.garden.timer.Timer", feature("id = \"garden.timer\"",
                        "public abstract class Timer implements " + API + "Feature"));
        assertRejected("GREY feature",
                "demo.garden.package-info", MODULE,
                "demo.garden.timer.Timer", feature("id = \"garden.timer\", rating = " + API + "RulesRating.GREY", good));
        assertRejected("duplicate feature id",
                "demo.garden.package-info", MODULE,
                "demo.garden.timer.Timer", feature("id = \"garden.timer\"", good),
                "demo.garden.Other", "package demo.garden;\n@" + API + "RegisterFeature(id = \"garden.timer\")\n"
                        + "public final class Other implements " + API + "Feature {\n"
                        + "    public void activate(" + API + "FeatureContext context) { }\n}\n");
        assertRejected("public constructor without parameters",
                "demo.garden.package-info", MODULE,
                "demo.garden.Other", "package demo.garden;\n@" + API + "RegisterFeature(id = \"garden.other\")\n"
                        + "public final class Other implements " + API + "Feature {\n"
                        + "    public Other(int x) { }\n"
                        + "    public void activate(" + API + "FeatureContext context) { }\n}\n");
    }

    @Test
    void ownOnlyRestsOnAVisitAndNeedsAnIsland() throws Exception {
        String good = "public final class Timer implements " + API + "Feature";
        assertTrue(compile("demo.garden.package-info", MODULE, "demo.garden.timer.Timer",
                feature("id = \"garden.timer\", islands = {\"garden\"}, ownOnly = true", good)), () -> errors.toString());
        try (URLClassLoader loader = new URLClassLoader(new URL[] {out.toUri().toURL()}, getClass().getClassLoader())) {
            var provider = (ModuleProvider) loader.loadClass("demo.garden.GeneratedModule")
                    .getDeclaredConstructor().newInstance();
            var scope = provider.modules().getFirst().features().getFirst().scope();
            assertTrue(scope.matches(GameContext.skyblock("garden")));
            assertFalse(scope.matches(GameContext.skyblock("garden").visiting(true)));
        }
        assertRejected("ownOnly needs islands", "demo.garden.package-info", MODULE,
                "demo.garden.timer.Timer", feature("id = \"garden.timer\", ownOnly = true", good));
    }
}
