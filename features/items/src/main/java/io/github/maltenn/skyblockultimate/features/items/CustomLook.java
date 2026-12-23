package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Glint;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Look;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Span;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@RegisterFeature(id = "items.custom_look")
public final class CustomLook implements Feature, ModCommands.Command {
    private static final int[] COLORS = {
        0x000000, 0x0000aa, 0x00aa00, 0x00aaaa, 0xaa0000, 0xaa00aa, 0xffaa00, 0xaaaaaa,
        0x555555, 0x5555ff, 0x55ff55, 0x55ffff, 0xff5555, 0xff55ff, 0xffff55, 0xffffff
    };
    private Values values;
    private ItemLooks looks;
    private ItemLooks.Handle handle;
    private static final AcrossWarps<Undo> HISTORY = new AcrossWarps<>(Undo::new);
    private static final class Undo {
        String key;
        Look previous;
        Map.Entry<String, Look> evicted;
    }

    @Override public void activate(FeatureContext context) {
        values = context.service(Values.class);
        looks = context.service(ItemLooks.class);
        handle = context.own(looks.show());
        context.own(context.service(ModCommands.class).add(context.featureId(), "look", this));
    }

    @Override public List<String> suggest(String typed) {
        if (typed.startsWith("model ")) {
            return looks.suggestModels(typed.substring(6)).stream().map(id -> "model " + id).toList();
        }
        return List.of("name ", "glint on", "glint off", "glint normal", "model ", "undo", "reset", "list");
    }

    @Override public String run(String input) {
        if (!looks.available()) return "Item looks unavailable.";
        String key = values.get(SkyblockValues.HELD_ITEM).flatMap(SkyblockItem::uuid).orElse("");
        if (key.isBlank() || key.length() > 64) return "Hold a SkyBlock item with its own UUID.";
        Map<String, Look> current = looks.saved();
        Look old = current.getOrDefault(key, Look.ORIGINAL);
        if (input.equals("list")) {
            if (old.equals(Look.ORIGINAL)) return "Original look.";
            String name = values.get(DisplayMasks.STREAMER)
                    .orElse(false) && !old.name().isEmpty() ? "Custom name" : old.name().stream().map(Span::text).collect(Collectors.joining());
            return (name.isEmpty() ? "Original name" : name) + " / glint "
                    + old.glint().name().toLowerCase(Locale.ROOT) + " / "
                    + (old.model().isEmpty() ? "original model" : old.model());
        }
        Undo undo = HISTORY.of(values);
        if (input.equals("undo")) {
            if (!key.equals(undo.key)) return "Nothing to undo for this item.";
            var restored = new LinkedHashMap<>(current);
            restored.remove(key);
            if (undo.previous != null) restored.put(key, undo.previous);
            if (undo.evicted != null) restored.putFirst(undo.evicted.getKey(), undo.evicted.getValue());
            handle.set(Collections.unmodifiableMap(restored));
            HISTORY.forget(values);
            return "Look restored.";
        }

        Look next;
        if (input.startsWith("name ")) {
            next = new Look(parse(input.substring(5).strip()), old.glint(), old.model());
        } else if (input.startsWith("model ")) {
            String id = input.substring(6).strip();
            if (id.isEmpty() || id.length() > 128 || !looks.drawable(id)) return "Unknown item model.";
            next = new Look(old.name(), old.glint(), id);
        } else if (input.equals("reset")) {
            next = Look.ORIGINAL;
        } else {
            Glint glint = switch (input) {
                case "glint on" -> Glint.ON;
                case "glint off" -> Glint.OFF;
                case "glint normal" -> Glint.NORMAL;
                default -> throw new IllegalArgumentException("Use name, glint, model, undo, reset or list.");
            };
            next = new Look(old.name(), glint, old.model());
        }
        if (next.equals(old)) return "Look unchanged.";
        var changed = new LinkedHashMap<>(current);
        changed.remove(key);
        if (!next.equals(Look.ORIGINAL)) changed.put(key, next);
        var evicted = changed.size() > ItemLooks.LIMIT ? changed.pollFirstEntry() : null;
        handle.set(Collections.unmodifiableMap(changed));
        undo.previous = current.get(key);
        undo.evicted = evicted;
        undo.key = key;
        return next.equals(Look.ORIGINAL) ? "Original look restored." : "Look updated.";
    }

    static List<Span> parse(String text) {
        var spans = new ArrayList<Span>();
        int color = -1;
        boolean bold = false, italic = false, underline = false, strike = false;
        int start = 0;
        for (int i = 0; i <= text.length(); i++) {
            char code = 0;
            if (i < text.length()) {
                if (text.charAt(i) != '&' || i + 1 == text.length()) continue;
                code = Character.toLowerCase(text.charAt(i + 1));
                if (code == 'k') throw new IllegalArgumentException("Obfuscated text is disabled.");
                if ("0123456789abcdeflmnor".indexOf(code) < 0) continue;
            }
            if (i > start) spans.add(new Span(text.substring(start, i), color, bold, italic, underline, strike));
            if (code == 0) break;
            switch (code) {
                case 'l' -> bold = true;
                case 'o' -> italic = true;
                case 'n' -> underline = true;
                case 'm' -> strike = true;
                default -> {
                    color = code == 'r' ? -1 : COLORS[Character.digit(code, 16)];
                    bold = italic = underline = strike = false;
                }
            }
            start = ++i + 1;
        }
        if (spans.isEmpty()) throw new IllegalArgumentException("Give the item a visible name.");
        return List.copyOf(spans);
    }
}
