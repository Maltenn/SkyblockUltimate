package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The moving light on an item's tooltip card. */
class CardEffectTest {
    private static final int GOLD = 0xFFAA00;

    private static List<String> header(CardEffect effect, int tier, float time) {
        DrawList list = new DrawList();
        effect.header(list, 10, 20, 100, 24, 20, GOLD, tier, time);
        var painter = new RecordingPainter();
        list.replay(painter);
        return painter.calls;
    }

    private static List<String> around(CardEffect effect, float time) {
        DrawList list = new DrawList();
        effect.around(list, 10, 20, 100, 80, GOLD, 3, time);
        var painter = new RecordingPainter();
        list.replay(painter);
        return painter.calls;
    }

    @Test
    void everyChoiceIsReadBackAndADamagedOneIsTheDefault() {
        for (CardEffect effect : CardEffect.values()) assertEquals(effect, CardEffect.of(effect.id()));
        assertEquals(CardEffect.EMBERS, CardEffect.of("sparkles"));
        assertEquals(CardEffect.EMBERS, CardEffect.of(""));
    }

    @Test
    void offDrawsNothingAndOnlyBurningLeavesTheCard() {
        for (CardEffect effect : CardEffect.values()) {
            assertEquals(effect == CardEffect.NONE, header(effect, 6, 1000).isEmpty(), effect.id());
            assertEquals(effect == CardEffect.BURNING, !around(effect, 1000).isEmpty(), effect.id());
        }
    }

    @Test
    void theLightStaysInTheHeaderForHours() {
        for (CardEffect effect : CardEffect.values()) {
            if (effect == CardEffect.NONE) continue;
            for (float time : new float[] {0, 333, 1e4f, 2e7f}) {
                List<String> calls = header(effect, 6, time);
                assertEquals("clip 10,20 100x24", calls.getFirst());
                assertEquals("unclip", calls.getLast());
                for (String c : calls) assertFalse(c.contains("NaN"), effect.id() + " at " + time + ": " + c);
            }
        }
    }

    @Test
    void rarerItemsGlowMoreAndTheEmbersMove() {
        assertTrue(header(CardEffect.EMBERS, 6, 1000).size() > header(CardEffect.EMBERS, 0, 1000).size());
        assertEquals(header(CardEffect.EMBERS, 6, 1000), header(CardEffect.EMBERS, 60, 1000), "a tier nobody knows yet");
        assertEquals(header(CardEffect.EMBERS, 3, 1000), header(CardEffect.EMBERS, 3, 1000));
        assertFalse(header(CardEffect.EMBERS, 3, 1000).equals(header(CardEffect.EMBERS, 3, 1500)));
    }
}
