package io.github.maltenn.skyblockultimate.domain.sidebar;

import io.github.maltenn.skyblockultimate.api.skyblock.AreaChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;

/**
 * Reads purse, bits and area from the SkyBlock sidebar and publishes them as values and events.
 * It runs only when the sidebar actually changed, and only on SkyBlock.
 *
 * <p>The line formats below are from public knowledge of the sidebar and are not yet confirmed
 * against a recording from the live server; each has a pattern key so it can be corrected from
 * the data repository.
 */
public final class SidebarState {
    static final TextPattern PURSE = TextPattern.of(
            "sidebar.purse",
            "(?:Purse|Piggy): (?<coins>[\\d,]+)(?:\\.\\d+)?(?: \\(\\+[\\d,.]+\\))?",
            "Purse: 1,234,567", "Piggy: 950", "Purse: 1,234.5", "Purse: 20,100 (+100)");
    static final TextPattern BITS = TextPattern.of(
            "sidebar.bits",
            "Bits: (?<bits>[\\d,]+)(?: \\(\\+[\\d,]+\\))?",
            "Bits: 12,345", "Bits: 500 (+25)");
    static final TextPattern AREA = TextPattern.of(
            "sidebar.area",
            "[\u23E3\u0444] (?<area>.+)",
            "\u23E3 Village", "\u0444 Wizard Tower");

    private final Values values;
    private final SimpleEventBus events;
    private ValuePublisher<Long> purse;
    private ValuePublisher<Long> bits;
    private ValuePublisher<String> area;
    private Long lastPurse;
    private String lastArea;

    public SidebarState(Values values, SimpleEventBus events) {
        this.values = Objects.requireNonNull(values);
        this.events = Objects.requireNonNull(events);
    }

    /** Applies a changed sidebar. Call only while on SkyBlock. */
    public void accept(Facts.Scoreboard sidebar) {
        if (purse == null) {
            purse = values.publish(SkyblockValues.PURSE);
            bits = values.publish(SkyblockValues.BITS);
            area = values.publish(SkyblockValues.AREA);
        }
        Long newPurse = null;
        Long newBits = null;
        String newArea = null;
        for (GameText line : sidebar.lines()) {
            String text = line.plain().strip();
            Matcher matcher;
            if (newPurse == null && (matcher = PURSE.compiled().matcher(text)).matches()) {
                newPurse = number(matcher.group("coins"));
            } else if (newBits == null && (matcher = BITS.compiled().matcher(text)).matches()) {
                newBits = number(matcher.group("bits"));
            } else if (newArea == null && (matcher = AREA.compiled().matcher(text)).matches()) {
                newArea = matcher.group("area").strip();
            }
        }
        // A line that is missing this time (the sidebar flickers during events) keeps its last value.
        if (newBits != null) {
            bits.set(newBits);
        }
        if (newPurse != null && !newPurse.equals(lastPurse)) {
            Long previous = lastPurse;
            lastPurse = newPurse;
            purse.set(newPurse);
            if (previous != null) {
                events.post(new PurseChanged(previous, newPurse));
            }
        }
        if (newArea != null && !newArea.equals(lastArea)) {
            Optional<String> previous = Optional.ofNullable(lastArea);
            lastArea = newArea;
            area.set(newArea);
            events.post(new AreaChanged(previous, newArea));
        }
    }

    /** Forgets everything and withdraws the values: the player left SkyBlock. */
    public void leaveSkyblock() {
        if (purse != null) {
            purse.close();
            bits.close();
            area.close();
            purse = null;
            bits = null;
            area = null;
        }
        lastPurse = null;
        lastArea = null;
    }

    /** The area is per island: forget it when the island changes, keep purse and bits. */
    public void changeIsland() {
        lastArea = null;
        if (area != null) {
            area.clear();
        }
    }

    private static Long number(String digits) {
        try {
            return Long.parseLong(digits.replace(",", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
