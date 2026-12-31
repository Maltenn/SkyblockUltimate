package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * The one dungeon card (Marc, rounds 12 to 15: "make sure anything needed at a given time is on the
 * screen at that time. Otherwise, it shouldn't be there"). It carries the floor, the time and the
 * score all run long, what can still raise the score while it can, and under a line what you are
 * doing right now: the blood room, a puzzle's answer, a device, the real Livid. Those parts are the
 * other dungeon features' own cards; each joins while it has something to say and keeps its switch.
 * While this card shows, they do not draw a second one.
 */
final class DungeonCard {
    /** Present while the score card is on in the HUD and therefore hosts the parts. */
    static final ValueKey<Boolean> HOST = ValueKey.of("dungeon.card_host", Boolean.class);
    /** What stage the run is in: clearing, boss or done. */
    static final ValueKey<String> STAGE = ValueKey.of("dungeon.stage", String.class);
    /** Whether the Watcher let everyone go; stays until the run ends. */
    static final ValueKey<Boolean> BLOOD_DONE = ValueKey.of("dungeon.blood_done", Boolean.class);

    /** The parts, the most urgent first. A part returns {@link Element#EMPTY} when it has nothing to say. */
    private static final List<Function<ValueReader, Element>> PARTS = List.of(
            v -> v.get(LividFinder.CARD).map(LividFinder.Card::render).orElse(Element.EMPTY),
            SpiritBear::part,
            v -> v.get(SimonSays.CARD).map(SimonSays.Card::render).orElse(Element.EMPTY),
            v -> v.get(ArrowAlign.CARD).map(ArrowAlign.Card::render).orElse(Element.EMPTY),
            v -> v.get(Devices.CARD).map(Devices.Card::render).orElse(Element.EMPTY),
            GoldorTasks::part, Guardians::content, Terracotta::content,
            Boulder::part, WaterBoardSolver::part, CreeperBeams::part, SilverfishPath::part, TeleportMaze::part,
            v -> v.get(IceFill.CARD).map(IceFill.Card::render).orElse(Element.EMPTY),
            v -> v.get(Quiz.CARD).map(Quiz.Card::render).orElse(Element.EMPTY),
            v -> v.get(BloodCamp.CARD).filter(c -> !c.status().equals("done")).map(c -> c.render(v.get(HudWidget.EXPANDED).orElse(false))).orElse(Element.EMPTY));

    private DungeonCard() {
    }

    /** A part's own card: nothing while the score card already shows it. */
    static Element alone(ValueReader values, Function<ValueReader, Element> card) {
        return values.get(HOST).orElse(false) ? Element.EMPTY : card.apply(values);
    }

    /** The parts that have something to say now, as lines for the card, each under a hairline. */
    static List<Element> now(ValueReader values) {
        List<Element> out = new ArrayList<>();
        for (var part : PARTS) {
            if (part.apply(values) instanceof Element.Box box && box.child() instanceof Element.Flow flow) {
                out.addAll(flow.children());
            }
        }
        return out;
    }

    /**
     * What a puzzle or device says: its name with how far it is, and under it the one thing to do now.
     * It stands plain while it is sure and turns amber when it is not, so no badge repeats it. An empty text leaves its place out.
     */
    static Element step(String name, String progress, String now, Tone tone) {
        return Ui.card(progress.isEmpty() ? Ui.header(name) : Ui.header(name, Ui.value(progress)),
                now.isEmpty() ? List.of() : List.of(Ui.value(now, plain(tone))));
    }

    /** A sure step is an ordinary value: colour is kept for doubt, trouble and done. */
    static Tone plain(Tone tone) {
        return tone == Tone.ACCENT ? Tone.NEUTRAL : tone;
    }

    /** Small facts side by side: what can still raise the score, and what went wrong. */
    static Element facts(ValueReader values, boolean boss) {
        List<Element> out = new ArrayList<>();
        if (!boss) {
            values.get(DungeonRun.CRYPTS).filter(n -> n < 5).ifPresent(n -> out.add(fact("Crypts ",
                    n + "/5" + values.get(Crypts.HINT).map(h -> " · " + h).orElse(""), Tone.NEUTRAL)));
            values.get(DungeonRun.PUZZLES).filter(DungeonCard::open).ifPresent(p -> out.add(fact("Puzzles ", p, Tone.NEUTRAL)));
            if (values.get(DungeonSpecial.MIMIC_STATE).orElse("").equals("open")) {
                out.add(fact("Mimic ", "alive", values.get(DungeonSpecial.MISSING).orElse(false) ? Tone.WARNING : Tone.NEUTRAL));
            }
        }
        values.get(DungeonRun.DEATHS).filter(n -> n > 0).ifPresent(n -> out.add(fact("Deaths ", n.toString(), Tone.DANGER)));
        values.get(ClassMilestone.STEP).filter(n -> n < 3 && boss).flatMap(n -> values.get(ClassMilestone.CARD))
                // No warning tone: it would hold the card up for the whole fight, and the line at the portal said it.
                .ifPresent(c -> out.add(fact("Milestone ", c.glyph(), Tone.NEUTRAL)));
        if (!boss && values.get(BLOOD_DONE).orElse(false)) {
            out.add(fact("", "Blood done", Tone.SUCCESS));
        }
        return out.isEmpty() ? Element.EMPTY : new Element.Flow(true, out, 7, Align.CENTER);
    }

    private static Element fact(String label, String value, Tone tone) {
        return Ui.flat(Span.of(label, ThemeTokens.HUD_LABEL), Span.of(value, tone.text()));
    }

    /** {@code 1/2} is open, {@code 2/2} is not. */
    static boolean open(String done) {
        int slash = done.indexOf('/');
        return slash < 0 || !done.substring(0, slash).equals(done.substring(slash + 1));
    }
}
