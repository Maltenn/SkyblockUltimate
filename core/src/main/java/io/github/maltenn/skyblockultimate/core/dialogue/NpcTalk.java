package io.github.maltenn.skyblockultimate.core.dialogue;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Whether an NPC's line is said to this player, or to everybody around (Marc, 2026-12-29: Don Expresso "shouldn't open
 * a text box when he sends his messages to everyone in the lobby"). The game marks both the same way, so the
 * player's own doing decides: the NPC they clicked, the answer they gave in chat, the Abiphone that rings. What such an
 * NPC says next belongs to it, until they pause. Everything else stays in chat only. No list of names.
 *
 * <p>Pure state over the clock of the dialogue box, which stands still while a screen is open.
 */
public final class NpcTalk {
    /** An NPC the player clicked begins to talk within this time. */
    static final double CLICK_MS = 5_000;
    /** The same for a click on somebody whose name tag is another one or none: an NPC answers at once. */
    static final double UNNAMED_MS = 1_500;
    /** After an answer in chat, or a ring of the Abiphone, somebody speaks within this time. */
    static final double ANSWER_MS = 5_000;
    /** A call the player let ring for a while, for lines that say they come over the phone. */
    static final double CALL_MS = 60_000;
    private static final String PHONE = "✆";
    /** The level in the name tag of a mob: a click on one is a fight. */
    private static final String MOB = "[Lv";

    private Supplier<? extends Collection<String>> clicked = List::of;
    private double clickedAt = Double.NEGATIVE_INFINITY;
    private boolean used;
    private double answeredAt = Double.NEGATIVE_INFINITY;
    private double rangAt = Double.NEGATIVE_INFINITY;
    private String partner = "";
    private double partnerAt = Double.NEGATIVE_INFINITY;

    /**
     * The player clicked somebody.
     *
     * @param names the name tags at that place, read only when a line comes
     * @param use the use button; an attack counts only on the NPC whose name the line has
     */
    public void clicked(Supplier<? extends Collection<String>> names, boolean use, double now) {
        clicked = names;
        used = use;
        clickedAt = now;
    }

    /** The player picked one of the answers in chat. */
    public void answered(double now) {
        answeredAt = now;
    }

    /** The Abiphone rings, for a call of the player's or to them. */
    public void rang(double now) {
        rangAt = now;
    }

    /**
     * One NPC line. True when it is said to the player.
     *
     * @param showing the box shows this NPC now
     */
    public boolean hears(String who, String text, boolean showing, double now) {
        boolean goesOn = who.equals(partner) && (showing || now - partnerAt <= NpcDialogue.CONTINUE_MS);
        if (!goesOn && now - answeredAt > ANSWER_MS && !calls(text, now) && !clickedOn(who, now)) return false;
        partner = who;
        partnerAt = now;
        return true;
    }

    private boolean calls(String text, double now) {
        return now - rangAt <= (text.strip().startsWith(PHONE) ? CALL_MS : ANSWER_MS);
    }

    private boolean clickedOn(String who, double now) {
        if (now - clickedAt > CLICK_MS) return false;
        var names = clicked.get();
        if (names.stream().anyMatch(name -> same(name, who))) return true;
        return used && now - clickedAt <= UNNAMED_MS && names.stream().noneMatch(name -> name.contains(MOB));
    }

    /** "Maddox the Slayer" over his head is "Maddox" in chat. */
    private static boolean same(String tag, String who) {
        String a = tag.strip().toLowerCase(Locale.ROOT), b = who.strip().toLowerCase(Locale.ROOT);
        return a.equals(b) || a.startsWith(b + " ") || b.startsWith(a + " ") && !a.isEmpty();
    }

    /** Forgets everything, for another server. */
    public void reset() {
        clicked = List::of;
        clickedAt = answeredAt = rangAt = partnerAt = Double.NEGATIVE_INFINITY;
        partner = "";
    }
}
