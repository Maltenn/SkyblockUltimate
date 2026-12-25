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
    private static final int[] COLORS = {
        0x000000, 0x0000aa, 0x00aa00, 0x00aaaa, 0xaa0000, 0xaa00aa, 0xffaa00, 0xaaaaaa,
        0x555555, 0x5555ff, 0x55ff55, 0x55ffff, 0xff5555, 0xff55ff, 0xffff55, 0xffffff
    };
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

    @Override public String run(String input) {
        if (!looks.available()) return "Item looks unavailable.";
        if (input.isEmpty()) {
            // The chat box is still open while its command runs, and would close the screen with itself.
            context.scheduler().after(2, this::edit);
            return "";
        }
        String slot = input.split(" ", 2)[0];
        if (SLOTS.containsKey(slot)) input = input.substring(slot.length()).strip();
        else slot = "";
        String key = values.get(SLOTS.getOrDefault(slot, SkyblockValues.HELD_ITEM)).flatMap(SkyblockItem::uuid).orElse("");
        if (key.isBlank() || key.length() > 64) return slot.isEmpty()
                ? "Hold a SkyBlock item with its own UUID." : "Wear " + slot + " with a SkyBlock UUID.";
        Map<String, Look> current = looks.saved();
        Look old = current.getOrDefault(key, Look.ORIGINAL);
        if (input.equals("list")) {
            if (old.equals(Look.ORIGINAL)) return "Original look.";
            String name = values.get(DisplayMasks.STREAMER)
                    .orElse(false) && !old.name().isEmpty() ? "Custom name" : old.name().stream().map(Span::text).collect(Collectors.joining());
            return (name.isEmpty() ? "Original name" : name) + " / glint "
                    + old.glint().name().toLowerCase(Locale.ROOT) + " / "
                    + (old.model().isEmpty() ? "original model" : old.model()) + describe(old);
        }
        Undo undo = HISTORY.of(values);
        if (input.equals("undo")) {
            var step = undo.take(key);
            if (step == null) return "Nothing to undo for this item.";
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
            return "Look restored.";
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
            if (id.isEmpty() || id.length() > 128 || !looks.drawable(id)) return "Unknown item model.";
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
                default -> throw new IllegalArgumentException("Use name, glint, model, dye, trim, head, undo, reset or list.");
            };
            next = new Look(old.name(), glint, old.model(), old.dye(), old.trim(), old.head());
        }
        if (next.equals(old)) return "Look unchanged.";
        var changed = new LinkedHashMap<>(current);
        changed.remove(key);
        if (!next.equals(Look.ORIGINAL)) changed.put(key, next);
        var evicted = changed.size() > ItemLooks.LIMIT ? changed.pollFirstEntry() : null;
        handle.set(Collections.unmodifiableMap(changed));
        Step pushed = evicted == null ? null : new Step(evicted.getKey(), evicted.getValue(), null);
        if (pushed != null) undo.add(pushed);
        undo.add(new Step(key, current.get(key), pushed));
        return next.equals(Look.ORIGINAL) ? "Original look restored." : "Look updated.";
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
        if (!off && options == null) throw new IllegalArgumentException("Armor looks unavailable.");
        if (!off && !options.supports(key, slot, kind)) {
            throw new IllegalArgumentException(switch (kind) {
                case "dye" -> "Choose dyeable leather armor.";
                case "trim" -> "Choose trimmable armor.";
                default -> "Choose a helmet.";
            });
        }
        Dye dye = old.dye();
        Trim trim = old.trim();
        String head = old.head();
        switch (kind) {
            case "dye" -> dye = off ? null : parseDye(args);
            case "trim" -> {
                if (!off && args.length != 3) throw new IllegalArgumentException("Use trim <material> <pattern>.");
                trim = off ? null : new Trim(args[1], args[2]);
                if (!off && !options.trim(trim)) throw new IllegalArgumentException("Unknown trim material or pattern.");
            }
            case "head" -> {
                if (args.length != 2 || args[1].length() > 128) throw new IllegalArgumentException("Use head <item id>.");
                head = off ? "" : args[1].toUpperCase(Locale.ROOT);
                if (!off && !options.head(head)) throw new IllegalArgumentException("No head texture for that item.");
            }
        }
        return new Look(old.name(), old.glint(), old.model(), dye, trim, head);
    }

    private static Dye parseDye(String[] args) {
        var colors = new ArrayList<Integer>();
        int i = 1;
        while (i < args.length && args[i].startsWith("#")) {
            String hex = args[i++];
            if (!hex.matches("#[0-9a-fA-F]{6}")) throw new IllegalArgumentException("Use #RRGGBB.");
            colors.add(Integer.parseInt(hex.substring(1), 16));
        }
        if (colors.size() == 1 && i == args.length) return new Dye(colors, 0, false);
        boolean bounce = args[args.length - 1].equals("bounce");
        boolean mode = bounce || args[args.length - 1].equals("loop");
        if (colors.size() < 2 || i != args.length - (mode ? 2 : 1)
                || !args[i].matches("[0-9]{1,4}([.][0-9]{1,3})?")) {
            throw new IllegalArgumentException("Use dye #RRGGBB or 2-6 colours, seconds and optional loop or bounce.");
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

    /** The game's colour code of a name's colour, {@code f} for the item's own. */
    static char code(int rgb) {
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == rgb) return Character.forDigit(i, 16);
        return 'f';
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
