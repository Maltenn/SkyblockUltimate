package io.github.maltenn.skyblockultimate.core.note;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.core.alert.AlertLog;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NoteDraftTest {
    private static final long NOW = 1_797_808_510_000L; // 2026-12-20 23:15:10 UTC

    private static final NoteDraft DRAFT = new NoteDraft(NOW, Map.of("island", "hub"), Map.of(),
            List.of(new CardLog.Shown("sbu.alert", "x", NOW, 0),
                    new CardLog.Shown("garden.pests", "Pests | 3", NOW - 30_000, 0),
                    new CardLog.Shown("everyday.clock", "12:00", NOW - 50_000, NOW - 4_000)),
            List.of(new AlertLog.Entry(NOW - 2_000, "garden.pests", "banner", "Pest!"),
                    new AlertLog.Entry(NOW - 3_000, "fishing.golden", "line", "Golden Fish soon"),
                    new AlertLog.Entry(NOW - 3_000, "combat.arachne", "sound", "ping"),
                    new AlertLog.Entry(NOW - 9_000, "", "chat", "Saved")));

    @Test
    void offersCardsThenAlertsOnceEachAndNotTheModsOwnPanels() {
        assertEquals(List.of(new NoteDraft.Topic("garden.pests", "Name of garden.pests"),
                        new NoteDraft.Topic("everyday.clock", "Name of everyday.clock"),
                        new NoteDraft.Topic("fishing.golden", "Golden Fish soon")),
                DRAFT.topics(id -> "Name of " + id));
    }

    @Test
    void aBusyHudDoesNotPushOutTheBannerJustSeen() {
        List<CardLog.Shown> cards = new java.util.ArrayList<>();
        for (int i = 0; i < 12; i++) {
            cards.add(new CardLog.Shown("card." + i, "x", NOW, 0));
        }
        NoteDraft busy = new NoteDraft(NOW, Map.of(), Map.of(), cards,
                List.of(new AlertLog.Entry(NOW - 40_000, "garden.pests", "banner", "Pests in plot 4")));
        List<NoteDraft.Topic> topics = busy.topics(id -> id);
        assertEquals(8, topics.size());
        assertEquals("card.0", topics.getFirst().id());
        assertEquals(new NoteDraft.Topic("garden.pests", "Pests in plot 4"), topics.getLast());
    }

    @Test
    void savesWhatTheToolReads() {
        JsonObject o = JsonParser.parseString(DRAFT.json("Pest timer outside the Garden", List.of("garden.pests"),
                Map.of("mod", "0.1.0"), List.of("== Summary =="), ZoneOffset.UTC)).getAsJsonObject();
        assertEquals(1, o.get("format").getAsInt());
        assertEquals("Pest timer outside the Garden", o.get("text").getAsString());
        assertEquals("garden.pests", o.getAsJsonArray("about").get(0).getAsString());
        assertEquals("2026-12-20 23:15:10", o.get("time").getAsString());
        assertEquals("hub", o.getAsJsonObject("where").get("island").getAsString());
        assertFalse(o.has("screen"));
        JsonObject clock = o.getAsJsonArray("cards").get(2).getAsJsonObject();
        assertEquals(50, clock.get("shown_seconds_ago").getAsInt());
        assertEquals(4, clock.get("hidden_seconds_ago").getAsInt());
        assertFalse(o.getAsJsonArray("cards").get(1).getAsJsonObject().has("hidden_seconds_ago"));
        assertEquals("garden.pests", o.getAsJsonArray("alerts").get(0).getAsJsonObject().get("feature").getAsString());
    }

    @Test
    void theFileIsNamedAfterTheMomentTheNoteStarted() {
        assertEquals("2026-12-20_23-15-10", DRAFT.fileName(ZoneOffset.UTC));
    }
}
