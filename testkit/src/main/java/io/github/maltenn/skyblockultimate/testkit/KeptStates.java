package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.io.IOException;
import java.lang.ref.Reference;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.WildcardType;
import java.net.JarURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Looks for features that a warp should have ended and that something still holds (docs/testing.md). While no
 * feature runs, it follows the fields of every static field of the mod, lambdas and inner classes included:
 *
 * <ul>
 * <li>nothing may reach a {@link Feature} or a {@link FeatureContext};
 * <li>what is kept per game ({@link AcrossWarps}, or a map with {@link Values} as its key) may not reach a service
 * either, except through a bare {@link Subscription}, which has to know where it is registered.
 * </ul>
 *
 * <p>It reads the objects as they are and never asks the garbage collector, so the answer is the same every time.
 */
final class KeptStates {
    private static final String ROOT = "io/github/maltenn/skyblockultimate";
    /** Hold nothing of ours, whatever is in them. */
    private static final Set<Class<?>> PLAIN_JDK = Set.of(String.class, Boolean.class, Character.class, Byte.class,
            Short.class, Integer.class, Long.class, Float.class, Double.class, Class.class, UUID.class, BitSet.class,
            Pattern.class, Matcher.class, OptionalInt.class, OptionalLong.class, OptionalDouble.class,
            AtomicBoolean.class, AtomicInteger.class, AtomicLong.class);
    /** Declared once, for as long as the game runs. */
    private static final Set<Class<?>> PLAIN_OURS = Set.of(Id.class, Setting.class, ValueKey.class, TextPattern.class);
    private static final Map<Class<?>, Boolean> PLAIN = new HashMap<>();
    private static final Map<Class<?>, List<Field>> FIELDS = new HashMap<>();
    private static final Map<Class<?>, List<Field>> STATICS = new HashMap<>();
    private static List<Class<?>> classes;

    private final Values values;
    private final Set<Object> services = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Class<?>> serviceTypes = new HashSet<>();
    private final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Object> seenStrict = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Deque<Step> open = new ArrayDeque<>();

    /** @param strict whether a service is a mistake here too */
    private record Step(Step from, String by, Object value, boolean strict) {}

    private KeptStates(ReplayHarness game) {
        var kernel = game.kernel();
        values = game.session().values();
        services.addAll(kernel.services().all());
        services.addAll(List.of(game, kernel, kernel.events(), kernel.scheduler(), kernel.features(), game.session(),
                game.services(), values));
        services.forEach(service -> serviceTypes.add(service.getClass()));
    }

    /** Call while no feature runs. */
    static synchronized void check(ReplayHarness game) {
        var walk = new KeptStates(game);
        List<String> held = new ArrayList<>();
        // Its list of all kept states comes last, so that a mistake is named after the class that keeps it.
        var types = new ArrayList<>(looked(game));
        if (types.remove(AcrossWarps.class)) types.add(AcrossWarps.class);
        for (Class<?> type : types) {
            for (Field root : STATICS.computeIfAbsent(type, KeptStates::statics)) {
                walk.follow(root).ifPresent(held::add);
            }
        }
        if (!held.isEmpty()) {
            throw new AssertionError("Held after a warp (docs/testing.md, \"Kept too much\"): " + held);
        }
    }

    /** Every class of the mod on the class path, and the test classes that hand in a feature of their own. */
    static synchronized Collection<Class<?>> looked(ReplayHarness game) {
        if (classes == null) {
            classes = load();
        }
        Set<Class<?>> all = new LinkedHashSet<>(classes);
        for (var module : game.kernel().modules()) {
            for (var feature : module.features()) {
                all.add(feature.factory().getClass().getNestHost());
            }
        }
        return all;
    }

    private Optional<String> follow(Field root) {
        open.clear();
        push(null, root.getDeclaringClass().getSimpleName() + "." + root.getName(), read(root, null), false);
        while (!open.isEmpty()) {
            Step step = open.poll();
            Object value = step.value;
            if (value instanceof FeatureContext || value instanceof Feature) {
                return Optional.of(path(step));
            }
            if (value instanceof InstantSource || value instanceof Reference<?>) {
                continue;
            }
            if (services.contains(value)) {
                if (step.strict) {
                    return Optional.of(path(step));
                }
                continue;
            }
            if (serviceTypes.contains(value.getClass())) {
                continue; // of the game of another test, whose features may still run
            }
            if (seenStrict.contains(value) || !(step.strict ? seenStrict : seen).add(value)) {
                continue;
            }
            expand(step, step.strict && !bare(value));
        }
        return Optional.empty();
    }

    /** A handle or publisher is more than a subscription: a new session needs a new one. */
    private static boolean bare(Object value) {
        return Arrays.asList(value.getClass().getInterfaces()).contains(Subscription.class);
    }

    private void expand(Step step, boolean strict) {
        Object value = step.value;
        if (value instanceof AcrossWarps<?> kept) {
            for (Field field : fields(AcrossWarps.class)) {
                if (read(field, kept) instanceof Map<?, ?> games) {
                    // Another test's game is that test's business.
                    push(step, "kept", games.get(values), true);
                }
            }
            return;
        }
        if (value instanceof Object[] array) {
            for (Object one : array) {
                push(step, "[]", one, strict);
            }
            return;
        }
        Class<?> own = value.getClass();
        while (!jdk(own)) {
            for (Field field : fields(own)) {
                push(step, field.getName(), read(field, value), strict);
            }
            own = own.getSuperclass();
        }
        // The JDK's own containers. A map of ours is followed through its fields.
        if (Modifier.isAbstract(own.getModifiers()) || own == Object.class) {
            return;
        }
        switch (value) {
            case Map<?, ?> map -> {
                boolean weak = map instanceof WeakHashMap<?, ?>;
                map.forEach((key, held) -> {
                    if (key instanceof Values) {
                        push(step, "kept", key == values ? held : null, true);
                    } else {
                        if (!weak) {
                            push(step, "key", key, strict);
                        }
                        push(step, "[" + (key != null && plain(key) ? key : "") + "]", held, strict || weak);
                    }
                });
            }
            case Collection<?> many -> many.forEach(one -> push(step, "[]", one, strict));
            case Optional<?> maybe -> push(step, "value", maybe.orElse(null), strict);
            case AtomicReference<?> reference -> push(step, "value", reference.get(), strict);
            case Map.Entry<?, ?> entry -> push(step, "value", entry.getValue(), strict);
            default -> { }
        }
    }

    private void push(Step from, String by, Object value, boolean strict) {
        if (value != null && !plain(value)) {
            open.add(new Step(from, by, value, strict));
        }
    }

    private static String path(Step end) {
        Deque<String> names = new ArrayDeque<>();
        for (Step step = end; step != null; step = step.from) {
            names.push(step.by);
        }
        String type = end.value.getClass().getName();
        type = type.substring(type.lastIndexOf('.', type.contains("/") ? type.indexOf('/') : type.length()) + 1);
        return String.join(" > ", names) + " is " + type;
    }

    private static boolean plain(Object value) {
        return plain(value.getClass());
    }

    private static boolean plain(Class<?> type) {
        Boolean known = PLAIN.get(type);
        if (known == null) {
            known = declared(type);
            PLAIN.put(type, known);
        }
        return known;
    }

    private static boolean declared(Type type) {
        Set<Class<?>> assumed = new HashSet<>();
        boolean plain = plain(type, assumed);
        if (plain) {
            assumed.forEach(one -> PLAIN.put(one, true));
        }
        return plain;
    }

    /**
     * Whether the declared types alone rule out a feature or a service. That leaves out most of what is kept, which is
     * what makes the walk quick.
     *
     * @param assumed the types being looked at, for those that hold one another
     */
    private static boolean plain(Type type, Set<Class<?>> assumed) {
        return switch (type) {
            case Class<?> c -> plainClass(c, assumed);
            case GenericArrayType array -> plain(array.getGenericComponentType(), assumed);
            case WildcardType wild -> Stream.of(wild.getUpperBounds()).allMatch(bound -> plain(bound, assumed));
            case ParameterizedType generic -> {
                Class<?> raw = (Class<?>) generic.getRawType();
                yield PLAIN_OURS.contains(raw) || PLAIN_JDK.contains(raw) || (raw == AcrossWarps.class || jdk(raw) && (Collection.class.isAssignableFrom(raw)
                        || Map.class.isAssignableFrom(raw) || raw == Optional.class || raw == AtomicReference.class
                        || raw == Map.Entry.class))
                        && Stream.of(generic.getActualTypeArguments()).allMatch(one -> plain(one, assumed));
            }
            default -> false;
        };
    }

    private static boolean plainClass(Class<?> type, Set<Class<?>> assumed) {
        if (type.isArray()) {
            return plainClass(type.getComponentType(), assumed);
        }
        if (type.isPrimitive() || PLAIN_JDK.contains(type) || PLAIN_OURS.contains(type) || assumed.contains(type)) {
            return true;
        }
        if (jdk(type)) {
            return type.getPackageName().equals("java.time") && !type.isInterface() && type != java.time.Clock.class;
        }
        Boolean known = PLAIN.get(type);
        if (known != null) {
            return known;
        }
        boolean constant = type.isEnum() || type.getSuperclass() != null && type.getSuperclass().isEnum();
        if (type.isInterface() || type.isHidden() || !constant && (!Modifier.isFinal(type.getModifiers())
                || type.getSuperclass() != Object.class && type.getSuperclass() != Record.class)) {
            return false;
        }
        assumed.add(type);
        try {
            for (Field field : type.getDeclaredFields()) {
                // What a constant was made with was there before any feature.
                if (!Modifier.isStatic(field.getModifiers()) && !(constant && Modifier.isFinal(field.getModifiers()))
                        && !plain(field.getGenericType(), assumed)) {
                    PLAIN.put(type, false);
                    return false;
                }
            }
            return true;
        } catch (LinkageError missing) {
            return false;
        }
    }

    private static boolean jdk(Class<?> type) {
        return type.getModule().isNamed();
    }

    /** The fields of an object that can lead somewhere. */
    private static List<Field> fields(Class<?> type) {
        return FIELDS.computeIfAbsent(type, one -> select(one, false));
    }

    private static List<Field> statics(Class<?> type) {
        return select(type, true);
    }

    private static List<Field> select(Class<?> type, boolean statics) {
        List<Field> found = new ArrayList<>();
        try {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) == statics && !field.isEnumConstant()
                        && !field.getType().isPrimitive() && !declared(field.getGenericType())) {
                    field.setAccessible(true);
                    found.add(field);
                }
            }
        } catch (LinkageError missing) {
            return List.of(); // built against a library that only the game has
        }
        return List.copyOf(found);
    }

    private static Object read(Field field, Object owner) {
        try {
            return field.get(owner);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("cannot read " + field, e);
        } catch (LinkageError missing) {
            return null;
        }
    }

    private static List<Class<?>> load() {
        ClassLoader loader = KeptStates.class.getClassLoader();
        Set<String> names = new LinkedHashSet<>();
        try {
            for (URL place : Collections.list(loader.getResources(ROOT))) {
                if (place.openConnection() instanceof JarURLConnection jar) {
                    try (JarFile file = new JarFile(Path.of(jar.getJarFileURL().toURI()).toFile())) {
                        file.stream().map(entry -> entry.getName()).filter(name -> name.startsWith(ROOT))
                                .forEach(names::add);
                    }
                } else if (!place.getPath().contains("/java/test/")) {
                    Path folder = Path.of(URI.create(place.toString()));
                    try (Stream<Path> files = Files.walk(folder)) {
                        files.map(file -> ROOT + "/" + folder.relativize(file).toString().replace('\\', '/'))
                                .forEach(names::add);
                    }
                }
            }
        } catch (IOException | URISyntaxException e) {
            throw new IllegalStateException("cannot list the classes of the mod", e);
        }
        List<Class<?>> found = new ArrayList<>();
        for (String name : names) {
            if (!name.endsWith(".class") || name.endsWith("-info.class") || name.startsWith(ROOT + "/testkit/")
                    || name.startsWith(ROOT + "/bench/")) {
                continue;
            }
            try {
                found.add(Class.forName(name.substring(0, name.length() - 6).replace('/', '.'), false, loader));
            } catch (ClassNotFoundException | LinkageError missing) {
                // Built against a library that only the game has.
            }
        }
        if (found.isEmpty()) {
            throw new IllegalStateException("found no class of the mod");
        }
        return List.copyOf(found);
    }
}
