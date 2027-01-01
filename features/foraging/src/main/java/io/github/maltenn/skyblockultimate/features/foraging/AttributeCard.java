package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.Map;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import static io.github.maltenn.skyblockultimate.features.foraging.AttributeEntry.ROMAN;
import static io.github.maltenn.skyblockultimate.features.foraging.WoodCard.number;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;
import java.util.stream.IntStream;

final class AttributeCard {
    private AttributeCard() {}

    static Element overview(AttributePlan plan, AttributeBook.Coverage coverage, long limit, long staleHours,
            String island, Map<Element, PanelPart> parts) {
        return overview(plan, coverage, limit, staleHours, island, parts, Optional.empty(), plan.ranked(), false);
    }

    static Element overview(AttributePlan plan, AttributeBook.Coverage coverage, long limit, long staleHours,
            String island, Map<Element, PanelPart> parts, Optional<CloakPlan> cloak, List<AttributePlan.Row> ranked,
            boolean cloakSort) {
        parts.clear();
        if (plan.all() == 0) return Element.EMPTY;
        String trailing = plan.maxed() > 0 ? plan.maxed() + "/" + plan.all() + " maxed"
                : plan.found() + "/" + plan.all() + " found";
        var header = Ui.header("Attributes", Ui.value(trailing));
        var lines = new ArrayList<Element>();
        String hint = hint(plan, coverage, staleHours, cloakSort);
        cloak.ifPresent(step -> lines.add(Ui.row("David's Cloak", reward(step, plan.market()))));
        if (plan.maxed() < plan.all() || cloakSort && !ranked.isEmpty()) {
            if (plan.levels() > 0) lines.add(Ui.row("Levels", grouped(plan.levels()) + "/" + grouped(plan.levelsMax())));
            if (plan.shardsToMax() > 0) {
                String coins = plan.costToMax() > 0 ? number(plan.costToMax()) + " coins"
                        + (plan.unpriced().isEmpty() ? "" : "+") + " · " : "";
                lines.add(Ui.row("To max", coins + number(plan.shardsToMax()) + " "
                        + Plural.of(plan.shardsToMax(), "shard")));
            }
            if (plan.ready() > 0) lines.add(Ui.row("Ready to level", plan.ready() + (plan.ready() == 1 ? " attribute" : " attributes"), Tone.SUCCESS));
            if (plan.coming() > 0) lines.add(Ui.row("On order", plan.coming() + (plan.coming() == 1 ? " level" : " levels"), Tone.SUCCESS));
            int count = 0;
            for (var row : ranked) {
                if (count++ >= limit || lines.size() >= (hint.isEmpty() ? 8 : 7)) break;
                var e = row.entry();
                String step = e.level() == 0 ? "Unlock" : row.maxed() ? "Maxed"
                        : ROMAN.get(e.level()) + "→" + ROMAN.get(e.level() + 1);
                var line = cloakSort ? Ui.row(e.shard() + " Shard", row.costNext() > 0 ? number(row.costNext()) : "Unlock")
                        : Ui.row(e.name(), step + purchase(row.buyNext(), row.costNext()));
                lines.add(line);
                parts.put(line, part(row, plan.market(), island));
            }
        }
        if (!hint.isEmpty()) lines.add(Ui.hint(hint));
        return Ui.card(header, lines);
    }

    private static String reward(CloakPlan step, boolean market) {
        var text = new StringJoiner(" · ");
        if (step.ready() > 0) text.add(step.ready() + " ready");
        if (step.hunting() > 0) text.add("Needs Hunting " + step.hunting());
        else if (step.buy() < 0) text.add(step.missing() + " more");
        else {
            int ordered = step.missing() - step.ready() - step.buy();
            if (ordered > 0) text.add(ordered + " ordered");
            if (step.buy() > 0) text.add(step.buy() + (market ? " to buy" : " to get"));
            if (step.coins() > 0) text.add(number(step.coins()) + (step.partial() ? "+" : ""));
            else if (step.partial()) text.add("No price");
        }
        return text.add("+" + step.sweep() + " Sweep").toString();
    }

    private static String grouped(long n) {
        return String.format(java.util.Locale.ROOT, "%,d", n);
    }

    /** Details beside the menu. A click opens the shard in the Bazaar, as the player would type it. */
    private static PanelPart part(AttributePlan.Row row, boolean market, String island) {
        return new PanelPart(Optional.empty(), !market || row.maxed() ? Optional.empty()
                : Optional.of(new MenuButtons.MenuButton("attribute_bazaar", "Bazaar", row.entry().id(),
                        "bz " + row.entry().shard() + " Shard", MenuButtons.State.NORMAL, false)),
                Optional.empty(), Optional.of(shift -> hover(row, island)));
    }

    private static String hint(AttributePlan p, AttributeBook.Coverage c, long staleHours, boolean cloakSort) {
        if (c.stale()) return "Open the Attribute Menu";
        if (c.read() < c.pages()) return c.read() + "/" + c.pages() + " pages read" + (c.filtered() ? " · clear the menu's filter" : "");
        if (c.filtered()) return "Clear the menu's filter to see all";
        if (!cloakSort && (c.advanced() == AttributeRead.Advanced.OFF || c.advanced() == AttributeRead.Advanced.LOCKED))
            return "Turn on Advanced Mode to see missing ones";
        if (p.maxed() == p.all()) return "";
        if (p.usingBox() && !p.boxRead()) return "Open your Hunting Box to count shards";
        if (p.usingBox() && p.boxMinutes() >= staleHours * 60) return "Hunting Box read " + p.boxMinutes() / 60 + "h ago";
        int missing = p.unpriced().size();
        if (!cloakSort && missing > 0) return "No price: " + p.unpriced().getFirst() + (missing > 1 ? " +" + (missing - 1) : "");
        return p.market() ? "" : "No Bazaar on this profile";
    }

    private static String purchase(long buy, long cost) {
        return buy <= 0 ? "" : " · " + buy + " to buy" + (cost > 0 ? " · " + number(cost) : "");
    }

    /** @param island where the player is, or null for no word on who drops the shard */
    static Element hover(AttributePlan.Row row, String island) {
        return hover(row, island, false);
    }

    /** @param ownMenu beside the attribute's own tooltip, which names kind, rarity and a full level itself */
    static Element hover(AttributePlan.Row row, String island, boolean ownMenu) {
        var e = row.entry();
        var lines = new ArrayList<Element>();
        if (!ownMenu) {
            e.category().ifPresent(category -> lines.add(Ui.hint(category)));
            e.rarity().ifPresent(r -> lines.add(Ui.row("Rarity", r.word())));
        }
        if (!e.syphonable()) lines.add(Ui.hint("Cannot be leveled with shards"));
        else if (e.maxed()) {
            if (!ownMenu) lines.add(Ui.hint("Maxed"));
        } else {
            if (e.need() > 0) {
                String stock = row.owned() >= 0 ? row.owned() + "/" + e.need() + " in box" : "" + e.need();
                lines.add(Ui.row("Next", stock + purchase(row.buyNext(), row.costNext()),
                        row.ready() ? Tone.SUCCESS : Tone.NEUTRAL));
            }
            if (e.toMax() > 0) lines.add(Ui.row("Max", e.toMax() + purchase(row.buyMax(), row.costMax())));
        }
        if (!e.maxed() && row.hunting() > 0) lines.add(Ui.row("Needs", "Hunting " + row.hunting(), Tone.WARNING));
        if (row.ordered() > 0) lines.add(Ui.row("On order", number(row.ordered())));
        if (row.unit() > 0 && !(ownMenu && e.maxed())) lines.add(Ui.row("Price", number(Math.round(row.unit())) + " coins each"));
        if (off(row)) lines.add(Ui.chip("Switched off", Tone.WARNING));
        if (island != null && !e.maxed()) lines.addAll(ShardCatalog.rows(e.id(), island, 3));
        if (lines.isEmpty()) return Element.EMPTY;
        String suffix = e.level() == 0 ? " · unlock" : e.level() > 0 ? " " + ROMAN.get(e.level()) : "";
        return Ui.card(Ui.header(e.name() + suffix), lines);
    }

    private static final OptionalInt OFF = OptionalInt.of(0x66FF5555);

    /** Unlocked and switched off by the player: it gives nothing. */
    private static boolean off(AttributePlan.Row row) {
        return row.entry().level() != 0 && !row.entry().enabled().orElse(true);
    }

    /** Level 0 to 10, without and with enough shards for the next: every mark but the switched-off ones. */
    private static final List<Optional<SlotDecoration>> MARKS = IntStream.range(0, 22)
            .mapToObj(i -> Optional.of(mark(i / 2, i % 2 == 1))).toList();

    private static SlotDecoration mark(int level, boolean ready) {
        return new SlotDecoration(Optional.of(Integer.toString(level)), 0xFFFFFF,
                ready ? OptionalInt.of(0x6943CE92) : OptionalInt.empty());
    }

    static Optional<SlotDecoration> mark(AttributePlan.Row row) {
        int level = row.entry().level();
        if (off(row)) return Optional.of(new SlotDecoration(
                level < 0 ? Optional.empty() : Optional.of(Integer.toString(level)), 0xFFFFFF, OFF));
        if (!row.entry().syphonable() || level < 0) return Optional.empty();
        return level > 10 ? Optional.of(mark(level, row.ready())) : MARKS.get(2 * level + (row.ready() ? 1 : 0));
    }
}
