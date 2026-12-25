package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Dye;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Glint;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Look;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Span;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Trim;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ColorCodes;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RegisterFeature(id = "items.custom_look")
public final class CustomLook implements Feature, ModCommands.Command {
    private Values values;
    private ItemLooks looks;
    private ItemLooks.Handle handle;
    private FeatureContext context;
    private Subscription screen;
    private static final AcrossWarps<Undo> HISTORY = new AcrossWarps<>(Undo::new);
    private static final class Undo {
        private static final int STEPS = 20;
        final Deque<Step> steps = new ArrayDeque<>();

        void add(Step step) {
            steps.addFirst(step);
            if (steps.size() > STEPS) steps.removeLast();
        }

        /** Takes back the latest change of this item. */
        Step take(String key) {
            for (var all = steps.iterator(); all.hasNext();) {
                var step = all.next();
                if (!step.key.equals(key)) continue;
                all.remove();
                return step;
            }
            return null;
        }
    }

    /** @param evicted the step that brings back the look this change pushed out of a full list, or null */
    private record Step(String key, Look previous, Step evicted) {}

    @Override public void activate(FeatureContext context) {
        this.context = context;
        context.own((Subscription) () -> { if (screen != null) screen.close(); });
        values = context.service(Values.class);
        looks = context.service(ItemLooks.class);
        handle = context.own(looks.show());
        context.own(context.service(ModCommands.class).add(context.featureId(), "look", this));
    }

    private static final Map<String, ValueKey<SkyblockItem>> SLOTS = Map.of(
            "helmet", SkyblockValues.ARMOR_HELMET, "chestplate", SkyblockValues.ARMOR_CHESTPLATE,
            "leggings", SkyblockValues.ARMOR_LEGGINGS, "boots", SkyblockValues.ARMOR_BOOTS);

    @Override public List<String> suggest(String typed) {
        for (String slot : SLOTS.keySet()) {
            if (typed.startsWith(slot + " ")) {
                return options(typed.substring(slot.length() + 1)).stream().map(o -> slot + " " + o).toList();
            }
        }
        var result = new ArrayList<>(options(typed));
        for (String slot : SLOTS.keySet()) result.add(slot + " ");
        return result;
    }

    private List<String> options(String typed) {
        var result = new ArrayList<>(List.of("name ", "glint on", "glint off", "glint normal", "model ",
                "name off", "model off", "undo", "reset", "list", "dye ", "trim ", "head ", "dye off", "trim off", "head off"));
        int start = typed.lastIndexOf(' ') + 1;
        String base = typed.substring(0, start);
        if (typed.startsWith("dye ")) {
            String[] words = base.strip().split(" +");
            int count = 0;
            while (count + 1 < words.length && words[count + 1].startsWith("#")) count++;
            if (words.length == count + 1) {
                if (count < 6) {
                    result.add(base + "#55FFFF");
                    result.add(base + "#FF55FF");
                }
                if (count >= 2) result.add(base + "3");
            } else if (count >= 2 && words.length == count + 2) {
                result.add(base + "loop");
                result.add(base + "bounce");
            }
        }
        if (looks.armor() != null && (typed.startsWith("trim ") || typed.startsWith("head "))) {
            boolean head = typed.startsWith("head ");
            if (head && start > 5 || base.strip().split(" +").length > 2) return result;
            String field = head ? "head" : start == 5 ? "material" : "pattern";
            for (String option : looks.armor().choices(field, typed.substring(start))) result.add(base + option);
        }
        if (typed.startsWith("model ")) {
            return looks.suggestModels(typed.substring(6)).stream().map(id -> "model " + id).toList();
        }
        return result;
    }

    private static final String USAGE = "Say what to change, for example /sbu look name Blade or /sbu look glint on. "
            + "Press Tab for the rest";

    @Override public String run(String input) {
        if (!looks.available()) return "Item looks do not work here. Try again on SkyBlock";
        if (input.isBlank()) {
            // The chat box is still open while its command runs, and would close the screen with itself.
            context.scheduler().after(2, this::edit);
            return "";
        }
        String slot = input.split(" ", 2)[0];
        if (SLOTS.containsKey(slot)) input = input.substring(slot.length()).strip();
        else slot = "";
        String key = values.get(SLOTS.getOrDefault(slot, SkyblockValues.HELD_ITEM)).flatMap(SkyblockItem::uuid).orElse("");
        if (key.isBlank() || key.length() > 64) return slot.isEmpty()
                ? "Hold a weapon, tool or armor piece first. Items that stack cannot have their own look"
                : "Put on the " + slot + " first";
        Map<String, Look> current = looks.saved();
        Look old = current.getOrDefault(key, Look.ORIGINAL);
        if (input.equals("list")) {
            if (old.equals(Look.ORIGINAL)) return "This item has its original look. Change it with /sbu look name Blade";
            String name = values.get(DisplayMasks.STREAMER)
                    .orElse(false) && !old.name().isEmpty() ? "Custom name" : old.name().stream().map(Span::text).collect(Collectors.joining());
            return (name.isEmpty() ? "Original name" : name) + " / glint "
                    + old.glint().name().toLowerCase(Locale.ROOT) + " / "
                    + (old.model().isEmpty() ? "original model" : old.model()) + describe(old);
        }
        Undo undo = HISTORY.of(values);
        if (input.equals("undo")) {
            var step = undo.take(key);
            if (step == null) return "Nothing to undo for this item";
            var restored = new LinkedHashMap<>(current);
            restored.remove(key);
            if (step.previous != null) restored.put(key, step.previous);
            // Unless that item got a new look, or its old one back, since.
            if (step.evicted != null && !restored.containsKey(step.evicted.key) && undo.steps.remove(step.evicted)) {
                restored.putFirst(step.evicted.key, step.evicted.previous);
            }
            if (restored.size() > ItemLooks.LIMIT) {
                var oldest = restored.pollFirstEntry();
                undo.add(new Step(oldest.getKey(), oldest.getValue(), null));
            }
            handle.set(Collections.unmodifiableMap(restored));
            return "Undone";
        }

        Look next;
        if (input.equals("name off")) {
            next = new Look(List.of(), old.glint(), old.model(), old.dye(), old.trim(), old.head());
        } else if (input.equals("model off")) {
            next = new Look(old.name(), old.glint(), "", old.dye(), old.trim(), old.head());
        } else if (input.startsWith("name ")) {
            next = new Look(parse(input.substring(5).strip()), old.glint(), old.model(), old.dye(), old.trim(), old.head());
        } else if (input.startsWith("model ")) {
            String id = input.substring(6).strip();
            if (id.isEmpty() || id.length() > 128 || !looks.drawable(id)) return "No model called \"" + id + "\". Press Tab after /sbu look model";
            next = new Look(old.name(), old.glint(), id, old.dye(), old.trim(), old.head());
        } else if (List.of("dye", "trim", "head").contains(input.split(" ", 2)[0])) {
            next = armor(old, key, slot, input.split(" +"));
        } else if (input.equals("reset")) {
            next = Look.ORIGINAL;
        } else {
            Glint glint = switch (input) {
                case "glint on" -> Glint.ON;
                case "glint off" -> Glint.OFF;
                case "glint normal" -> Glint.NORMAL;
                default -> throw new IllegalArgumentException(USAGE);
            };
            next = new Look(old.name(), glint, old.model(), old.dye(), old.trim(), old.head());
        }
        if (next.equals(old)) return "The item already looks like that";
        var changed = new LinkedHashMap<>(current);
        changed.remove(key);
        if (!next.equals(Look.ORIGINAL)) changed.put(key, next);
        var evicted = changed.size() > ItemLooks.LIMIT ? changed.pollFirstEntry() : null;
        handle.set(Collections.unmodifiableMap(changed));
        Step pushed = evicted == null ? null : new Step(evicted.getKey(), evicted.getValue(), null);
        if (pushed != null) undo.add(pushed);
        undo.add(new Step(key, current.get(key), pushed));
        return next.equals(Look.ORIGINAL) ? "Back to the original look" : "Look changed. Take it back with /sbu look undo";
    }

    private Optional<SkyblockItem> item(String slot) {
        return values.get(SLOTS.getOrDefault(slot, SkyblockValues.HELD_ITEM));
    }

    private void edit() {
        if (screen != null) return;
        var model = new LookEditor(looks, this::item, this::run, () -> screen = null);
        context.service(ClientMenus.class).open(context.featureId(), model).ifPresent(handle -> screen = handle);
    }

    private Look armor(Look old, String key, String slot, String[] args) {
        String kind = args[0];
        boolean off = args.length == 2 && args[1].equals("off");
        var options = looks.armor();
        if (!off && options == null) throw new IllegalArgumentException("Armor looks are unavailable right now");
        if (!off && !options.supports(key, slot, kind)) {
            throw new IllegalArgumentException(switch (kind) {
                case "dye" -> "Only leather armor can be dyed";
                case "trim" -> "This item is not trimmable armor";
                default -> "Only a helmet can look like a head";
            });
        }
        Dye dye = old.dye();
        Trim trim = old.trim();
        String head = old.head();
        switch (kind) {
            case "dye" -> dye = off ? null : parseDye(args);
            case "trim" -> {
                if (!off && args.length != 3) throw new IllegalArgumentException("Name a material and a pattern, for example trim gold spire");
                trim = off ? null : new Trim(args[1], args[2]);
                if (!off && !options.trim(trim)) throw new IllegalArgumentException("No such trim. Press Tab after trim to pick a material and a pattern");
            }
            case "head" -> {
                if (args.length != 2 || args[1].length() > 128) throw new IllegalArgumentException("Name one item id, for example head BONZO_MASK");
                head = off ? "" : args[1].toUpperCase(Locale.ROOT);
                if (!off && !options.head(head)) throw new IllegalArgumentException("That item has no head texture. Press Tab after head");
            }
        }
        return new Look(old.name(), old.glint(), old.model(), dye, trim, head);
    }

    private static Dye parseDye(String[] args) {
        var colors = new ArrayList<Integer>();
        int i = 1;
        while (i < args.length && args[i].startsWith("#")) {
            String hex = args[i++];
            if (!hex.matches("#[0-9a-fA-F]{6}")) throw new IllegalArgumentException("Write a color with six digits, for example #55AAFF");
            colors.add(Integer.parseInt(hex.substring(1), 16));
        }
        if (colors.size() == 1 && i == args.length) return new Dye(colors, 0, false);
        boolean bounce = args[args.length - 1].equals("bounce");
        boolean mode = bounce || args[args.length - 1].equals("loop");
        if (colors.size() < 2 || i != args.length - (mode ? 2 : 1)
                || !args[i].matches("[0-9]{1,4}([.][0-9]{1,3})?")) {
            throw new IllegalArgumentException("Name one color, or 2 to 6 colors and seconds, for example dye #55AAFF #FF55FF 3");
        }
        return new Dye(colors, (int) Math.round(Double.parseDouble(args[i]) * 1000), bounce);
    }

    static String describe(Look look) {
        var text = new StringBuilder();
        Dye dye = look.dye();
        if (dye != null) {
            text.append(" / dye");
            for (int color : dye.colors()) text.append(String.format(Locale.ROOT, " #%06X", color));
            if (dye.millis() > 0) text.append(' ').append(dye.millis() / 1000.0).append(dye.bounce() ? " bounce" : " loop");
        }
        if (look.trim() != null) text.append(" / trim ").append(look.trim().material()).append(' ').append(look.trim().pattern());
        if (!look.head().isEmpty()) text.append(" / head ").append(look.head());
        return text.toString();
    }

    static List<Span> parse(String text) {
        if (text.contains("&k") || text.contains("&K")) throw new IllegalArgumentException("&k is not allowed in a name");
        var spans = ColorCodes.parse(text);
        if (spans.isEmpty()) throw new IllegalArgumentException("Write the name, for example /sbu look name &bBlade");
        return spans.stream().map(s -> new Span(s.text(), s.rgb(), s.bold(), s.italic(), s.underline(), s.strike())).toList();
    }
}
