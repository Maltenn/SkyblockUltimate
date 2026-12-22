package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import java.util.List;

/**
 * How many lines the closed chat shows so its panel stays under the HUD cards above it. On a small
 * window the full chat reached the third card on the left. Older lines are still there when the chat
 * is opened.
 */
final class ChatRoom {
    /** The chat never gets shorter than this for a card: a card further down was put on the chat. */
    static final int LEAST = 3;
    /** The chat panel's own edge above its top line, and a little air. */
    private static final float GAP = 4;

    private ChatRoom() {
    }

    /**
     * @param wanted the player's number of lines
     * @param bottom the bottom of the newest line, in GUI pixels
     * @param right how far right the chat reaches
     * @param line one line's height on the screen
     * @param cards the HUD cards, in GUI pixels
     */
    static int lines(int wanted, float bottom, float right, float line, List<Rect> cards) {
        int lines = wanted;
        for (int i = 0; i < cards.size(); i++) {
            Rect card = cards.get(i);
            if (card.width() <= 0 || card.height() <= 0 || card.x() >= right) {
                continue;
            }
            int fit = (int) Math.floor((bottom - GAP - card.bottom()) / line);
            if (fit >= LEAST) {
                lines = Math.min(lines, fit);
            }
        }
        return lines;
    }
}
