package io.github.maltenn.skyblockultimate.platform.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.online.PartyFinder;
import io.github.maltenn.skyblockultimate.api.online.PartyFinder.Listing;
import io.github.maltenn.skyblockultimate.api.online.PartyFinder.Request;
import io.github.maltenn.skyblockultimate.platform.net.BackendClient.Kept;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Reads the backend's answers. A part that is not what it should be is left out, never passed on. */
final class BackendJson {
    private static final int MOST_LISTINGS = 1000;
    private static final String ID = "[0-9a-f]{1,32}";
    private static final int MOST_REQUESTS = 100;
    private static final int MOST_PARTS = 16;
    private static final int LARGEST_PARTY = 100;
    /** The largest whole number JSON carries exactly. */
    private static final double MOST = 1L << 53;

    private BackendJson() {
    }

    static String text(JsonObject from, String key, String pattern) {
        JsonElement value = from.get(key);
        String text = value != null && value.isJsonPrimitive() ? value.getAsString() : "";
        return text.matches(pattern) ? text : "";
    }

    static long number(JsonObject from, String key) {
        JsonElement value = from.get(key);
        double number = value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()
                ? value.getAsDouble() : 0;
        return Math.abs(number) <= MOST ? (long) number : 0;
    }

    static String plain(UUID id) {
        return id.toString().replace("-", "");
    }

    static Optional<UUID> uuid(String plain) {
        return plain.matches("[0-9a-f]{32}")
                ? Optional.of(new UUID(Long.parseUnsignedLong(plain, 0, 16, 16), Long.parseUnsignedLong(plain, 16, 32, 16)))
                : Optional.empty();
    }

    /** What a delete left, from {@code {"kept": ["ban", "clientPurchases"]}}. */
    static Set<Kept> kept(JsonObject answer) {
        var out = EnumSet.noneOf(Kept.class);
        if (answer.get("kept") instanceof JsonArray kept) {
            if (kept.contains(new JsonPrimitive("ban"))) {
                out.add(Kept.BAN);
            }
            if (kept.contains(new JsonPrimitive("clientPurchases"))) {
                out.add(Kept.PURCHASE);
            }
        }
        return out;
    }

    static Map<UUID, Map<String, String>> worn(JsonObject answer) {
        var out = new HashMap<UUID, Map<String, String>>();
        if (answer.get("players") instanceof JsonObject players) {
            for (var player : players.entrySet()) {
                if (uuid(player.getKey()).isEmpty() || !(player.getValue() instanceof JsonObject slots)) {
                    continue;
                }
                var worn = new HashMap<String, String>();
                for (String slot : slots.keySet()) {
                    String id = text(slots, slot, "[a-z0-9_.]{1,64}");
                    if (slot.matches("[a-z_]{1,24}") && !id.isEmpty() && worn.size() < 16) {
                        worn.put(slot, id);
                    }
                }
                out.put(uuid(player.getKey()).get(), Map.copyOf(worn));
            }
        }
        return out;
    }

    static List<Listing> listings(JsonObject answer) {
        var out = new ArrayList<Listing>();
        if (answer.has("listings") && answer.get("listings").isJsonArray()) {
            for (JsonElement each : answer.getAsJsonArray("listings")) {
                if (each instanceof JsonObject listing && out.size() < MOST_LISTINGS) {
                    listing(listing).ifPresent(out::add);
                }
            }
        }
        return out;
    }

    /** Who asks to join, from the list of them or from one message. The name ends up in a party command. */
    static Optional<Request> request(JsonObject from) {
        var player = uuid(text(from, "uuid", "[0-9a-f]{32}"));
        String name = text(from, "name", "[A-Za-z0-9_]{1,16}");
        return player.isEmpty() || name.isEmpty() ? Optional.empty() : Optional.of(new Request(player.get(), name,
                Instant.ofEpochMilli(number(from, "at")), text(from, "accepted", "true").equals("true")));
    }

    static List<Request> requests(JsonObject answer) {
        var out = new ArrayList<Request>();
        if (answer.get("requests") instanceof JsonArray all) {
            for (JsonElement each : all) {
                if (each instanceof JsonObject one && out.size() < MOST_REQUESTS) {
                    request(one).ifPresent(out::add);
                }
            }
        }
        return out;
    }

    /** The invite in a listing's or a message's {@code voice}. */
    static Optional<String> invite(JsonObject from) {
        return Optional.of(from.get("voice") instanceof JsonObject voice
                ? text(voice, "invite", "https://discord\\.(gg|com/invite)/[A-Za-z0-9-]{1,64}") : "")
                .filter(link -> !link.isEmpty());
    }

    /**
     * One message of the live connection.
     *
     * @param id the listing it is about, empty when it is about a list
     * @param invite the Discord invite that came with it, or empty
     */
    record Event(String type, String id, List<Listing> listings, List<Request> requests, String invite) {
    }

    /** Runs on the network's thread, because the first message carries the whole list. */
    static Optional<Event> event(String message) {
        JsonObject from = BackendHttp.json(message);
        String type = from == null ? "" : text(from, "type", "[a-z.]{1,24}");
        if (type.isEmpty()) {
            return Optional.empty();
        }
        String id = text(from, "listingId", ID);
        return Optional.of(new Event(type, id.isEmpty() ? text(from, "id", ID) : id,
                from.get("listing") instanceof JsonObject one ? listing(one).stream().toList() : listings(from),
                type.equals("join.request") ? request(from).stream().toList() : List.of(), invite(from).orElse("")));
    }

    static Optional<Listing> listing(JsonObject from) {
        String id = text(from, "id", ID);
        var leader = uuid(text(from, "leaderUuid", "[0-9a-f]{32}"));
        // The name ends up in a party command, so it must be a Minecraft name and nothing else.
        String name = text(from, "leaderName", "[A-Za-z0-9_]{1,16}");
        if (id.isEmpty() || leader.isEmpty() || name.isEmpty() || !(from.get("slots") instanceof JsonObject slots)) {
            return Optional.empty();
        }
        long max = number(slots, "max");
        long filled = number(slots, "filled");
        if (max < 1 || max > LARGEST_PARTY || filled < 0 || filled > max) {
            return Optional.empty();
        }
        var tags = new ArrayList<String>();
        if (from.has("tags") && from.get("tags").isJsonArray()) {
            for (JsonElement tag : from.getAsJsonArray("tags")) {
                if (tag.isJsonPrimitive() && tag.getAsString().matches("[a-z_]{1,24}") && tags.size() < MOST_PARTS) {
                    tags.add(tag.getAsString());
                }
            }
        }
        var needs = new HashMap<String, Double>();
        if (from.get("requirements") instanceof JsonObject requirements) {
            for (var need : requirements.entrySet()) {
                if (need.getKey().matches("[a-z0-9_.]{1,32}") && need.getValue().isJsonPrimitive()
                        && need.getValue().getAsJsonPrimitive().isNumber()
                        && Double.isFinite(need.getValue().getAsDouble()) && needs.size() < MOST_PARTS) {
                    needs.put(need.getKey(), need.getValue().getAsDouble());
                }
            }
        }
        // The leader sees the channel, everybody else only that there is one.
        boolean voice = from.get("voice") instanceof JsonObject channel && (channel.has("enabled") || channel.has("channelId"));
        // An activity of a newer server is shown all the same.
        String activity = text(from, "activity", "[a-z_]{1,24}");
        activity = PartyFinder.ACTIVITIES.contains(activity) ? activity : "other";
        return Optional.of(new Listing(id, activity, leader.get(), name, text(from, "tier", "[A-Za-z0-9_ .-]{1,24}"),
                (int) max, (int) filled, tags, needs,
                text(from, "note", "[^\\p{Cc}\u00a7]{0,80}"), voice, invite(from),
                Instant.ofEpochMilli(number(from, "created")), Instant.ofEpochMilli(number(from, "expires"))));
    }
}
