package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Objects;

/**
 * The price at the foot of an item's tooltip: one amount, named by its label, and what Shift shows.
 * Only one card is shown per tooltip: an {@link #estimate} wins over a plain price.
 *
 * @param label what the amount is, for example {@code Lowest BIN} or {@code Est. value}
 * @param coins the amount, in whole coins
 * @param tag one or two words of context beside the amount ({@code rough}, {@code x64}), or empty
 * @param estimate whether the rows add up to the amount: Shift then shows them in place of the lore
 * @param rows what Shift shows, in order
 * @param quiet less important amounts under the rows, such as the raw cost
 * @param notes short sentences under those: why an estimate is rough, what has no price
 */
@Experimental
public record PriceCard(String label, double coins, String tag, boolean estimate, List<Row> rows, List<Row> quiet,
                        List<String> notes) {
    public PriceCard {
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(tag, "tag");
        rows = List.copyOf(rows);
        quiet = List.copyOf(quiet);
        notes = List.copyOf(notes);
    }

    /**
     * One amount under a name.
     *
     * @param detail a few words on what it covers ({@code 10 hot, 5 fuming}), or empty
     * @param added whether the amount adds to a total, drawn with a plus sign
     */
    @Experimental
    public record Row(String label, String detail, double coins, boolean added) {
        public Row {
            Objects.requireNonNull(label, "label");
            Objects.requireNonNull(detail, "detail");
        }
    }
}
