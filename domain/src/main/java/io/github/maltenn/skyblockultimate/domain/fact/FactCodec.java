package io.github.maltenn.skyblockultimate.domain.fact;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import com.google.gson.ExclusionStrategy;
import com.google.gson.FieldAttributes;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Reads and writes facts as JSON lines, the format of recordings:
 * {@code {"tick":120,"type":"chat","fact":{...}}}. Live captures add {@code "at"}, the PC's clock in milliseconds.
 *
 * <p>The type names below are the stable recording format. Add new types freely; never rename
 * one, or old recordings stop loading.
 */
public final class FactCodec {
    private static final Map<String, Class<? extends Fact>> TYPES = new LinkedHashMap<>();
    private static final Map<Class<? extends Fact>, String> NAMES = new HashMap<>();

    static {
        register("connection", Facts.Connection.class);
        register("hypixel_hello", Facts.HypixelHello.class);
        register("party_info", Facts.PartyInfo.class);
        register("location", Facts.Location.class);
        register("chat", Facts.Chat.class);
        register("scoreboard", Facts.Scoreboard.class);
        register("tab_list", Facts.TabList.class);
        register("menu_opened", Facts.MenuOpened.class);
        register("menu_contents", Facts.MenuContents.class);
        register("menu_closed", Facts.MenuClosed.class);
        register("entities", Facts.Entities.class);
        register("entity_look", Facts.EntityLook.class);
        register("network", Facts.Network.class);
        register("heartbeat", Facts.Heartbeat.class);
        register("title", Facts.Title.class);
        register("border", Facts.Border.class);
        register("menu_click", Facts.MenuClick.class);
        register("command", Facts.Command.class);
        register("pose", Facts.Pose.class);
        register("shown", Facts.Shown.class);
        register("guide", Facts.Guide.class);
        register("held", Facts.Held.class);
        register("item_try", Facts.ItemTry.class);
        register("broke", Facts.Broke.class);
        register("people", Facts.People.class);
        register("particles", Facts.ParticlesNear.class);
        register("dungeon_map", Facts.DungeonMap.class);
    }

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping()
            .setExclusionStrategies(new ExclusionStrategy() {
                @Override public boolean shouldSkipField(FieldAttributes field) {
                    return field.getDeclaredClass() == SkyblockItem.class;
                }

                @Override public boolean shouldSkipClass(Class<?> type) {
                    return false;
                }
            }).create();

    private FactCodec() {
    }

    private static void register(String name, Class<? extends Fact> type) {
        TYPES.put(name, type);
        NAMES.put(type, name);
    }

    /** One line of a recording, without the line break. */
    public static String encode(TimedFact timed) {
        Objects.requireNonNull(timed);
        String name = NAMES.get(timed.fact().getClass());
        if (name == null) {
            throw new IllegalArgumentException("fact type not registered in FactCodec: " + timed.fact().getClass());
        }
        JsonObject line = new JsonObject();
        line.addProperty("tick", timed.tick());
        if (timed.at() != null) line.addProperty("at", timed.at());
        line.addProperty("type", name);
        line.add("fact", GSON.toJsonTree(timed.fact()));
        return GSON.toJson(line);
    }

    /**
     * Parses one line of a recording.
     *
     * @throws IllegalArgumentException if the line is malformed or names an unknown type
     */
    public static TimedFact decode(String line) {
        try {
            JsonObject object = JsonParser.parseString(line).getAsJsonObject();
            String name = object.get("type").getAsString();
            Class<? extends Fact> type = TYPES.get(name);
            if (type == null) {
                throw new IllegalArgumentException("unknown fact type '" + name + "'");
            }
            Fact fact = GSON.fromJson(object.get("fact"), type);
            return new TimedFact(object.get("tick").getAsLong(), fact,
                    object.has("at") ? object.get("at").getAsLong() : null);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RuntimeException e) {
            // Gson reports bad input in several ways, including wrapping a record's own
            // validation failure; a recording line is input, so all of them mean "malformed".
            throw new IllegalArgumentException("malformed recording line: " + e.getMessage(), e);
        }
    }
}
