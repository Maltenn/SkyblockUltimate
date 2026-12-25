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
    record Row(String name, PartyRole role, PartyRange.Mark mark, long distance) {
        Element element(boolean lootshare) {
            String roleText = switch (role) {
                case LEADER -> "lead";
                case MODERATOR -> "mod";
                case MEMBER -> "";
            };
            if (!lootshare) return Ui.row(name, roleText, Tone.NEUTRAL);
            String label = roleText.isEmpty() ? name : name + " · " + roleText;
            return switch (mark) {
                case IN -> Ui.row(label, distance + " m", Tone.SUCCESS);
                case EDGE -> Ui.row(label, distance + " m · edge", Tone.WARNING);
                case OUT -> Ui.row(label, distance + " m · too far", Tone.DANGER);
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
            rows.stream().sorted(Comparator.comparing((Row r) -> r.role() != PartyRole.LEADER)
                    .thenComparing(Row::mark).thenComparing(Row::name, String.CASE_INSENSITIVE_ORDER))
                    .limit(max).forEach(row -> lines.add(row.element(lootshare)));
            if (rows.size() > max) lines.add(Ui.hint("+" + (rows.size() - max) + " more"));
            return Ui.card(Ui.header("Party", Ui.value(size + (size == 1 ? " player" : " players"))), lines);
        }
    }

    static final ValueKey<View> VIEW = ValueKey.of("everyday.party.view", View.class);

    static HudWidget widget() {
        return HudWidget.builder("everyday.party").name("Party").rows(2).show(Show.WHEN_ACTIVE)
                .activity(VIEW).happening(v -> v.get(VIEW).isPresent())
                .content(v -> v.get(VIEW).map(View::content).orElse(Element.EMPTY))
                .preview(VIEW, new View(5, List.of(new Row("Alex", PartyRole.LEADER, IN, 12),
                        new Row("Bob", PartyRole.MODERATOR, EDGE, 28), new Row("Kim", PartyRole.MEMBER, OUT, 41),
                        new Row("Sam", PartyRole.MEMBER, AWAY, 0)), true, 8)).build();
    }
}
