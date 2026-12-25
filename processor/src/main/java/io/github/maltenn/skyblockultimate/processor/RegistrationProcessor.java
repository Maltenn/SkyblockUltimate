package io.github.maltenn.skyblockultimate.processor;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.RegisterModule;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.module.ModuleProvider;
import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import javax.tools.Diagnostic;
import javax.tools.FileObject;
import javax.tools.StandardLocation;

/**
 * Generates one {@code GeneratedModule} class per {@link RegisterModule} package, listing its
 * {@link RegisterFeature} classes, plus the {@code META-INF/services} entry that names them.
 * Every mistake is a compile error at the offending class.
 */
@SupportedAnnotationTypes({
    "io.github.maltenn.skyblockultimate.api.feature.RegisterModule",
    "io.github.maltenn.skyblockultimate.api.feature.RegisterFeature"
})
public final class RegistrationProcessor extends AbstractProcessor {
    static final String GENERATED_NAME = "GeneratedModule";

    private boolean generated;

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
        Set<? extends Element> moduleElements = round.getElementsAnnotatedWith(RegisterModule.class);
        Set<? extends Element> featureElements = round.getElementsAnnotatedWith(RegisterFeature.class);
        if (moduleElements.isEmpty() && featureElements.isEmpty()) {
            return false;
        }
        if (generated) {
            for (Element late : featureElements) {
                error(late, "features created by other code generators cannot be registered");
            }
            return true;
        }
        generated = true;

        Map<String, Module> modules = new TreeMap<>();
        Map<String, Element> moduleIds = new HashMap<>();
        for (Element element : moduleElements) {
            RegisterModule info = element.getAnnotation(RegisterModule.class);
            String packageName = ((PackageElement) element).getQualifiedName().toString();
            boolean ok = checkId(element, "module id", info.id());
            for (String dependency : info.dependsOn()) {
                ok &= checkId(element, "dependency", dependency);
            }
            if (moduleIds.putIfAbsent(info.id(), element) != null) {
                error(element, "duplicate module id '" + info.id() + "'");
                ok = false;
            }
            if (ok) {
                modules.put(packageName, new Module(packageName, info, element));
            }
        }

        Map<String, Element> featureIds = new HashMap<>();
        for (Element element : featureElements) {
            RegisterFeature info = element.getAnnotation(RegisterFeature.class);
            TypeElement type = (TypeElement) element;
            Module module = moduleOf(type, modules);
            if (module == null) {
                error(element, "no @RegisterModule on the package of this feature or a parent package");
                continue;
            }
            if (checkFeature(type, info, module, featureIds)) {
                module.features.add(new FeatureEntry(type.getQualifiedName().toString(), info, settingFields(type)));
            }
        }

        List<String> providers = new ArrayList<>();
        for (Module module : modules.values()) {
            module.features.sort(Comparator.comparing(f -> f.info.id()));
            providers.add(write(module));
        }
        writeServices(providers, moduleElements);
        return true;
    }

    private boolean checkFeature(TypeElement type, RegisterFeature info, Module module, Map<String, Element> seen) {
        boolean ok = checkId(type, "feature id", info.id());
        if (ok && !info.id().startsWith(module.info.id() + ".")) {
            ok = error(type, "feature id '" + info.id() + "' must start with its module id '"
                    + module.info.id() + ".'");
        }
        if (seen.putIfAbsent(info.id(), type) != null) {
            ok = error(type, "duplicate feature id '" + info.id() + "'");
        }
        TypeMirror featureType = processingEnv.getElementUtils().getTypeElement(Feature.class.getName()).asType();
        if (!processingEnv.getTypeUtils().isAssignable(type.asType(), featureType)) {
            ok = error(type, "a @RegisterFeature class must implement Feature");
        }
        Set<Modifier> modifiers = type.getModifiers();
        if (type.getKind() != ElementKind.CLASS || modifiers.contains(Modifier.ABSTRACT)
                || !modifiers.contains(Modifier.PUBLIC)
                || (type.getNestingKind().isNested() && !modifiers.contains(Modifier.STATIC))) {
            ok = error(type, "a @RegisterFeature class must be a public, non-abstract class "
                    + "(static if nested)");
        }
        boolean constructor = type.getEnclosedElements().stream()
                .filter(e -> e.getKind() == ElementKind.CONSTRUCTOR)
                .map(e -> (ExecutableElement) e)
                .anyMatch(c -> c.getParameters().isEmpty() && c.getModifiers().contains(Modifier.PUBLIC));
        if (!constructor) {
            ok = error(type, "a @RegisterFeature class needs a public constructor without parameters");
        }
        if (info.rating() == RulesRating.GREY && info.enabledByDefault()) {
            ok = error(type, "a GREY feature must set enabledByDefault = false");
        }
        if (info.ownOnly() && info.islands().length == 0) {
            ok = error(type, "ownOnly needs islands");
        }
        for (String island : info.islands()) {
            if (island.isBlank()) {
                ok = error(type, "island ids must not be blank");
            }
        }
        return ok;
    }

    /** The feature's {@code public static final Setting} fields, in source order. */
    private List<String> settingFields(TypeElement type) {
        TypeMirror setting = processingEnv.getTypeUtils().erasure(processingEnv.getElementUtils()
                .getTypeElement("io.github.maltenn.skyblockultimate.api.setting.Setting").asType());
        List<String> out = new ArrayList<>();
        for (Element e : type.getEnclosedElements()) {
            if (e.getKind() == ElementKind.FIELD && e.getModifiers().containsAll(Set.of(Modifier.PUBLIC, Modifier.STATIC,
                    Modifier.FINAL)) && processingEnv.getTypeUtils().isSameType(
                    processingEnv.getTypeUtils().erasure(e.asType()), setting)) {
                out.add(e.getSimpleName().toString());
            }
        }
        return out;
    }

    private static Module moduleOf(TypeElement type, Map<String, Module> modules) {
        Element enclosing = type;
        while (enclosing != null && !(enclosing instanceof PackageElement)) {
            enclosing = enclosing.getEnclosingElement();
        }
        String name = enclosing == null ? "" : ((PackageElement) enclosing).getQualifiedName().toString();
        while (true) {
            Module module = modules.get(name);
            if (module != null) {
                return module;
            }
            int dot = name.lastIndexOf('.');
            if (dot < 0) {
                return null;
            }
            name = name.substring(0, dot);
        }
    }

    private String write(Module module) {
        String qualified = module.packageName + "." + GENERATED_NAME;
        StringBuilder out = new StringBuilder();
        out.append("package ").append(module.packageName).append(";\n\n");
        out.append("/** Generated from @RegisterModule and @RegisterFeature. Do not edit. */\n");
        out.append("public final class ").append(GENERATED_NAME)
                .append(" implements ").append(ModuleProvider.class.getName()).append(" {\n");
        out.append("    @Override\n    public java.util.List<").append(API).append("module.ModuleDescriptor> modules() {\n");
        out.append("        return java.util.List.of(new ").append(API).append("module.ModuleDescriptor(\n");
        out.append("                ").append(id(module.info.id())).append(",\n");
        out.append("                java.util.Set.of(").append(Arrays.stream(module.info.dependsOn())
                .sorted().map(RegistrationProcessor::id).collect(Collectors.joining(", "))).append("),\n");
        out.append("                java.util.List.of(");
        String separator = "\n";
        int number = 0;
        for (FeatureEntry feature : module.features) {
            out.append(separator).append("                        new ").append(API)
                    .append("feature.FeatureDescriptor(").append(id(feature.info.id())).append(", ")
                    .append(scope(feature.info)).append(", ")
                    .append(API).append("feature.RulesRating.").append(feature.info.rating().name()).append(", ")
                    .append(feature.info.enabledByDefault()).append(", ")
                    .append("new New(").append(number).append("), new Settings(").append(number++).append("))");
            separator = ",\n";
        }
        out.append(")));\n    }\n");
        // One class for all features and not two lambdas each: the JVM makes a class of about 2 KB for every lambda.
        // A feature class is loaded only when its case runs.
        supplier(out, "New", API + "feature.Feature", module.features.stream()
                .map(f -> "new " + f.className + "()").toList());
        supplier(out, "Settings", "java.util.List<" + API + "setting.Setting<?>>", module.features.stream()
                .map(f -> "java.util.List.<" + API + "setting.Setting<?>>of(" + f.settings.stream()
                        .map(setting -> f.className + "." + setting).collect(Collectors.joining(", ")) + ")").toList());
        out.append("}\n");
        try (Writer writer = processingEnv.getFiler().createSourceFile(qualified, module.element).openWriter()) {
            writer.write(out.toString());
        } catch (IOException e) {
            error(module.element, "could not write " + qualified + ": " + e.getMessage());
        }
        return qualified;
    }

    private static void supplier(StringBuilder out, String name, String type, List<String> answers) {
        out.append("\n    private static final class ").append(name).append(" implements java.util.function.Supplier<")
                .append(type).append("> {\n        private final int feature;\n\n        ").append(name)
                .append("(int feature) {\n            this.feature = feature;\n        }\n\n        @Override\n        public ")
                .append(type).append(" get() {\n            switch (feature) {\n");
        for (int i = 0; i < answers.size(); i++) {
            out.append("                case ").append(i).append(": return ").append(answers.get(i)).append(";\n");
        }
        out.append("                default: throw new IllegalStateException();\n            }\n        }\n    }\n");
    }

    private static final String API = "io.github.maltenn.skyblockultimate.api.";

    private static String id(String value) {
        return API + "Id.of(" + literal(value) + ")";
    }

    private static String scope(RegisterFeature info) {
        String scope = API + "feature.Scope.";
        if (info.islands().length > 0) {
            return scope + (info.ownOnly() ? "own(" : "islands(") + Arrays.stream(info.islands())
                    .map(RegistrationProcessor::literal).collect(Collectors.joining(", ")) + ")";
        }
        return scope + switch (info.where()) {
            case ALWAYS -> "always()";
            case HYPIXEL -> "hypixel()";
            case SKYBLOCK -> "skyblock()";
        };
    }

    private static String literal(String value) {
        return '"' + value.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
    }

    private void writeServices(List<String> providers, Set<? extends Element> origins) {
        if (providers.isEmpty()) {
            return;
        }
        try {
            FileObject file = processingEnv.getFiler().createResource(StandardLocation.CLASS_OUTPUT, "",
                    "META-INF/services/" + ModuleProvider.class.getName(), origins.toArray(Element[]::new));
            try (Writer writer = file.openWriter()) {
                writer.write(String.join("\n", providers) + "\n");
            }
        } catch (IOException e) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR,
                    "could not write the module service file: " + e.getMessage());
        }
    }

    private boolean checkId(Element element, String what, String value) {
        try {
            Id.of(value);
            return true;
        } catch (IllegalArgumentException e) {
            return error(element, "invalid " + what + " '" + value
                    + "': use lower-case words of a-z, 0-9 and _ separated by dots");
        }
    }

    /** Reports a compile error and returns false, so it can be assigned to an "ok" flag. */
    private boolean error(Element element, String message) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, message, element);
        return false;
    }

    private static final class Module {
        final String packageName;
        final RegisterModule info;
        final Element element;
        final List<FeatureEntry> features = new ArrayList<>();

        Module(String packageName, RegisterModule info, Element element) {
            this.packageName = packageName;
            this.info = info;
            this.element = element;
        }
    }

    private record FeatureEntry(String className, RegisterFeature info, List<String> settings) {
    }
}
