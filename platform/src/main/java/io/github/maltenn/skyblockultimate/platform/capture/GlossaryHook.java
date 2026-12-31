package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.core.text.Glossary.Piece;
import io.github.maltenn.skyblockultimate.core.text.Glossary.Place;
import io.github.maltenn.skyblockultimate.core.text.GlossaryStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;

/** SkyBlock's phrases in the player's language, on copies that are only drawn: nothing that reads the game sees them. */
public final class GlossaryHook {
    private static GlossaryStore store;
    private static BooleanSupplier english = () -> false;
    private static long revision;

    private GlossaryHook() {}

    /** @param original whether the player holds the key that shows tooltips in English */
    public static void install(GlossaryStore service, BooleanSupplier original) {
        store = service;
        english = original;
        store.onRefresh(() -> {
            revision++;
            DisplayMaskHook.refreshChat();
        });
    }

    public static void tick(Minecraft client) {
        if (store != null) store.language(client.options.languageCode);
    }

    public static boolean enabled() {
        return store != null && store.enabled();
    }

    /** Whether tooltips are translated now. */
    public static boolean tooltips() {
        return enabled() && !english.getAsBoolean();
    }

    /** Another number whenever kept tooltips have to be made again. */
    public static long revision() {
        return tooltips() ? revision * 2 + 1 : 0;
    }

    public static String word(String list, String text) {
        return store == null ? text : store.word(list, text);
    }

    public static String plain(Place place, String text) {
        return store == null ? text : store.plain(place, text);
    }

    /** The line as it is drawn, or {@code source} itself. A chat line shows the English one under the mouse. */
    public static Component draw(Place place, Component source) {
        if (!enabled()) return source;
        String plain = GameTexts.plain(source);
        List<Piece> pieces = store.line(place, plain);
        if (pieces.isEmpty()) return source;
        var texts = new ArrayList<String>();
        var styles = new ArrayList<Style>();
        // What a click would run stays in the game's own words.
        var command = source.<Boolean>visitUnbounded((style, text) -> {
            if (style.getClickEvent() instanceof ClickEvent.RunCommand) return Optional.of(true);
            ChatFilterHook.splitLegacy(style, text, texts, styles);
            return Optional.empty();
        }, Style.EMPTY);
        if (command.isPresent() || !String.join("", texts).equals(plain)) return source;
        var hover = place == Place.CHAT ? new HoverEvent.ShowText(Component.literal(plain.strip())) : null;
        var out = Component.empty();
        for (Piece piece : pieces) {
            int offset = 0;
            for (int i = 0; i < texts.size(); i++) {
                String text = texts.get(i);
                int end = offset + text.length();
                String part = null;
                if (piece.own() != null) {
                    if (piece.from() >= offset && piece.from() < end) part = piece.own();
                } else if (piece.from() < end && piece.to() > offset) {
                    part = text.substring(Math.max(0, piece.from() - offset), Math.min(text.length(), piece.to() - offset));
                }
                if (part != null) {
                    Style style = styles.get(i);
                    if (hover != null && style.getHoverEvent() == null) style = style.withHoverEvent(hover);
                    out.append(Component.literal(part).setStyle(style));
                    if (piece.own() != null) break;
                }
                offset = end;
            }
        }
        return out;
    }

    /**
     * The game's own tooltip, line by line.
     *
     * @param named whether the first line is the name of an item players trade, which stays as it is
     */
    public static void tooltip(List<Component> lines, boolean named) {
        if (!tooltips()) return;
        for (int i = named ? 1 : 0; i < lines.size(); i++) {
            Component line = lines.get(i);
            Component shown = draw(i == 0 ? Place.NAMES : Place.LINES, line);
            if (shown != line) lines.set(i, shown);
        }
    }
}
