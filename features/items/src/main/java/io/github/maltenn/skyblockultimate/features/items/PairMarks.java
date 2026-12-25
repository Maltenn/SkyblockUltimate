package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

final class PairMarks {
    static final int READY = 0x603adf86;
    static final int PAIR = 0x403adf86;
    static final int SINGLE = 0x40ffaa00;
    static final int POWER = 0x4055ffff;
    static final int DIM = 0x60000000;

    record Options(boolean marks, boolean letters, boolean matchHint, boolean dimCollected) {}

    private PairMarks() {}

    static Map<Integer, SlotDecoration> marks(PairBoard board, Options options, PairWorth worth) {
        var beyond = worth.beyond(board);
        var result = new HashMap<Integer, SlotDecoration>();
        Card ready = options.matchHint() ? board.matchReady().orElse(null) : null;
        for (Card card : board.cards()) {
            int slot = card.slot();
            if (!board.hidden(slot)) {
                // All experience cards are the same dye, so the amount is the only way to tell them apart.
                long xp = options.letters() ? worth.of(card).xp() : 0;
                if (xp > 0) result.put(slot, SlotDecoration.text(Format.shortNumber(xp), SlotText.GOLD));
                if (options.marks() && options.dimCollected() && board.collected(slot)) {
                    result.put(slot, SlotDecoration.highlight(DIM));
                }
                continue;
            }
            boolean paired = !beyond.contains(slot) && board.partner(slot).filter(board::hidden).isPresent();
            int tint = card == ready ? READY : card.powerup() ? POWER : paired ? PAIR : SINGLE;
            int color = card == ready ? SlotText.WHITE : paired ? SlotText.GREEN : SlotText.GOLD;
            String text = options.letters() ? board.letter(slot) : card == ready ? "!" : "";
            if (options.marks() || !text.isEmpty()) {
                result.put(slot, new SlotDecoration(text.isEmpty() ? Optional.empty() : Optional.of(text), color,
                        options.marks() ? OptionalInt.of(tint) : OptionalInt.empty()));
            }
        }
        return Map.copyOf(result);
    }
}
