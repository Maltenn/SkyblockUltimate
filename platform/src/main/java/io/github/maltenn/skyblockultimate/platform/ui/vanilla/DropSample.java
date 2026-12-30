package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;

/** A new drop in each of its looks, for the setup tour. The real one is {@code CollectionBanner} in the everyday module. */
final class DropSample {
    static final Id WIDGET = Id.of("everyday.collection_banner");
    static final long LENGTH_MS = 4600;
    private static final String ITEM = "WARDEN_HEART|minecraft:heart_of_the_sea";
    private static final String NAME = "Warden Heart";
    private static final int RGB = 0xFFAA00;
    private static final String[] ROW = {"minecraft:rotten_flesh", "minecraft:golden_sword", "minecraft:diamond", "minecraft:enchanted_book",
        ITEM, "minecraft:iron_chestplate", "minecraft:skeleton_skull"};

    private DropSample() {
    }

    static Element of(String look) {
        return switch (look) {
            case "party" -> new Element.Reveal(Element.Reveal.Scene.PARTY, ITEM, NAME, "Revenant Horror 8/12", RGB, LENGTH_MS, SLOTS, 4);
            case "door" -> new Element.Reveal(Element.Reveal.Scene.DOOR, ITEM, NAME, "Revenant Horror 8/12", RGB, LENGTH_MS, SLOTS, 4);
            case "card" -> new Element.Box(new Element.Flow(false, List.of(
                    Element.row(10, Element.flex(Ui.flat(Span.of("New in your log", ThemeTokens.HUD_LABEL))),
                            Ui.flat(Span.of("112/554", ThemeTokens.HUD_LABEL))),
                    Element.row(6, new Element.ItemIcon(ITEM, 16), Element.flex(Element.column(1,
                            Ui.flat(new Span(NAME, ThemeTokens.TEXT, true)),
                            Ui.flat(Span.of("Revenant Horror  8/12", ThemeTokens.TEXT_MUTED))))),
                    row()), 5, Align.STRETCH), BoxStyle.HUD_PANEL.withPadding(new Insets(7, 6, 7, 7)).withMinSize(132, 0));
            default -> slot();
        };
    }

    private static final List<Element.Reveal.Slot> SLOTS = java.util.stream.IntStream.range(0, ROW.length)
            .mapToObj(i -> new Element.Reveal.Slot(ROW[i], i <= 4)).toList();

    private static Element row() {
        var well = new BoxStyle(ThemeTokens.SURFACE_SUNKEN, null, 0, 0, Insets.all(1), 18, 18, 0);
        var slots = new ArrayList<Element>();
        for (int i = 0; i < ROW.length; i++) {
            slots.add(new Element.Box(ROW[i].equals(ITEM) ? Element.ItemIcon.landing(ITEM, 16, RGB)
                    : new Element.ItemIcon(ROW[i], 16, i > 4 ? 0.3f : 1), well));
        }
        return new Element.Flow(false, List.of(new Element.Flow(true, slots, 2, Align.CENTER)), 0, Align.CENTER);
    }

    private static Element slot() {
        return new Element.Box(new Element.Flow(false, List.of(
                Element.row(10, Element.flex(new Element.Flow(false, List.of(Ui.flat(new Span(NAME, ColorRef.rgb(0xFFC859), true)),
                        Ui.flat(Span.of("Revenant Horror", ThemeTokens.HUD_LABEL))), 1, Align.START)),
                        Ui.flat(new Span("8/12", ThemeTokens.TEXT, true))),
                row()), 6, Align.STRETCH),
                BoxStyle.HUD_PANEL.withPadding(new Insets(7, 6, 7, 7)).withMinSize(132, 0));
    }
}
