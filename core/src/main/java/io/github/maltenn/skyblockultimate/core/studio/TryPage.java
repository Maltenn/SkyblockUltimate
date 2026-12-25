package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.pack.Packs;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Button;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import java.util.List;

/**
 * A pack the player is trying: a small bar in the middle of the running game, where no card stands. They hold a
 * button to see their own setup, and keep the pack or go back. Closing it decides nothing, so they can play with it.
 */
public final class TryPage extends Component {
    static final float MAX_W = 292, H = 66, PAD = 8, BUTTON_H = 18;

    public interface Host {
        /** @param line what happened, for the player */
        void done(String line);
    }

    private final Packs packs;
    private final Host host;
    private final String name;
    private final Button hold;
    private final Button back = adopt(new Button("Go back", this::undo));
    private final Button keep = adopt(new Button("Keep it", this::keep));
    private String message = "";
    private Rect sheet = Rect.EMPTY;

    @SuppressWarnings("this-escape")
    public TryPage(Packs packs, Host host) {
        this.packs = packs;
        this.host = host;
        name = packs.trying().map(Packs.From::name).orElse("this pack");
        hold = adopt(new Button("Hold to see yours", () -> compare(!packs.comparing())).held(this::compare));
    }

    private void compare(boolean mine) {
        packs.compare(mine);
        repaint();
    }

    private void keep() {
        decide(packs::keepTried, "Kept " + name + ". Undo last in /sbu pack takes it back");
    }

    private void undo() {
        decide(packs::undo, "Everything is as before " + name);
    }

    private void decide(Runnable what, String line) {
        try {
            what.run();
            host.done(line);
        } catch (IllegalStateException no) {
            // Nothing left to decide: another press would take back an older pack.
            if (packs.trying().isEmpty()) {
                host.done(no.getMessage());
                return;
            }
            message = no.getMessage();
            repaint();
        }
    }

    /** The screen goes without a decision: the pack stays on, and so does the question. */
    public void leave() {
        packs.compare(false);
    }

    public Component first() {
        return hold;
    }

    @Override
    public Role role() {
        return Role.GROUP;
    }

    @Override
    public String label() {
        return title() + ", " + hint();
    }

    private String title() {
        return packs.comparing() ? "Your own setup" : "Trying " + name;
    }

    private String hint() {
        return message.isEmpty() ? "Esc to play with it. /sbu pack brings this back" : message;
    }

    @Override
    public List<Component> children() {
        return List.of(hold, back, keep);
    }

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.clampWidth(Float.MAX_VALUE), c.clampHeight(Float.MAX_VALUE));
    }

    /** The bar alone takes the pointer. */
    public Rect sheet() {
        return sheet;
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        float w = Math.round(Math.min(MAX_W, b.width() - 16));
        sheet = Form.rect(Math.round(b.x() + (b.width() - w) / 2), Math.round(b.y() + b.height() * 0.56f - H / 2), w, H);
        float right = sheet.right() - PAD, foot = sheet.bottom() - PAD - BUTTON_H;
        for (Button button : List.of(keep, back)) {
            button.setBounds(Form.rect(right - 56, foot, 56, BUTTON_H), ctx);
            right -= 60;
        }
        hold.setBounds(Form.rect(sheet.x() + PAD, foot, Math.min(120, right - sheet.x() - PAD), BUTTON_H), ctx);
    }

    @Override
    public boolean onKey(KeyEvent event) {
        if (event.key() != Key.ESCAPE) return false;
        host.done("Still trying " + name + ". /sbu pack keeps it or goes back");
        return true;
    }

    @Override
    public void paint(DrawList out, UiContext ctx) {
        var theme = ctx.theme();
        Surfaces.sheet(out, theme, sheet.x(), sheet.y(), sheet.width(), sheet.height(),
                Surfaces.round(theme, theme.number(ThemeTokens.RADIUS_LARGE, 5)), theme.color(ThemeTokens.SURFACE), true);
        float x = sheet.x() + PAD, width = sheet.width() - 2 * PAD;
        Picker.text(out, ctx, title(), x, sheet.y() + 8, width, TextStyle.TITLE, ThemeTokens.ACCENT_TEXT);
        Picker.text(out, ctx, hint(), x, sheet.y() + 23, width, TextStyle.CAPTION, message.isEmpty() ? ThemeTokens.TEXT_MUTED : ThemeTokens.TEXT);
        for (Component child : children()) child.paint(out, ctx);
    }
}
