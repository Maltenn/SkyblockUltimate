package io.github.maltenn.skyblockultimate.core.dialogue;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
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
 * <p>Whoever takes commissions never opens the box (Marc, 2026-12-30: "the player will know they can turn in their
 * commissions"): the King, the Emissaries in the mines, and Queen Mismyla on the phone.
 *
 * <p>Pure state over the clock of the dialogue box.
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
    /** A question of the NPC the player talks with comes within this time, also after a menu. */
    static final double MET_MS = 60_000;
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
    private String met = "";
    private double metAt = Double.NEGATIVE_INFINITY;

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
     * @param island where the player is, as an id of {@link Islands}
     */
    public boolean hears(String who, String text, boolean showing, String island, double now) {
        if (takesCommissions(who, text, island)) return false;
        boolean goesOn = who.equals(partner) && (showing || now - partnerAt <= NpcDialogue.CONTINUE_MS);
        if (!goesOn && now - answeredAt > ANSWER_MS && !calls(text, now) && !clickedOn(who, now)) return false;
        partner = met = who;
        partnerAt = metAt = now;
        return true;
    }

    /**
     * Whether the player talks with this NPC, so that a question of theirs may use the number keys. True also after a
     * menu of theirs, but not once the player does something else.
     *
     * @param who the name, or empty when the question names nobody
     */
    public boolean with(String who, double now) {
        return now - metAt <= MET_MS && (who.isEmpty() || who.equals(met)) || now - answeredAt <= ANSWER_MS
                || now - clickedAt <= CLICK_MS && (who.isEmpty() ? used : clickedOn(who, now));
    }

    /** King Yolkar in the Hollows wants an egg, and Emissaries on the Garden are visitors: those do talk. */
    private static boolean takesCommissions(String who, String text, String island) {
        boolean mines = island.equals("dwarven_mines");
        return mines && who.startsWith("King ")
                || (mines || island.equals("crystal_hollows")) && who.startsWith("Emissary ")
                || who.equals("Queen Mismyla") && text.strip().startsWith(PHONE);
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

    /**
     * The talk is over for the player: a menu opened, they closed the box or do something else. What the NPC still says
     * stays in chat, until the player speaks to somebody again.
     */
    public void over() {
        clicked = List::of;
        clickedAt = answeredAt = rangAt = partnerAt = Double.NEGATIVE_INFINITY;
        partner = "";
    }

    /** Forgets everything: another server, or the player fights or walks off. */
    public void reset() {
        over();
        metAt = Double.NEGATIVE_INFINITY;
        met = "";
    }
}
