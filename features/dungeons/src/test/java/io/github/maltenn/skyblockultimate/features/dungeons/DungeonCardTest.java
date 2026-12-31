package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The one dungeon card through a run: only what matters at that moment. */
class DungeonCardTest {
    private final Map<ValueKey<?>, Object> values = new HashMap<>();
    private final ValueReader reader = new ValueReader() {
        @Override
        @SuppressWarnings("unchecked")
        public <T> Optional<T> get(ValueKey<T> key) {
            return Optional.ofNullable((T) values.get(key));
        }
    };

    private String card() {
        return DungeonRun.content(reader).toString();
    }

    private void clearing() {
        values.put(DungeonCard.HOST, true);
        values.put(DungeonRun.FLOOR, "F7");
        values.put(DungeonRun.SECONDS, 108L);
        values.put(DungeonRun.SCORE, 118L);
        values.put(DungeonRun.RANK, "C");
        values.put(DungeonRun.SECRETS_NEEDED, 37L);
        values.put(DungeonRun.CRYPTS, 0L);
        values.put(DungeonRun.DEATHS, 0L);
        values.put(DungeonRun.PUZZLES, "0/2");
    }

    @Test
    void nothingInTheStartRoom() {
        values.put(DungeonRun.FLOOR, "F7");
        values.put(DungeonRun.SECONDS, 0L);
        values.put(DungeonRun.SCORE, 100L);
        assertSame(Element.EMPTY, DungeonRun.content(reader));
    }

    /** A warning value holds a card up while nothing changes: the step below ❸ would pin it for the whole fight. */
    @Test
    void aShortMilestoneDoesNotHoldTheCardUpInTheBoss() {
        clearing();
        values.put(DungeonCard.STAGE, "boss");
        values.put(ClassMilestone.STEP, 2L);
        values.put(ClassMilestone.CARD, new MilestoneCard(2, false, DungeonClass.MAGE, 15_000_000L, false, true, false, null, null, null));
        assertTrue(card().contains("Milestone "), card());
        assertFalse(io.github.maltenn.skyblockultimate.core.ui.ElementLayout.warns(DungeonRun.content(reader)));
    }

    @Test
    void clearingShowsWhatCanStillRaiseTheScore() {
        clearing();
        String card = card();
        for (String part : new String[] {"118 C", "37 more", "Crypts ", "0/5", "Puzzles ", "0/2"}) {
            assertTrue(card.contains(part), part);
        }
        assertFalse(card.contains("Deaths"));
        assertFalse(card.contains("Catacombs") || card.contains("1m 48s"), "the scoreboard says the floor and the time");
        values.put(HudWidget.EXPANDED, true);
        assertTrue(card().contains("Catacombs F7") && card().contains("1m 48s"), card());
        values.remove(HudWidget.EXPANDED);
        values.put(DungeonRun.CRYPTS, 5L);
        values.put(DungeonRun.PUZZLES, "2/2");
        values.put(DungeonRun.DEATHS, 1L);
        card = card();
        assertFalse(card.contains("Crypts") || card.contains("Puzzles"), "full facts leave");
        assertTrue(card.contains("Deaths"));
    }

    @Test
    void aPartJoinsWhileItHasSomethingToSayAndDrawsNoSecondCard() {
        clearing();
        var simon = new SimonSays.Card("Stage 3/5", "B3 · A1", "Press 2/3", Tone.ACCENT);
        assertFalse(card().contains("Simon Says"));
        values.put(SimonSays.CARD, simon);
        assertTrue(card().contains("Simon Says") && card().contains("Press 2/3"));
        assertSame(Element.EMPTY, DungeonCard.alone(reader, ignored -> simon.render()));
        assertSame(Element.EMPTY, DungeonCard.alone(reader, ignored -> {
            throw new AssertionError("Hidden card was built");
        }));
        values.remove(DungeonCard.HOST);
        assertSame(Ui.card(Ui.line("x")).getClass(), DungeonCard.alone(reader, ignored -> simon.render()).getClass());
    }

    @Test
    void theBossRoomsShareTheCard() {
        clearing();
        values.put(DungeonCard.STAGE, "boss");
        put(GoldorTasks.CARD, GoldorCard.preview());
        String goldor = card();
        assertTrue(goldor.contains("Section 2/4") && goldor.contains("Term "), goldor);
        assertFalse(goldor.contains("Nearest"), "the mark in the world shows it");
        values.remove(GoldorTasks.CARD);
        put(Guardians.CARD, GuardianCard.PREVIEW);
        assertTrue(card().contains("Hold Laser"), card());
        values.remove(Guardians.CARD);
        put(Terracotta.CARD, new Terracotta.Card(48, null, 3, "4.2s", false, true));
        assertTrue(card().contains("Next in"), card());
    }

    private <T> void put(ValueKey<T> key, T value) {
        values.put(key, value);
    }

    @Test
    void theBossRoomDropsWhatNoLongerCounts() {
        clearing();
        values.put(DungeonCard.BLOOD_DONE, true);
        assertTrue(card().contains("Blood done"));
        values.put(DungeonCard.STAGE, "boss");
        String card = card();
        assertFalse(card.contains("Secrets") || card.contains("Crypts") || card.contains("Puzzles")
                || card.contains("Blood done"));
        assertTrue(card.contains("118 C"));
    }
}
