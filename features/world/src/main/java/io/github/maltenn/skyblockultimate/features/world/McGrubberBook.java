package io.github.maltenn.skyblockultimate.features.world;

import java.util.LinkedHashSet;
import java.util.Map;

final class McGrubberBook {
    enum Source { UNKNOWN, ORB, MOTES, CHAT, MENU, OVERRIDE }

    /** What an orb gives without a burger, and what each burger adds. Source: Skyblocker McGrubberUpdater.java 2ba8ff9 */
    private static final int ORB_BASE = 25, ORB_STEP = 40;

    private final LinkedHashSet<String> orbs = new LinkedHashSet<>();
    private Source automatic = Source.UNKNOWN;
    private int count = -1;
    private int percent = -1;
    private int pin = -1;

    int stacks() { return pin >= 0 ? pin : count; }
    Source source() { return pin >= 0 ? Source.OVERRIDE : automatic; }
    int percent() { return percent; }
    int left() { return 5 - stacks(); }
    int riftSecondsGained() { return 12 * stacks(); }
    int riftSecondsLeft() { return 12 * left(); }
    int motesPercent() { return 5 * stacks(); }
    void override(int value) { pin = Math.clamp(value, -1, 5); }

    String hint() {
        return switch (source()) {
            case UNKNOWN -> "Open Consumable Items in /sblevels to read it";
            case ORB -> "Read from an orb";
            case MOTES -> "Read from Motes";
            case CHAT -> "Read from chat";
            case MENU -> "From Consumable Items" + (percent % 20 == 0 ? "" : " · " + percent + "% total");
            case OVERRIDE -> "Set by you";
        };
    }

    boolean menu(int progress) {
        return read(Source.MENU, progress / 20, progress);
    }

    boolean chat(int stacks) {
        return read(Source.CHAT, stacks, -1);
    }

    boolean motes(double bonus) {
        long nearest = Math.round(bonus / 5);
        return nearest >= 0 && nearest <= 5 && Math.abs(bonus - nearest * 5) <= 0.75
                && read(Source.MOTES, (int) nearest, -1);
    }

    private boolean read(Source source, int value, int progress) {
        if (source.compareTo(source()) < 0) return false;
        automatic = source;
        count = Math.clamp(value, 0, 5);
        percent = progress;
        return true;
    }

    /** Beside a count from chat or the menu the orb is written down; without a better source it tells the count. */
    boolean orb(double amount) {
        if (amount == 10) return false;
        String text = amount == (long) amount ? Long.toString((long) amount) : Double.toString(amount);
        if (automatic == Source.CHAT || automatic == Source.MENU) {
            if (pin >= 0) return false;
            remember(text + "@" + count);
            return true;
        }
        int told = burgers(text, amount);
        return told >= 0 && read(Source.ORB, told, -1);
    }

    /** What was seen beside a known count wins. The formula answers only while nothing seen speaks against it. */
    private int burgers(String text, double amount) {
        int seen = -1;
        boolean differs = false;
        for (String pair : orbs) {
            int at = pair.lastIndexOf('@');
            try {
                int burgers = Integer.parseInt(pair.substring(at + 1));
                if (pair.substring(0, Math.max(0, at)).equals(text)) seen = burgers;
                else differs |= Double.parseDouble(pair.substring(0, Math.max(0, at))) != ORB_BASE + ORB_STEP * burgers;
            } catch (NumberFormatException ignored) {
                // A damaged save says nothing.
            }
        }
        if (seen >= 0) return seen;
        double steps = (amount - ORB_BASE) / ORB_STEP;
        return differs || steps != Math.rint(steps) || steps < 0 || steps > 5 ? -1 : (int) steps;
    }

    private void remember(String pair) {
        orbs.addLast(pair);
        if (orbs.size() > 8) orbs.removeFirst();
    }

    Map<String, String> labels() {
        return Map.of("stacks", Integer.toString(count), "source", automatic.name(),
                "percent", Integer.toString(percent), "orb_seen", String.join(",", orbs));
    }

    static McGrubberBook restore(Map<String, String> labels) {
        var book = new McGrubberBook();
        for (String pair : labels.getOrDefault("orb_seen", "").split(","))
            if (!pair.isEmpty()) book.remember(pair);
        try {
            Source source = Source.valueOf(labels.getOrDefault("source", "UNKNOWN"));
            int count = Integer.parseInt(labels.getOrDefault("stacks", "-1"));
            int percent = Integer.parseInt(labels.getOrDefault("percent", "-1"));
            if (source == Source.MENU && percent >= 0) book.menu(percent);
            else if ((source == Source.CHAT || source == Source.MOTES || source == Source.ORB) && count >= 0 && count <= 5)
                book.read(source, count, -1);
        } catch (IllegalArgumentException ignored) {
            // Invalid labels leave the count unknown.
        }
        return book;
    }
}
