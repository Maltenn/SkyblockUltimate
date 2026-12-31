package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyRole;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static io.github.maltenn.skyblockultimate.features.everyday.PartyRange.Mark.*;

final class PartyCard {
    record Row(String name, PartyRole role, PartyRange.Mark mark, long distance, PartyNeeds.Need need) {
        Row(String name, PartyRole role, PartyRange.Mark mark, long distance) {
            this(name, role, mark, distance, PartyNeeds.Need.NONE);
        }

        Element element(boolean lootshare) {
            String roleText = switch (role) {
                case LEADER -> "lead";
                case MODERATOR -> "mod";
                case MEMBER -> "";
            };
            String label = roleText.isEmpty() ? name : name + " · " + roleText;
            switch (need) {
                case OFFLINE: return Ui.row(label, "offline", Tone.DANGER);
                case MISSING: return Ui.row(label, "not here", Tone.WARNING);
                case FAR: return Ui.row(label, mark == OUT ? distance + " m · too far" : "too far", Tone.WARNING);
                default: break;
            }
            if (!lootshare) return Ui.row(name, roleText, Tone.NEUTRAL);
            // A warning color alone brings a card up, so only somebody who needs help gets one.
            return switch (mark) {
                case IN -> Ui.row(label, distance + " m");
                case EDGE -> Ui.row(label, distance + " m · edge");
                case OUT -> Ui.row(label, distance + " m · too far");
                case UNSEEN -> Ui.row(label, "here", Tone.NEUTRAL);
                case AWAY -> Ui.row(label, "away", Tone.NEUTRAL);
            };
        }
    }

    record View(int size, List<Row> rows, boolean lootshare, long max) {
        View {
            rows = List.copyOf(rows);
        }

        Element content() {
            var lines = new ArrayList<Element>();
            int shown = Ui.shown(rows.size(), (int) max);
            rows.stream().sorted(Comparator.comparing(Row::need).thenComparing((Row r) -> r.role() != PartyRole.LEADER)
                    .thenComparing(Row::mark).thenComparing(Row::name, String.CASE_INSENSITIVE_ORDER))
                    .limit(shown).forEach(row -> lines.add(row.element(lootshare)));
            if (rows.size() > shown) lines.add(Ui.hint("+" + (rows.size() - shown) + " more"));
            return Ui.card(Ui.header("Party", Ui.value(size + (size == 1 ? " player" : " players"))), lines);
        }
    }

    static final ValueKey<View> VIEW = ValueKey.of("everyday.party.view", View.class);

    /** How many need help now, see {@link PartyNeeds}. */
    static final ValueKey<Long> NEEDS = ValueKey.of("party.needs_help", Long.class);

    /** Up only while someone needs help. Set to Always in the HUD editor it shows the whole party. */
    static HudWidget widget() {
        return HudWidget.builder("everyday.party").hiddenByDefault().name("Party").rows(2).show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(VIEW).isPresent() && v.get(NEEDS).orElse(0L) > 0)
                .content(v -> v.get(VIEW).map(View::content).orElse(Element.EMPTY))
                .preview(NEEDS, 1L)
                .preview(VIEW, new View(5, List.of(new Row("Alex", PartyRole.LEADER, IN, 12),
                        new Row("Bob", PartyRole.MODERATOR, EDGE, 28), new Row("Kim", PartyRole.MEMBER, OUT, 41, PartyNeeds.Need.FAR),
                        new Row("Sam", PartyRole.MEMBER, AWAY, 0)), true, 8)).build();
    }
}
