package io.github.maltenn.skyblockultimate.features.everyday;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * One profile's collection log: what each slot holds, each source's kill count, and drops that fit
 * no slot yet ("Discovered"). Saved as JSON in a tracker label, so it follows the tracker's
 * per-profile file and its crash-safe saving.
 */
final class CollectionBook {
    static final int MAX_DISCOVERED = 400;

    /** A filled slot: how many, and when and at which kill count it came first and last. */
    record Entry(long count, long firstMs, long firstKc, long lastMs, long lastKc) {
        Entry plus(long amount, long now, long kc) {
            return new Entry(count + amount, firstMs, firstKc, now, kc);
        }
    }

    /** A drop no catalogue slot names, with the island it came from. */
    record Found(String name, long count, long firstMs, long lastMs, String where) {}

    /** What a recorded drop changed. {@code first} is a new slot; {@code sinceLast} is kills since the last one. */
    record Result(boolean first, Entry entry, Optional<Long> sinceLast) {}

    private final Map<String, Entry> slots = new LinkedHashMap<>();
    static final int MAX_PINS = 5;
    /** Slots the player is after, oldest first. */
    private final java.util.Set<String> pins = new java.util.LinkedHashSet<>();
    private final Map<String, Long> kills = new LinkedHashMap<>();
    private final Map<String, Found> discovered = new LinkedHashMap<>();

    /** The two long parts as they are saved. A kill changes neither; whatever changes one clears it. */
    private String savedSlots;
    private String savedFound;

    Optional<Entry> slot(String key) {
        return Optional.ofNullable(slots.get(key));
    }

    java.util.Set<String> pins() {
        return java.util.Collections.unmodifiableSet(pins);
    }

    /** Pins a slot or takes the pin away; one too many lets go of the oldest. */
    void pin(String key) {
        if (!pins.remove(key)) pins.add(key);
        if (pins.size() > MAX_PINS) pins.remove(pins.iterator().next());
    }

    long kills(String source) {
        return kills.getOrDefault(source, 0L);
    }

    Map<String, Found> discovered() {
        return java.util.Collections.unmodifiableMap(discovered);
    }

    int filled() {
        return slots.size();
    }

    long addKill(String source) {
        return kills.merge(source, 1L, Long::sum);
    }

    void setKills(String source, long value) {
        if (value <= 0) kills.remove(source);
        else kills.put(source, value);
    }

    Result record(String key, long amount, long now, long kc) {
        Entry old = slots.get(key);
        Entry next = old == null ? new Entry(amount, now, kc, now, kc) : old.plus(amount, now, kc);
        slots.put(key, next);
        savedSlots = null;
        return new Result(old == null, next, old == null ? Optional.empty() : Optional.of(Math.max(0, kc - old.lastKc())));
    }

    /** Takes a slot away again (a wrong guess the player fixes with {@code /sbu log remove}). */
    boolean clear(String key) {
        savedSlots = null;
        return slots.remove(key) != null;
    }

    Found discover(String name, long amount, long now, String where) {
        return discover(name, amount, now, where, String.join(" ", CollectionCatalog.keys(name)));
    }

    Found discover(String name, long amount, long now, String where, String key) {
        savedFound = null;
        Found old = discovered.remove(key);
        Found next = old == null ? new Found(name, amount, now, now, where)
                : new Found(old.name(), old.count() + amount, old.firstMs(), now, old.where());
        discovered.put(key, next);
        while (discovered.size() > MAX_DISCOVERED) discovered.remove(discovered.keySet().iterator().next());
        return next;
    }

    String save() {
        if (savedSlots == null) savedSlots = slotsAsJson();
        if (savedFound == null) savedFound = foundAsJson();
        JsonObject k = new JsonObject();
        kills.forEach(k::addProperty);
        return "{\"v\":1,\"slots\":" + savedSlots + ",\"kc\":" + k + ",\"found\":" + savedFound
                + (pins.isEmpty() ? "" : ",\"pins\":" + new Gson().toJson(pins)) + "}";
    }

    private String slotsAsJson() {
        StringBuilder out = new StringBuilder(slots.size() * 128 + 2).append('{');
        slots.forEach((key, e) -> {
            if (out.length() > 1) out.append(',');
            out.append(new JsonPrimitive(key)).append(":{\"n\":").append(e.count()).append(",\"f\":").append(e.firstMs())
                    .append(",\"fk\":").append(e.firstKc()).append(",\"l\":").append(e.lastMs())
                    .append(",\"lk\":").append(e.lastKc()).append('}');
        });
        return out.append('}').toString();
    }

    private String foundAsJson() {
        StringBuilder out = new StringBuilder(discovered.size() * 160 + 2).append('{');
        discovered.forEach((key, f) -> {
            if (out.length() > 1) out.append(',');
            out.append(new JsonPrimitive(key)).append(":{\"name\":").append(new JsonPrimitive(f.name()))
                    .append(",\"n\":").append(f.count()).append(",\"f\":").append(f.firstMs())
                    .append(",\"l\":").append(f.lastMs()).append(",\"w\":").append(new JsonPrimitive(f.where())).append('}');
        });
        return out.append('}').toString();
    }

    /** The saved log, a new one for no label, or empty when the label is damaged (the caller keeps a copy). */
    static Optional<CollectionBook> load(String label) {
        var book = new CollectionBook();
        if (label == null || label.isBlank()) return Optional.of(book);
        try {
            JsonObject root = JsonParser.parseString(label).getAsJsonObject();
            if (root.has("slots")) {
                for (var e : root.getAsJsonObject("slots").entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    book.slots.put(e.getKey(), new Entry(o.get("n").getAsLong(), o.get("f").getAsLong(),
                            o.get("fk").getAsLong(), o.get("l").getAsLong(), o.get("lk").getAsLong()));
                }
            }
            if (root.has("kc")) {
                for (var e : root.getAsJsonObject("kc").entrySet()) book.kills.put(e.getKey(), e.getValue().getAsLong());
            }
            if (root.has("found")) {
                for (var e : root.getAsJsonObject("found").entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    book.discovered.put(e.getKey(), new Found(o.get("name").getAsString(), o.get("n").getAsLong(),
                            o.get("f").getAsLong(), o.get("l").getAsLong(), o.get("w").getAsString()));
                }
            }
            // A pin is only a wish. A damaged one must not cost the drops above.
            if (root.get("pins") instanceof com.google.gson.JsonArray saved) {
                for (var e : saved) {
                    if (book.pins.size() < MAX_PINS && e instanceof com.google.gson.JsonPrimitive pin && pin.isString()) {
                        book.pins.add(pin.getAsString());
                    }
                }
            }
            return Optional.of(book);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
