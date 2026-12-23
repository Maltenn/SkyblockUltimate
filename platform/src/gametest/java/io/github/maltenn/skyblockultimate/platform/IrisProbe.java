package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * What Iris is doing, through its public API ({@code net.irisshaders.iris.api.v0}) by reflection, so the build needs no
 * Iris. A shadow callback, which Iris calls once in each shadow pass before the entities, counts the passes and can make
 * Smart skip wrong on purpose. Only names, counts and errors for the report are read from Iris's own classes.
 */
final class IrisProbe {
    /** Smart skip rules made to run while the shadows are drawn, as if they did not know about them. */
    enum Fault { NONE, FACES, BLOCKS }

    private static final String API = "net.irisshaders.iris.api.v0.";
    private static IrisProbe installed;

    static volatile Fault fault = Fault.NONE;

    private final Object api;
    private final Class<?> type;
    private volatile long passes;
    private volatile String faultFailed = "";

    private IrisProbe(Class<?> type) throws ReflectiveOperationException {
        this.type = type;
        api = type.getMethod("getInstance").invoke(null);
        Class<?> callback = Class.forName(API + "IrisShadowRenderCallback");
        Object ours = Proxy.newProxyInstance(callback.getClassLoader(), new Class<?>[] {callback},
                (self, method, arguments) -> switch (method.getName()) {
                    case "hashCode" -> System.identityHashCode(self);
                    case "equals" -> self == arguments[0];
                    case "toString" -> "Skyblock Ultimate game test";
                    default -> {
                        inShadowPass();
                        yield null;
                    }
                });
        type.getMethod("registerShadowRenderCallback", callback).invoke(api, ours);
    }

    /** True when {@code -PsbuShaderPack} asked for a shader pack, in any kind of run. */
    static boolean wanted() {
        return System.getProperty("sbu.gametest.shaderpack") != null;
    }

    /** Empty without Iris, or when its API is not the one we know. */
    static Optional<IrisProbe> install() {
        if (installed == null && FabricLoader.getInstance().isModLoaded("iris")) {
            try {
                installed = new IrisProbe(Class.forName(API + "IrisApi"));
            } catch (ReflectiveOperationException | LinkageError e) {
                org.slf4j.LoggerFactory.getLogger("sbu-gametest").error("Iris's API could not be used", e);
            }
        }
        return Optional.ofNullable(installed);
    }

    private void inShadowPass() {
        passes++;
        if (fault == Fault.NONE) return;
        try {
            if (fault == Fault.FACES) {
                set("levelFaces", true);
            } else {
                set("view", Minecraft.getInstance().gameRenderer.mainCamera().getCullFrustum());
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            faultFailed = e.toString();
        }
    }

    /** Ends a fault. Smart skip itself also clears both fields in its next frame. */
    void healthy() {
        fault = Fault.NONE;
        try {
            set("levelFaces", false);
            set("view", null);
        } catch (ReflectiveOperationException e) {
            faultFailed = e.toString();
        }
    }

    String faultFailed() {
        return faultFailed;
    }

    private static void set(String name, Object value) throws ReflectiveOperationException {
        Field field = UnseenWork.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }

    /** Shadow passes drawn since the game started. */
    long passes() {
        return passes;
    }

    boolean packInUse() {
        return ask("isShaderPackInUse") instanceof Boolean used && used;
    }

    /** On the client thread. Iris loads the pack again, or goes back to the game's own drawing. */
    void shaders(boolean on) {
        try {
            Object config = type.getMethod("getConfig").invoke(api);
            Class.forName(API + "IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(config, on);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Iris did not switch its shaders", e);
        }
    }

    private Object ask(String question) {
        try {
            return type.getMethod(question).invoke(api);
        } catch (ReflectiveOperationException e) {
            return "unknown (" + e + ")";
        }
    }

    /** Versions, pack, graphics backend and whether Iris had to give up on anything. */
    String summary() {
        return "Iris " + version("iris") + ", Sodium " + version("sodium") + ", "
                + (Boolean.TRUE.equals(internal("pipeline.GraphicsBackend", "isOpenGL")) ? "OpenGL" : "Vulkan or unknown")
                + ", pack " + internal("Iris", "getCurrentPackName") + ", in use " + ask("isShaderPackInUse")
                + ", sun path turned " + ask("getSunPathRotation") + ", fell back " + internal("Iris", "isFallback")
                + ", error " + internal("Iris", "getStoredError") + ", shadow passes " + passes;
    }

    private static String version(String mod) {
        return FabricLoader.getInstance().getModContainer(mod)
                .map(found -> found.getMetadata().getVersion().getFriendlyString()).orElse("missing");
    }

    private static Object internal(String name, String question) {
        try {
            Method method = Class.forName("net.irisshaders.iris." + name).getMethod(question);
            return method.invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return "unknown";
        }
    }

    /** Entities and block entities in the last shadow pass, or -1 where Iris does not say. */
    int[] inShadows() {
        try {
            Object manager = internal("Iris", "getPipelineManager");
            Object pipeline = manager.getClass().getMethod("getPipelineNullable").invoke(manager);
            Object shadows = field(pipeline, "shadowRenderer");
            return new int[] {(int) field(shadows, "renderedShadowEntities"),
                    (int) field(shadows, "renderedShadowBlockEntities")};
        } catch (ReflectiveOperationException | RuntimeException e) {
            return new int[] {-1, -1};
        }
    }

    private static Object field(Object of, String name) throws ReflectiveOperationException {
        Field field = of.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(of);
    }

    /** Warnings and errors of the log so far that name Iris, a shader or a pipeline, each once. */
    static List<String> warnings() {
        Set<String> found = new LinkedHashSet<>();
        try {
            String log = new String(Files.readAllBytes(FabricLoader.getInstance().getGameDir().resolve("logs/latest.log")),
                    StandardCharsets.UTF_8);
            for (String line : log.split("\\R")) {
                String small = line.toLowerCase(Locale.ROOT);
                if ((line.contains("/WARN]") || line.contains("/ERROR]"))
                        && (small.contains("iris") || small.contains("shader") || small.contains("pipeline"))) {
                    found.add(line.substring(line.indexOf('/') + 1));
                }
            }
        } catch (IOException e) {
            found.add("the log could not be read: " + e);
        }
        return found.stream().limit(80).toList();
    }
}
