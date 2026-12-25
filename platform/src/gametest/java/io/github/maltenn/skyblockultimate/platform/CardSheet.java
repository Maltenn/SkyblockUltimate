package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.core.PauseGate;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.LayoutNode;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Every HUD card with its preview values on a few sheets, each under its id, so the wording and the
 * look of all cards can be judged at once ({@code -PsbuCards}; docs/design-system.md, "Words on cards").
 */
final class CardSheet {
    private static final List<String> ISLANDS = List.of("dynamic", "hub", "garden", "farming_1", "combat_1", "combat_2",
            "combat_3", "crimson_isle", "mining_1", "mining_2", "mining_3", "crystal_hollows", "mineshaft", "foraging_1",
            "foraging_2", "foraging_3", "dungeon_hub", "dungeon", "kuudra", "rift", "fishing_1", "winter");
    /** The least room panels get beside a menu, and a little more. */
    static final float[] NARROW = {80, 100, 130};
    private static final float GAP = 8;
    private static final float CAPTION = 10;

    private record Card(Id id, DrawList drawing, float width, float height) {
    }

    private CardSheet() {
    }

    /** Switches every feature on and returns the cards of all islands by id. */
    static Map<Id, HudWidget> collect(ClientGameTestContext context, SkyblockUltimateClient mod) {
        Map<Id, HudWidget> cards = new TreeMap<>(Comparator.comparing(Id::value));
        context.runOnClient(client -> {
            for (ModuleDescriptor module : mod.kernel().modules()) {
                // The pause is a feature too, and switching it on holds all the others.
                module.features().stream().filter(f -> !f.id().equals(PauseGate.FEATURE)).forEach(f -> mod.kernel().settings().set(
                        Setting.toggle(f.id().value() + ".enabled", f.enabledByDefault()), true));
            }
        });
        for (String island : ISLANDS) {
            context.runOnClient(client -> mod.session().accept(
                    new Facts.Location("gametest", "SKYBLOCK", null, island, null)));
            context.waitTicks(3);
            context.runOnClient(client -> mod.hud().runtime().widgets().forEach(id -> {
                HudWidget card = mod.hud().runtime().widget(id);
                // A shared place answers with the card whose turn it is while its own feature is not here.
                if (!id.value().startsWith("sbu.") && card.id().equals(id)) {
                    cards.putIfAbsent(id, card);
                }
            }));
        }
        return cards;
    }

    /**
     * Draws the cards onto as many sheets as they need and takes a screenshot of each.
     *
     * @param rows how many rows each card shows; 0 for all of them
     */
    static int shoot(ClientGameTestContext context, SkyblockUltimateClient mod, Map<Id, HudWidget> cards, int rows,
                     String name) {
        return shoot(context, mod, cards, rows, false, name);
    }

    /** @param held as while the details key is held; then only the cards that show more */
    static int shoot(ClientGameTestContext context, SkyblockUltimateClient mod, Map<Id, HudWidget> cards, int rows,
                     boolean held, String name) {
        List<DrawList> sheets = context.computeOnClient(client -> sheets(mod, cards, rows, held,
                client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight()));
        for (int i = 0; i < sheets.size(); i++) {
            DrawList sheet = sheets.get(i);
            context.setScreen(() -> new Sheet(mod.hud(), sheet));
            context.waitTicks(4);
            context.takeScreenshot(name + "-" + (i + 1));
        }
        context.setScreen(() -> null);
        return sheets.size();
    }

    private static List<DrawList> sheets(SkyblockUltimateClient mod, Map<Id, HudWidget> cards, int rows, boolean held,
                                         float width, float height) {
        MinecraftTextMeasurer measurer = new MinecraftTextMeasurer();
        Theme theme = mod.hud().runtime().theme();
        List<Card> all = new ArrayList<>();
        cards.forEach((id, widget) -> {
            int limit = Math.clamp(widget.rows(), 1, 2);
            ElementLayout layout = rows == 0 ? new ElementLayout(measurer)
                    : new ElementLayout(measurer, Math.min(rows, limit), false);
            Element content = widget.content().apply(widget.previewReader());
            if (held) {
                Element more = widget.content().apply(held(widget.previewReader()));
                if (more.equals(content)) return;
                content = more;
            }
            LayoutNode node = layout.layout(content, Constraints.UNBOUNDED);
            DrawList drawing = new DrawList();
            layout.paint(node, 0, 0, theme, drawing);
            all.add(new Card(id, drawing, node.width(), node.height()));
        });
        List<DrawList> sheets = new ArrayList<>();
        DrawList sheet = new DrawList();
        sheets.add(sheet);
        float x = GAP;
        float y = GAP;
        float column = 0;
        for (Card card : all) {
            float w = Math.max(card.width(), measurer.width(card.id().value(), TextStyle.CAPTION));
            if (y > GAP && y + CAPTION + card.height() > height - GAP) {
                x += column + GAP;
                y = GAP;
                column = 0;
            }
            if (x + w > width - GAP) {
                sheet = new DrawList();
                sheets.add(sheet);
                x = GAP;
                y = GAP;
                column = 0;
            }
            sheet.text(card.id().value(), x, y, TextStyle.CAPTION, 0xFF8C93B8, TextShadow.NONE);
            sheet.pushTransform(x, y + CAPTION, 1);
            card.drawing().replay(sheet);
            sheet.popTransform();
            y += CAPTION + card.height() + GAP;
            column = Math.max(column, w);
        }
        return sheets;
    }

    private static ValueReader held(ValueReader preview) {
        return new ValueReader() {
            @Override
            public <T> Optional<T> get(ValueKey<T> key) {
                return key == HudWidget.EXPANDED ? Optional.of(key.type().cast(true)) : preview.get(key);
            }

            @Override
            public Optional<Object> get(Id id) {
                return preview.get(id);
            }
        };
    }

    /** The words the drawn list shows, in no order: a line that is gone is found by them. */
    static List<String> words(DrawList drawn) {
        List<String> words = new ArrayList<>();
        Painter reader = (Painter) Proxy.newProxyInstance(Painter.class.getClassLoader(), new Class<?>[] {Painter.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("text") && args[0] instanceof String text) {
                        for (String word : text.split("[ ·]+")) {
                            if (!word.isEmpty()) words.add(word);
                        }
                    }
                    return null;
                });
        drawn.replay(reader);
        return words;
    }

    /** What a narrower drawing lost: words of {@code wide} that are neither in it nor cut short in it. */
    static List<String> lost(DrawList wide, DrawList narrow) {
        List<String> there = words(narrow);
        List<String> lost = new ArrayList<>();
        for (String word : words(wide)) {
            if (there.remove(word) || there.stream().anyMatch(w -> w.contains("…")
                    && word.startsWith(w.substring(0, w.indexOf('…'))))) continue;
            lost.add(word);
        }
        return lost;
    }

    /** Every card, closed and held open, laid out as narrow as a panel beside a menu gets: one line for each that loses words. */
    static List<String> narrow(SkyblockUltimateClient mod, Map<Id, HudWidget> cards) {
        Theme theme = mod.hud().runtime().theme();
        ElementLayout wide = new ElementLayout(new MinecraftTextMeasurer());
        ElementLayout narrow = wide.forNarrowPanels();
        List<String> out = new ArrayList<>();
        cards.forEach((id, widget) -> {
            for (boolean held : new boolean[] {false, true}) {
                Element content = widget.content().apply(held ? held(widget.previewReader()) : widget.previewReader());
                DrawList all = new DrawList();
                wide.paint(wide.layout(content, Constraints.UNBOUNDED), 0, 0, theme, all);
                for (float width : NARROW) {
                    DrawList less = new DrawList();
                    narrow.paint(narrow.layout(content, Constraints.loose(width, Float.POSITIVE_INFINITY)), 0, 0, theme, less);
                    List<String> lost = lost(all, less);
                    if (!lost.isEmpty()) out.add(id + (held ? " held" : "") + " at " + width + ": " + lost);
                }
            }
        });
        return out;
    }

    /** A plain dark page with one recorded sheet on it. */
    private static final class Sheet extends Screen {
        private final HudHost host;
        private final DrawList sheet;

        Sheet(HudHost host, DrawList sheet) {
            super(Component.literal("Cards"));
            this.host = host;
            this.sheet = sheet;
        }

        @Override
        public void extractBackground(GuiGraphicsExtractor graphics) {
            graphics.fill(0, 0, width, height, 0xFF05060F);
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics) {
            try {
                sheet.replay(host.painter().begin(graphics));
            } finally {
                host.painter().end();
            }
        }
    }
}
