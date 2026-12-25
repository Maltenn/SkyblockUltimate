package io.github.maltenn.skyblockultimate.core.keys;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.core.custom.Expression;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Bounded, versioned key exchange. Reading produces only a preview. */
public final class KeyShare {
    public static final String PREFIX = "SBU-KEYS1:";
    public static final int MAX_BYTES = 64 * 1024;

    public record Skipped(int key, int variant, String command, String reason) {}
    public record Import(Map<Integer, KeyPlan> keys, List<Skipped> skipped, List<String> problems) {
        public Import {
            keys = Collections.unmodifiableMap(new TreeMap<>(keys));
            skipped = List.copyOf(skipped);
            problems = List.copyOf(problems);
        }
    }

    private KeyShare() {}

    /** One local preview. Even a failed second preview cancels the previous offer. */
    public static final class Pending {
        private Import preview;
        private long started;

        public Import preview(String text, long now) {
            cancel();
            preview = read(text);
            started = now;
            return preview;
        }

        public void cancel() {
            preview = null;
        }

        public int confirm(KeyBook book, long now) {
            Import current = preview;
            cancel();
            if (current == null || now < started || now - started >= 60_000) {
                throw new IllegalArgumentException("nothing to take over. Copy the code and type /sbu key import clipboard");
            }
            current.keys().forEach(book::put);
            return current.keys().size();
        }
    }

    /** Guard for shared strings, not a list of Hypixel rules. Local edits only warn. */
    public static Optional<String> risk(String command) {
        String text = command.strip();
        if (text.startsWith("/")) {
            text = text.substring(1).strip();
        }
        String[] words = text.toLowerCase(Locale.ROOT).split("\\s+", 3);
        String second = words.length > 1 ? words[1] : "";
        return Optional.ofNullable(switch (words[0]) {
            case "coopadd" -> "invites someone to your co-op";
            case "trade", "gift", "give" -> "can give items away";
            case "msg", "w", "tell", "r", "reply", "pc", "gc", "oc", "ac", "cc" -> "sends a chat message";
            // Our short party commands (PartyShort). A bare /pt is Hypixel's playtime.
            case "pk" -> second.isEmpty() ? null : "removes a member";
            case "pt" -> second.isEmpty() ? null : "hands over leadership";
            case "rpt" -> "hands over leadership";
            case "pd" -> "disbands the group";
            case "chat" -> second.isEmpty() ? null : "sends a chat message";
            case "party", "p", "guild", "g" -> switch (second) {
                case "chat" -> "sends a chat message";
                case "transfer" -> "hands over leadership";
                case "disband" -> "disbands the group";
                case "kick" -> "removes a member";
                case "leave" -> words[0].startsWith("g") ? "leaves your guild" : null;
                default -> null;
            };
            default -> null;
        });
    }

    static JsonArray encode(KeyPlan plan) {
        JsonArray array = new JsonArray();
        for (KeyVariant variant : plan.variants()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("if", variant.condition().source());
            entry.addProperty("do", variant.command());
            array.add(entry);
        }
        return array;
    }

    public static String export(Map<Integer, KeyPlan> plans) {
        JsonObject root = new JsonObject();
        root.addProperty("format", 1);
        JsonObject keys = new JsonObject();
        root.add("keys", keys);
        plans.forEach((number, plan) -> {
            if (!plan.isEmpty()) {
                JsonObject key = new JsonObject();
                key.addProperty("otherwise", plan.otherwise());
                key.add("when", encode(plan));
                keys.add(Integer.toString(KeyBook.check(number)), key);
            }
        });
        byte[] bytes = root.toString().getBytes(StandardCharsets.UTF_8);
        checkSize(bytes.length);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (var gzip = new GZIPOutputStream(out)) {
            gzip.write(bytes);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
    }

    private static void checkSize(int length) {
        if (length > MAX_BYTES) {
            throw new IllegalArgumentException("this is too long for a keys code");
        }
    }

    private static JsonObject unpack(String text) {
        if (!text.startsWith(PREFIX)) {
            throw new IllegalArgumentException("this is no keys code. Ask for one made with /sbu key share");
        }
        if (text.length() > MAX_BYTES * 2) {
            throw new IllegalArgumentException("this is too long for a keys code");
        }
        byte[] bytes;
        try {
            bytes = Base64.getUrlDecoder().decode(text.substring(PREFIX.length()));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("this code is damaged. Copy it again", e);
        }
        try (var gzip = new GZIPInputStream(new ByteArrayInputStream(bytes))) {
            byte[] raw = gzip.readNBytes(MAX_BYTES + 1);
            checkSize(raw.length);
            return JsonParser.parseString(new String(raw, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException | JsonParseException | IllegalStateException e) {
            throw new IllegalArgumentException("this code is damaged. Copy it again", e);
        }
    }

    public static Import read(String text) {
        JsonObject root = unpack(text.strip());
        if (!root.has("format") || !"1".equals(root.get("format").toString())) {
            throw new IllegalArgumentException("this code is from a newer version. Update the mod: /sbu update");
        }
        if (!root.has("keys") || !root.get("keys").isJsonObject()) {
            throw new IllegalArgumentException("this code is damaged. Copy it again");
        }
        Map<Integer, KeyPlan> keys = new TreeMap<>();
        List<Skipped> skipped = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        for (var entry : root.getAsJsonObject("keys").entrySet()) {
            try {
                int n = KeyBook.check(Integer.parseInt(entry.getKey()));
                JsonObject key = entry.getValue().getAsJsonObject();
                String fallback = "";
                if (key.has("otherwise")) {
                    try {
                        fallback = string(key, "otherwise");
                    } catch (IllegalArgumentException e) {
                        problems.add("Key " + n + ": " + e.getMessage());
                    }
                }
                KeyPlan plan = decode(n, fallback, key.get("when"), problems, skipped);
                if (!plan.isEmpty()) {
                    keys.put(n, plan);
                }
            } catch (IllegalArgumentException | IllegalStateException e) {
                problems.add("Skipped invalid key " + entry.getKey());
            }
        }
        return new Import(keys, skipped, problems);
    }

    private static String string(JsonObject object, String field) {
        JsonElement value = object.get(field);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("expected text for " + field);
        }
        return value.getAsString();
    }

    /** A null skip list means local settings, where the player's own commands are trusted. */
    static KeyPlan decode(int n, String fallback, JsonElement when, List<String> problems, List<Skipped> skipped) {
        String label = "Key " + n;
        String otherwise = "";
        if (!fallback.isEmpty()) {
            try {
                String command = KeyVariant.checked(fallback);
                if (accepted(n, 0, command, skipped)) {
                    otherwise = command;
                }
            } catch (IllegalArgumentException e) {
                problems.add(label + " otherwise: " + e.getMessage());
            }
        }
        List<KeyVariant> variants = new ArrayList<>();
        if (when != null && !when.isJsonArray()) {
            problems.add(label + ": its conditions are damaged");
        } else if (when != null) {
            int i = 0;
            for (JsonElement element : when.getAsJsonArray()) {
                if (++i > KeyPlan.MAX_VARIANTS) {
                    problems.add(label + ": kept only the first " + KeyPlan.MAX_VARIANTS + " variants");
                    break;
                }
                try {
                    if (!element.isJsonObject()) {
                        throw new IllegalArgumentException("condition or command missing");
                    }
                    JsonObject row = element.getAsJsonObject();
                    KeyVariant variant = new KeyVariant(Expression.parse(string(row, "if")), string(row, "do"));
                    if (accepted(n, i, variant.command(), skipped)) {
                        variants.add(variant);
                    }
                } catch (IllegalArgumentException e) {
                    problems.add(label + " variant " + i + ": " + e.getMessage());
                }
            }
        }
        return new KeyPlan(variants, otherwise);
    }

    private static boolean accepted(int n, int i, String command, List<Skipped> skipped) {
        if (skipped == null) {
            return true;
        }
        boolean dynamic = KeyTemplate.hasValue(command);
        Optional<String> reason = dynamic && !List.of("plottp", "warp", "viewrecipe").contains(command.split(" ", 2)[0])
                ? Optional.of("fills in a value") : risk(command);
        reason.ifPresent(message -> skipped.add(new Skipped(n, i, command, message)));
        return reason.isEmpty();
    }
}
