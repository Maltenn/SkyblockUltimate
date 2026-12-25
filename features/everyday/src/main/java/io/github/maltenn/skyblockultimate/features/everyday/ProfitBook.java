package io.github.maltenn.skyblockultimate.features.everyday;

import com.google.gson.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class ProfitBook {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).disableHtmlEscaping().create();
    private static final String PREFIX = "sbu-profit1:";
    private static final int LIMIT = 16 * 1024;
    final List<Spec> entries = new ArrayList<>();
    final Set<String> retired = new LinkedHashSet<>();
    /** Entries this version cannot read. Saved again unchanged, so an edit elsewhere does not delete them. */
    private final List<JsonElement> unread = new ArrayList<>();
    int skipped;

    record Quote(double coins, boolean fallback) {}

    record Spec(String id, String name, String price, Map<String, String> items, Map<String, List<String>> places,
            Boolean coins, Boolean off) {
        Spec(String id, String name, String price, Map<String, String> items, Map<String, List<String>> places) {
            this(id, name, price, items, places, null, null);
        }

        // Null, as in lists saved before these two existed, keeps their codes unchanged.
        Spec {
            coins = Boolean.TRUE.equals(coins) ? true : null;
            off = Boolean.TRUE.equals(off) ? true : null;
            checkId(id);
            checkName(name);
            checkPrice(price);
            require((coins != null || !items.isEmpty()) && items.size() <= 60, "Choose 1 to 60 items");
            items.forEach((key, source) -> {
                require(key.matches("[A-Z0-9_][A-Z0-9_:;.\\-]{0,127}"), "An item in the list cannot be read");
                if (!"inherit".equals(source)) checkPrice(source);
            });
            places.forEach((island, areas) -> {
                require(island.matches("[a-z0-9_]{1,64}"), "An island in the list cannot be read");
                for (String area : areas) require(clean(area, 96), "An area in the list cannot be read");
            });
        }

        boolean countsCoins() {
            return coins != null;
        }

        boolean on() {
            return off == null;
        }

        Spec with(String name, String price, Map<String, String> items, Map<String, List<String>> places) {
            return new Spec(id, name, price, items, places, coins, off);
        }

        boolean matches(String mode, String area) {
            if (!on()) return false;
            if (places.isEmpty()) return true;
            for (var entry : places.entrySet()) {
                if (!Islands.id(entry.getKey()).equals(Islands.id(mode))) continue;
                if (entry.getValue().isEmpty() || entry.getValue().contains(area)) return true;
            }
            return false;
        }

        Quote quote(Prices prices, String key) {
            String choice = items.get(key);
            if (choice.equals("inherit")) choice = price;
            double unit = switch (choice) {
                case "sell" -> prices.bazaarSell(key).orElse(0);
                case "offer" -> prices.bazaarBuy(key).orElse(0);
                case "npc" -> prices.npcSell(key).orElse(0);
                case "bin" -> prices.lowestBin(key).orElse(0);
                case "default" -> 0;
                default -> Double.parseDouble(choice);
            };
            if (unit > 0 && Double.isFinite(unit)) return new Quote(unit, false);
            double fallback = prices.worthOf(key).orElse(0);
            if (!(fallback > 0 && Double.isFinite(fallback))) return new Quote(0, false);
            return new Quote(fallback, !choice.equals("default"));
        }
    }

    static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }

    private static boolean clean(String text, int limit) {
        return !text.isBlank() && text.length() <= limit && text.equals(text.strip())
                && text.chars().noneMatch(Character::isISOControl) && !text.contains("§");
    }

    static void checkName(String name) {
        require(clean(name, 32), "Choose a name of 1 to 32 characters");
    }

    private static void checkId(String id) {
        require(id.matches("[a-z][a-z0-9_]{0,47}"), "The list has a damaged name");
    }

    static void checkPrice(String source) {
        if (Set.of("default", "sell", "offer", "bin", "npc").contains(source)) return;
        require(source.matches("[0-9]{1,16}(\\.[0-9]{1,6})?") && Double.parseDouble(source) > 0,
                "Use sell, offer, bin, npc, default or a price in coins");
    }

    ProfitBook(String saved) {
        if (saved.isBlank()) return;
        try {
            for (var element : JSON.fromJson(saved, JsonArray.class)) {
                try {
                    var object = element.getAsJsonObject();
                    if (object.size() == 1 && object.has("retired")) {
                        String id = object.getAsJsonPrimitive("retired").getAsString();
                        checkId(id);
                        retired.add(id);
                    } else {
                        Spec spec = parse(object);
                        require(entries.size() < 10 && free(spec.name()) && unused(spec.id()), "Duplicate or full");
                        entries.add(spec);
                    }
                } catch (RuntimeException badEntry) {
                    skipped++;
                    if (element.isJsonObject()) unread.add(element);
                }
            }
            entries.removeIf(spec -> {
                if (!retired.contains(spec.id())) return false;
                skipped++;
                return true;
            });
        } catch (RuntimeException badJson) {
            skipped++;
        }
    }

    private static Spec parse(JsonObject given) {
        JsonObject object = given.deepCopy();
        for (String flag : List.of("coins", "off")) {
            if (new JsonPrimitive(false).equals(object.get(flag))) object.remove(flag);
        }
        Spec spec = JSON.fromJson(object, Spec.class);
        require(JSON.toJsonTree(spec).equals(object), "The code is from a newer version");
        return spec;
    }

    Optional<Spec> find(String id) {
        return entries.stream().filter(s -> s.id().equals(id)).findFirst();
    }

    boolean free(String name) {
        return entries.stream().noneMatch(s -> s.name().equalsIgnoreCase(name));
    }

    private boolean unused(String id) {
        return !retired.contains(id) && entries.stream().noneMatch(s -> s.id().equals(id));
    }

    String nextId(String name) {
        String base = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_");
        if (!base.matches("[a-z].*")) base = "mine_" + base;
        String candidate = base;
        for (int i = 2; !unused(candidate); i++) candidate = base + "_" + i;
        return candidate;
    }

    String save() {
        JsonArray array = new JsonArray();
        for (String id : retired) array.add(JSON.toJsonTree(Map.of("retired", id)));
        for (Spec spec : entries) array.add(JSON.toJsonTree(spec));
        unread.forEach(array::add);
        return JSON.toJson(array);
    }

    static String copy(Spec spec) {
        String code = PREFIX + Base64.getEncoder().encodeToString(JSON.toJson(new Spec(spec.id(), spec.name(), spec.price(),
                spec.items(), spec.places(), spec.coins(), null)).getBytes(StandardCharsets.UTF_8));
        require(code.length() <= LIMIT, "The list is too long for one code");
        return code;
    }

    Spec put(Spec spec) {
        for (int i = 0; i < entries.size(); i++) {
            if (!entries.get(i).id().equals(spec.id())) continue;
            entries.set(i, spec);
            return spec;
        }
        require(entries.size() < 10, "Limit of 10 trackers");
        entries.add(spec);
        return spec;
    }

    static Spec paste(String code) {
        require(code.startsWith(PREFIX) && code.length() <= LIMIT, "Copy a profit list code first. It starts with " + PREFIX);
        try {
            byte[] bytes = Base64.getDecoder().decode(code.substring(PREFIX.length()));
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            return parse(JSON.fromJson(text, JsonObject.class));
        } catch (CharacterCodingException | RuntimeException invalid) {
            throw new IllegalArgumentException("The code is damaged. Copy it again");
        }
    }
}
