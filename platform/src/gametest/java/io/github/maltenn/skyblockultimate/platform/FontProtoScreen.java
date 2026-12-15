package io.github.maltenn.skyblockultimate.platform;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;

/**
 * Font prototype (round 2, Part of #160): sample lines in Inter through the vanilla {@code ttf}
 * provider at the sizes the design uses, in three pages.
 * <ul>
 * <li>{@link Page#COMPARE}: Inter with {@code oversample} equal to the GUI scale (glyphs rasterised
 * at the exact device size) next to Minecraft's own font.</li>
 * <li>{@link Page#NAIVE}: Inter with {@code oversample} 1 at any scale (what a plain resource pack
 * does) next to the matched one.</li>
 * <li>{@link Page#SCALED}: the matched font under a 1.25 and 2 pose scale (as during a scale
 * animation), and a font with {@code oversample} one above the GUI scale.</li>
 * </ul>
 */
final class FontProtoScreen extends net.minecraft.client.gui.screens.Screen {
    static final int BACKGROUND = 0xFF111328;
    static final int CARD = 0xFF1E2141;
    static final int TEXT = 0xFFEDEEFF;
    static final int MUTED = 0xFF9A9CC8;
    static final int ACCENT = 0xFF867FFF;

    enum Page { COMPARE, NAIVE, SCALED }

    /** One sample line: font weight and size (matching a font id), text and colour. */
    record Line(String weight, int size, String text, int color) {
    }

    static final List<Line> LINES = List.of(
            new Line("sb", 14, "Skyblock Ultimate", TEXT),
            new Line("sb", 12, "Garden overview", ACCENT),
            new Line("sb", 10, "Revenant Horror IV", TEXT),
            new Line("r", 10, "Jacob's Contest  3:41", TEXT),
            new Line("r", 9, "Aspect of the End Il1 O0", TEXT),
            new Line("m", 9, "Purse  1,234,567.8", TEXT),
            new Line("r", 9, "Kills 38/h  Profit 1.2M/h", TEXT),
            new Line("r", 9, "❤ 1,234/1,500  ❈ 450", TEXT),
            new Line("r", 8, "Next level in 38m (caption)", MUTED),
            new Line("r", 8, "AVATAR To Ty WHEAT", MUTED));

    private final Page page;

    FontProtoScreen(Page page) {
        super(Component.literal("Font prototype"));
        this.page = page;
    }

    static Component styled(String text, String font) {
        if (font == null) {
            return Component.literal(text);
        }
        return Component.literal(text).withStyle(Style.EMPTY.withFont(
                new FontDescription.Resource(Identifier.fromNamespaceAndPath("skyblockultimate", font))));
    }

    static String fontId(Line line, int oversample) {
        return "inter_" + line.weight() + line.size() + "_x" + Math.max(1, Math.min(4, oversample));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, width, height, BACKGROUND);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int scale = Minecraft.getInstance().getWindow().getGuiScale();
        int column = (width - 12) / 2;
        if (page == Page.SCALED) {
            scaled(graphics, scale);
            return;
        }
        String[] titles = page == Page.COMPARE
                ? new String[] {"Inter x" + scale + " (matched)", "Minecraft"}
                : new String[] {"Inter x1 (plain pack)", "Inter x" + scale + " (matched)"};
        for (int c = 0; c < 2; c++) {
            int x = 4 + c * (column + 4);
            graphics.fill(x, 3, x + column, height - 3, CARD);
            graphics.text(font, styled(titles[c], c == 1 && page == Page.COMPARE ? null
                    : fontId(new Line("r", 8, "", 0), (page == Page.NAIVE && c == 0) ? 1 : scale)), x + 4, 5, MUTED, false);
            int y = 17;
            for (Line line : LINES) {
                String id;
                if (page == Page.COMPARE) {
                    id = c == 0 ? fontId(line, scale) : null;
                } else {
                    id = c == 0 ? fontId(line, 1) : fontId(line, scale);
                }
                graphics.text(font, styled(line.text(), id), x + 4, y, line.color(), false);
                y += Math.max(12, line.size() + 3);
            }
        }
    }

    private void scaled(GuiGraphicsExtractor graphics, int scale) {
        graphics.fill(4, 3, width - 4, height - 3, CARD);
        Line body = LINES.get(4);
        Line title = LINES.get(1);
        Matrix3x2fStack pose = graphics.pose();
        int y = 6;
        graphics.text(font, styled("Matched x" + scale + ", pose 1.0", fontId(new Line("r", 8, "", 0), scale)), 8, y, MUTED, false);
        graphics.text(font, styled("Aspect of the End 1,234", fontId(body, scale)), 8, y + 11, TEXT, false);
        y += 26;
        graphics.text(font, styled("Matched x" + scale + ", pose 1.25 (animating)", fontId(new Line("r", 8, "", 0), scale)), 8, y, MUTED, false);
        pose.pushMatrix();
        pose.translate(8, y + 11);
        pose.scale(1.25f);
        graphics.text(font, styled("Aspect of the End 1,234", fontId(body, scale)), 0, 0, TEXT, false);
        pose.popMatrix();
        y += 29;
        graphics.text(font, styled("Oversample x" + (scale + 1) + " at scale " + scale, fontId(new Line("r", 8, "", 0), scale)), 8, y, MUTED, false);
        graphics.text(font, styled("Aspect of the End 1,234", fontId(body, scale + 1)), 8, y + 11, TEXT, false);
        y += 26;
        graphics.text(font, styled("Matched x" + scale + ", pose 2.0", fontId(new Line("r", 8, "", 0), scale)), 8, y, MUTED, false);
        pose.pushMatrix();
        pose.translate(8, y + 11);
        pose.scale(2f);
        graphics.text(font, styled("Garden overview", fontId(title, scale)), 0, 0, ACCENT, false);
        pose.popMatrix();
    }
}
