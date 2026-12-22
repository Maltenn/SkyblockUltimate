package io.github.maltenn.skyblockultimate.core.note;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.maltenn.skyblockultimate.core.alert.AlertLog;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the mod was showing at the moment a note was started, and the note's file format
 * ({@code <time>.json}, docs/guides/notes.md; {@code tools/playtest/notes.py} reads it).
 *
 * @param atMillis when the player started the note, not when they finished typing
 * @param where the place: island, area, position and so on, in reading order
 * @param screen the open menu, or empty
 * @param cards cards on screen, then the ones that left it in the last {@link #WINDOW_MILLIS}
 */
public record NoteDraft(long atMillis, Map<String, String> where, Map<String, String> screen,
                        List<CardLog.Shown> cards, List<AlertLog.Entry> alerts) {
    public static final int FORMAT = 1;
    /** How far back a note looks. */
    public static final long WINDOW_MILLIS = 60_000;
    /** The box offers this many things to point at. */
    static final int TOPICS = 8;
    private static final DateTimeFormatter FILE = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Something the note can be about. */
    public record Topic(String id, String label) {
    }

    public NoteDraft {
        where = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(where));
        screen = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(screen));
        cards = List.copyOf(cards);
        alerts = List.copyOf(alerts);
    }

    /** The file name without an extension, in the player's own time. */
    public String fileName(ZoneId zone) {
        return Instant.ofEpochMilli(atMillis).atZone(zone).format(FILE);
    }

    /**
     * The cards and alerts the player may mean, for one click in the note box: what is on screen
     * first, then what was there a moment ago. When there are more than {@link #TOPICS}, alerts
     * keep up to half the places: a banner the player just saw is what a note is most often about,
     * and a busy HUD must not push it out.
     *
     * @param names the card's name as the HUD editor shows it
     */
    public List<Topic> topics(java.util.function.UnaryOperator<String> names) {
        Map<String, Topic> fromCards = new LinkedHashMap<>();
        for (var card : cards) {
            if (!card.card().startsWith("sbu.")) { // the mod's own panels; alerts come by feature below
                fromCards.putIfAbsent(card.card(), new Topic(card.card(), names.apply(card.card())));
            }
        }
        Map<String, Topic> fromAlerts = new LinkedHashMap<>();
        for (var alert : alerts) {
            if (!alert.feature().isEmpty() && !alert.kind().equals("sound") && !fromCards.containsKey(alert.feature())) {
                fromAlerts.putIfAbsent(alert.feature(), new Topic(alert.feature(), alert.text()));
            }
        }
        int alertPlaces = Math.max(Math.min(fromAlerts.size(), TOPICS / 2), TOPICS - fromCards.size());
        int cardPlaces = Math.min(fromCards.size(), TOPICS - Math.min(alertPlaces, fromAlerts.size()));
        java.util.ArrayList<Topic> out = new java.util.ArrayList<>(fromCards.values().stream().limit(cardPlaces).toList());
        fromAlerts.values().stream().limit(TOPICS - out.size()).forEach(out::add);
        return List.copyOf(out);
    }

    /**
     * The note as it is saved.
     *
     * @param about the ids of the topics the player pointed at
     * @param extra more facts about the session (versions, the recording that was running)
     * @param diagnostics the {@code /sbu diagnostics} report, line by line
     */
    public String json(String text, List<String> about, Map<String, String> extra, List<String> diagnostics,
                       ZoneId zone) {
        JsonObject o = new JsonObject();
        o.addProperty("format", FORMAT);
        o.addProperty("text", text);
        o.add("about", strings(about));
        o.addProperty("time", Instant.ofEpochMilli(atMillis).atZone(zone).format(TIME));
        o.addProperty("wall", atMillis);
        o.add("where", object(where));
        if (!screen.isEmpty()) {
            o.add("screen", object(screen));
        }
        JsonArray shown = new JsonArray();
        for (var card : cards) {
            JsonObject c = new JsonObject();
            c.addProperty("card", card.card());
            c.addProperty("text", card.text());
            c.addProperty("shown_seconds_ago", seconds(card.shownAt()));
            if (card.hiddenAt() != 0) {
                c.addProperty("hidden_seconds_ago", seconds(card.hiddenAt()));
            }
            shown.add(c);
        }
        o.add("cards", shown);
        JsonArray said = new JsonArray();
        for (var alert : alerts) {
            JsonObject a = new JsonObject();
            a.addProperty("feature", alert.feature());
            a.addProperty("kind", alert.kind());
            a.addProperty("text", alert.text());
            a.addProperty("seconds_ago", seconds(alert.atMillis()));
            said.add(a);
        }
        o.add("alerts", said);
        o.add("session", object(extra));
        o.add("diagnostics", strings(diagnostics));
        return new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o);
    }

    private long seconds(long millis) {
        return Math.max(0, Math.round((atMillis - millis) / 1000.0));
    }

    private static JsonObject object(Map<String, String> values) {
        JsonObject o = new JsonObject();
        values.forEach(o::addProperty);
        return o;
    }

    private static JsonArray strings(List<String> values) {
        JsonArray a = new JsonArray();
        new ArrayList<>(values).forEach(a::add);
        return a;
    }
}
