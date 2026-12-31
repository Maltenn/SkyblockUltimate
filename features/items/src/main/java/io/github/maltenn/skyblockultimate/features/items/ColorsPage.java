package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Element.ItemIcon;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.ColorStock.Piece;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** The page behind {@code /sbu colors}: rare armor colors the player has, Seymour's pieces, and what a palette still lacks. */
final class ColorsPage implements RankedPage {
    private static final int LOOK = 20, MATES = 4;
    private static final List<ColorVerdict> KINDS = List.of(ColorVerdict.GLITCHED, ColorVerdict.CRYSTAL, ColorVerdict.FAIRY,
            ColorVerdict.SPOOK, ColorVerdict.EXOTIC);
    private static final List<ColorVerdict> PALETTES = List.of(ColorVerdict.CRYSTAL, ColorVerdict.FAIRY, ColorVerdict.SPOOK);
    private static final List<String> SEYMOUR = List.of("Velvet Top Hat", "Cashmere Jacket", "Satin Trousers", "Oxford Shoes");
    private static final String PALETTE = "color:";

    private final ColorStock stock;
    private final Supplier<NamedColors> named;
    private final InstantSource clock;
    private final LongSupplier stale;
    private final Consumer<String> copy;
    private int ticks;

    /** @param named asked each time: the item list can arrive while the page is open */
    ColorsPage(ColorStock stock, Supplier<NamedColors> named, InstantSource clock, LongSupplier stale, Consumer<String> copy) {
        this.stock = stock;
        this.named = named;
        this.clock = clock;
        this.stale = stale;
        this.copy = copy;
        stock.look();
    }

    @Override public String title() { return "Armor colors"; }

    @Override public List<String> tabs() { return List.of("Rare", "Seymour", "To collect"); }

    @Override
    public int startTab() {
        return stock.pieces().stream().anyMatch(piece -> !piece.seymour()) ? 0 : stock.pieces().isEmpty() ? 2 : 1;
    }

    @Override
    public long version() {
        if (++ticks % LOOK == 0) stock.look();
        return stock.version();
    }

    @Override
    public String facts() {
        long seymour = stock.pieces().stream().filter(Piece::seymour).count(), rare = stock.pieces().size() - seymour;
        return rare + " rare" + (seymour > 0 ? " · " + seymour + " from Seymour" : "");
    }

    @Override
    public List<Element> summary() {
        var all = new ArrayList<Element>();
        if (!stock.ready()) all.add(Ui.hint("The item list is not loaded yet, so rare colors are not known"));
        int unseen = stock.neverOpened();
        if (unseen > 0) all.add(Ui.hint(unseen + (unseen == 1 ? " storage page" : " storage pages") + " never opened"));
        if (stock.ready() && stock.unknown() > 0) {
            all.add(Ui.hint(stock.unknown() + " more with a color, but their usual one is not known"));
        }
        return all;
    }

    @Override
    public List<Row> rows(int tab) {
        var rows = new ArrayList<Row>();
        if (tab == 0) {
            for (var kind : KINDS) stock.pieces().stream().filter(piece -> !piece.seymour() && piece.verdict() == kind)
                    .sorted(Comparator.comparing(Piece::name).thenComparing(Piece::rgb).thenComparing(Piece::row))
                    .forEach(piece -> rows.add(row(piece, near(piece.rgb()), kind.label)));
        } else if (tab == 1) {
            for (String id : ColorVerdict.SEYMOUR) {
                var same = stock.pieces().stream().filter(piece -> piece.id().equals(id)).toList();
                same.stream().sorted(Comparator.comparingDouble((Piece piece) -> closest(piece.rgb()).distance()).thenComparing(Piece::rgb)
                        .thenComparing(Piece::row)).forEach(piece -> rows.add(row(piece,
                                same.stream().anyMatch(other -> other != piece && other.rgb() == piece.rgb()) || piece.count() > 1
                                        ? "Duplicate" : near(piece.rgb()), SEYMOUR.get(ColorVerdict.SEYMOUR.indexOf(id)))));
            }
        } else {
            for (var kind : PALETTES) {
                var owned = stock.owned(kind);
                String heading = kind.label + " " + owned.size() + " of " + kind.palette().size();
                for (int rgb : ColorStock.byLight(kind.palette())) rows.add(color(kind, rgb, heading));
            }
        }
        return rows;
    }

    private Row row(Piece piece, String note, String group) {
        String age = KitCard.age(piece.place(), clock.millis());
        return new Row(piece.row(), ItemIcon.dyed(piece.id(), piece.rgb()), piece.name() + (piece.count() > 1 ? " ×" + piece.count() : ""),
                ThemeTokens.TEXT, note, PieceColor.hex(piece.rgb()), piece.where() + (age.isEmpty() ? "" : " · " + age),
                old(piece) ? State.UNKNOWN : State.READY, group);
    }

    private Row color(ColorVerdict kind, int rgb, String heading) {
        var having = having(kind, rgb);
        return new Row(PALETTE + kind + PieceColor.hex(rgb), swatch(rgb), PieceColor.hex(rgb), ThemeTokens.TEXT,
                having.isEmpty() ? "" : having.getFirst().name() + (having.size() > 1 ? " +" + (having.size() - 1) : ""),
                having.isEmpty() ? "Missing" : "Have it", "", having.isEmpty() ? State.MISSING : State.READY, heading);
    }

    private static String swatch(int rgb) { return ItemIcon.dyed("minecraft:leather_chestplate", rgb); }

    private List<Piece> having(ColorVerdict kind, int rgb) {
        return stock.pieces().stream().filter(piece -> piece.verdict() == kind && piece.rgb() == rgb).toList();
    }

    private boolean old(Piece piece) { return KitCard.old(piece.place(), clock.millis(), stale.getAsLong()); }

    private NamedColors.Match closest(int rgb) { return named.get().closest(rgb).getFirst(); }

    private String near(int rgb) { return near(closest(rgb)); }

    static String near(NamedColors.Match match) {
        return match.distance() >= ColorDistance.NEAR ? "Near no named color"
                : (match.distance() == 0 ? "" : "Near ") + match.color().text();
    }

    /** One digit, and never 0 for a color that is not the same. */
    static String number(double distance) {
        return distance == 0 ? "Same" : String.format(Locale.ROOT, "%.1f", Math.max(0.1, distance));
    }

    @Override
    public String nothing(int tab) {
        return !stock.anything() ? "Open your storage once" : tab == 1 ? "No piece from Seymour yet" : "No rare color yet";
    }

    @Override
    public List<Element> details(String id) {
        var body = new ArrayList<Element>();
        if (id.startsWith(PALETTE)) {
            palette(body, id.substring(PALETTE.length()));
            return body;
        }
        var piece = piece(id);
        if (piece == null) return body;
        body.add(Ui.header(ItemIcon.dyed(piece.id(), piece.rgb()), piece.name(), colored(piece.rgb(), PieceColor.hex(piece.rgb()))));
        if (!piece.seymour()) body.add(Ui.row("Kind", piece.verdict().label));
        String age = KitCard.age(piece.place(), clock.millis());
        body.add(Ui.row("Where", piece.where()));
        if (!age.isEmpty()) body.add(Ui.row("Seen", age, old(piece) ? Tone.WARNING : Tone.NEUTRAL));
        if (!piece.seymour() && piece.usual().isPresent()) {
            int usual = piece.usual().getAsInt();
            body.add(Ui.row("Usual color", Span.of("■ ", ColorRef.rgb(usual)), Span.of(PieceColor.hex(usual), ThemeTokens.TEXT)));
            body.add(Ui.row("Away from it", number(ColorDistance.between(piece.rgb(), usual))));
        }
        named(body, piece.rgb());
        mates(body, piece);
        if (piece.verdict() == ColorVerdict.EXOTIC && piece.rgb() == 0 && piece.id().contains("WITHER_")) {
            AccessoryDetails.note(body, "Black Wither armor is Glitched when it is from after November 20, 2020. Its date is not known here or is older.");
        }
        scale(body);
        return body;
    }

    private void named(List<Element> body, int rgb) {
        AccessoryDetails.section(body, "Closest colors");
        for (var match : named.get().closest(rgb)) {
            body.add(Ui.columns(colored(match.color().rgb(), match.color().text()), List.of(Ui.value(number(match.distance())))));
        }
    }

    /** Pieces to wear with it, or the same ones twice. */
    private void mates(List<Element> body, Piece piece) {
        record Mate(Piece piece, double distance) {}
        var mates = stock.pieces().stream().filter(other -> other != piece)
                .map(other -> new Mate(other, ColorDistance.between(piece.rgb(), other.rgb())))
                .filter(mate -> mate.distance() < ColorDistance.NEAR).sorted(Comparator.comparingDouble(Mate::distance)
                        .thenComparing(mate -> mate.piece().row())).toList();
        if (mates.isEmpty()) return;
        AccessoryDetails.section(body, "Yours in a color like it");
        for (var mate : mates.subList(0, Math.min(MATES, mates.size()))) {
            body.add(Ui.columns(colored(mate.piece().rgb(), mate.piece().name()), List.of(Ui.value(number(mate.distance())))));
        }
        if (mates.size() > MATES) AccessoryDetails.note(body, "+" + (mates.size() - MATES) + " more");
    }

    private static void scale(List<Element> body) {
        AccessoryDetails.note(body, "Under 1 looks the same, up to " + (int) ColorDistance.CLOSE + " is close, from "
                + (int) ColorDistance.NEAR + " on it is another color.");
    }

    private void palette(List<Element> body, String key) {
        for (var kind : PALETTES) for (int rgb : kind.palette()) {
            if (!key.equals(kind + PieceColor.hex(rgb))) continue;
            body.add(Ui.header(swatch(rgb), kind.label, colored(rgb, PieceColor.hex(rgb))));
            var having = having(kind, rgb);
            for (var piece : having) body.add(Ui.row(piece.name(), piece.where()));
            if (having.isEmpty()) body.add(Ui.line(stock.whole() ? "You have none" : "Not seen among your things"));
            AccessoryDetails.note(body, switch (kind) {
                case CRYSTAL -> "Counts on armor other than Crystal Armor, whose own color keeps changing.";
                case FAIRY -> "Counts on armor other than Fairy Armor, whose own color keeps changing.";
                default -> "Counts on Fairy Armor. On Great Spook Armor these colors are normal.";
            });
            named(body, rgb);
            scale(body);
            return;
        }
    }

    private static Element.Text colored(int rgb, String text) {
        return Ui.flat(Span.of("■ ", ColorRef.rgb(rgb)), Span.of(text, ThemeTokens.HUD_LABEL));
    }

    private Piece piece(String id) {
        return stock.pieces().stream().filter(piece -> piece.row().equals(id)).findFirst().orElse(null);
    }

    @Override
    public List<Action> actions(String id) {
        var actions = new ArrayList<Action>();
        var piece = piece(id);
        String hex = piece != null ? PieceColor.hex(piece.rgb()) : id.startsWith(PALETTE) ? id.substring(id.indexOf('#')) : "";
        if (hex.isEmpty()) return actions;
        actions.add(Action.local("Copy " + hex, () -> copy.accept(hex)));
        if (piece == null) return actions;
        if (piece.place().chest() != null) {
            if (stock.atHome()) actions.add(Action.local("Outline chest", () -> stock.outline(piece)).asMain());
        } else piece.place().open().ifPresent(button -> actions.add(Action.command(button).asMain()));
        return actions;
    }
}
