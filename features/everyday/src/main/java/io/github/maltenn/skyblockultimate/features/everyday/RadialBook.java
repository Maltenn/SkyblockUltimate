package io.github.maltenn.skyblockultimate.features.everyday;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.Strictness;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

final class RadialBook {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private static final String PREFIX = "sbu-radial1:";
    final List<Entry> entries = new ArrayList<>();
    final List<String> problems = new ArrayList<>();

    record Entry(String id, String label, String icon, String command, List<String> islands, List<String> hide) {
        Entry {
            command = new MenuButton(id, label, icon, command, State.NORMAL, false).command();
            islands = normalize(islands);
            hide = normalize(hide);
        }

        private static List<String> normalize(List<String> names) {
            return names == null ? List.of() : names.stream().map(Islands::id).distinct().toList();
        }

        private boolean current(String island) {
            String cmd = command.toLowerCase(Locale.ROOT);
            String target = switch (cmd) {
                case "is", "island", "warp home", "warp island" -> "private_island";
                case "hub", "garden" -> cmd;
                default -> cmd.startsWith("warp ") ? cmd.substring(5).strip() : "";
            };
            return !target.isEmpty() && Islands.id(target).equals(island);
        }
    }

    RadialBook(String saved) {
        if (saved.isBlank()) {
            entries.add(new Entry("island", "Island", "minecraft:grass_block", "is", null, List.of("private_island")));
            add("hub", "Hub", "HUB_PORTAL|minecraft:compass", "hub");
            add("garden", "Garden", "minecraft:sunflower", "warp garden");
            add("storage", "Storage", "minecraft:chest", "storage");
            add("pets", "Pets", "minecraft:bone", "pets");
            add("wardrobe", "Wardrobe", "minecraft:leather_chestplate", "wardrobe");
            add("sacks", "Sacks", "MENU_SACKS", "sacks");
            add("bz", "Bazaar", "minecraft:emerald", "bz");
        } else {
            try {
                parse(saved, ignored -> Optional.empty());
            } catch (IllegalArgumentException bad) {
                problems.add("The saved wheel cannot be read. Start again with /sbu radial reset");
            }
        }
    }

    private void add(String id, String label, String icon, String command) {
        entries.add(new Entry(id, label, icon, command, null, null));
    }

    void append(Entry entry) {
        if (entries.size() >= 8) throw new IllegalArgumentException("The wheel is full: 8 shortcuts. Remove one first");
        for (var other : entries) {
            if (other.id.equals(entry.id)) throw new IllegalArgumentException("There is already a shortcut called \"" + entry.id + "\"");
        }
        entries.add(entry);
    }

    private void parse(String json, Function<String, Optional<String>> risk) {
        JsonArray array;
        try {
            array = JSON.fromJson(json, JsonArray.class);
            if (array == null) throw new IllegalArgumentException();
        } catch (RuntimeException bad) {
            throw new IllegalArgumentException("Invalid wheel JSON", bad);
        }
        int index = 0;
        for (var item : array) {
            String name = "#" + ++index;
            try {
                var obj = item.getAsJsonObject();
                for (String field : List.of("id", "label", "icon", "command")) {
                    if (!obj.getAsJsonPrimitive(field).isString()) throw new IllegalArgumentException();
                    if (field.equals("id") && obj.get(field).getAsString().matches("[a-z0-9_]{1,64}"))
                        name = obj.get(field).getAsString();
                }
                for (String field : List.of("islands", "hide")) {
                    if (obj.has(field)) for (var value : obj.getAsJsonArray(field)) {
                        if (!value.getAsJsonPrimitive().isString()) throw new IllegalArgumentException();
                    }
                }
                var entry = JSON.fromJson(item, Entry.class);
                var reason = risk.apply(entry.command);
                if (reason.isPresent()) problems.add("Skipped " + name + " (" + reason.get() + ")");
                else append(entry);
            } catch (RuntimeException bad) {
                problems.add("Skipped " + name + (entries.size() == 8 ? " (the wheel holds 8)" : " (cannot be read, or there twice)"));
            }
        }
    }

    List<MenuButton> slices(String mode) {
        String island = Islands.id(mode);
        var result = new ArrayList<MenuButton>();
        for (var entry : entries) {
            if (!entry.islands.isEmpty() && !entry.islands.contains(island) || entry.hide.contains(island)) continue;
            result.add(new MenuButton(entry.id, entry.label, entry.icon, entry.command,
                    entry.current(island) ? State.CURRENT : State.NORMAL, false));
        }
        return List.copyOf(result);
    }

    String format() { return JSON.toJson(entries); }

    String share() { return PREFIX + Base64.getEncoder().encodeToString(format().getBytes(StandardCharsets.UTF_8)); }

    static RadialBook read(String code, Function<String, Optional<String>> risk) {
        if (!code.startsWith(PREFIX)) throw new IllegalArgumentException("This is not a wheel code. It starts with " + PREFIX);
        var book = new RadialBook("[]");
        try {
            byte[] bytes = Base64.getDecoder().decode(code.substring(PREFIX.length()));
            book.parse(new String(bytes, StandardCharsets.UTF_8), risk);
        } catch (IllegalArgumentException bad) {
            throw new IllegalArgumentException("The code is damaged. Copy it again", bad);
        }
        return book;
    }
}
