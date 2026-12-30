package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Every {@link MarkStyle} choice of the mod by area, with what a preview needs ({@code marks.tsv}). */
public final class MarkCatalog {
    private static final String FILE = "/skyblockultimate/marks.tsv";

    /** @param modes the island modes that are this area; empty for the things that are everywhere */
    public record Area(String id, String name, List<String> modes, List<Mark> marks) {}

    /**
     * One kind of thing that is marked.
     *
     * @param on the switch of its feature
     * @param picture an item that stands for it in the preview
     * @param tag what its name could say there
     */
    public record Mark(Setting<String> setting, Setting<Boolean> on, String name, String picture, int argb, String tag) {}

    private MarkCatalog() {}

    /** The areas in order. A setting that no module has is left out, and an area without any. */
    public static List<Area> of(List<ModuleDescriptor> modules) {
        Map<String, Mark> known = new HashMap<>();
        for (ModuleDescriptor module : modules) {
            for (FeatureDescriptor feature : module.features()) {
                Setting<Boolean> on = Setting.toggle(feature.id().value() + ".enabled", feature.enabledByDefault());
                for (Setting<?> setting : feature.settings().get()) {
                    if (MarkStyle.is(setting)) known.put(setting.id().value(), new Mark(text(setting), on, "", "", 0, ""));
                }
            }
        }
        var areas = new ArrayList<Area>();
        for (String line : lines()) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] cell = line.split("\t", -1);
            if (line.startsWith("> ")) {
                areas.add(new Area(cell[0].substring(2), cell[1], cell[2].isEmpty() ? List.of() : List.of(cell[2].split(",")),
                        new ArrayList<>()));
                continue;
            }
            Mark mark = known.get(cell[0]);
            if (mark != null) {
                areas.getLast().marks().add(new Mark(mark.setting(), mark.on(), cell[1], cell[2],
                        0xFF000000 | Integer.parseInt(cell[3], 16), cell[4]));
            }
        }
        areas.removeIf(area -> area.marks().isEmpty());
        return areas.stream().map(a -> new Area(a.id(), a.name(), a.modes(), List.copyOf(a.marks()))).toList();
    }

    /** Every setting that the file names, whether it exists or not; for the test that nothing is missing. */
    public static List<String> named() {
        return lines().stream().filter(line -> !line.isBlank() && !line.startsWith("#") && !line.startsWith("> "))
                .map(line -> line.substring(0, line.indexOf('\t'))).distinct().toList();
    }

    @SuppressWarnings("unchecked")
    private static Setting<String> text(Setting<?> choice) {
        return (Setting<String>) choice;
    }

    private static List<String> lines() {
        try (InputStream in = Objects.requireNonNull(MarkCatalog.class.getResourceAsStream(FILE), FILE)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
