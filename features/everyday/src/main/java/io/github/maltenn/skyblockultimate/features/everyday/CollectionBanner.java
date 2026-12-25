package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Optional;

/**
 * The unlock banner: a card at the top of the screen when a drop fills a new slot of the
 * collection log (or, with {@code banner = all}, any slot). It names the item, its source, how
 * far that source is filled, the kill count it came at and how lucky that was.
 */
record CollectionBanner(String itemId, String item, String source, int filled, int size, String kcLabel,
                        long kc, Optional<Long> oneIn, boolean first, long count, int logFilled, int logSize) {
    static final ValueKey<CollectionBanner> VIEW = ValueKey.of("collection.banner", CollectionBanner.class);

    Element content() {
        var rows = new ArrayList<Element>();
        rows.add(Element.row(6, new Element.ItemIcon(itemId, 16),
                Element.flex(Element.column(1,
                        Ui.flat(new Span(item, ThemeTokens.TEXT, true)),
                        Ui.flat(Span.of(source + "  " + filled + "/" + size, ThemeTokens.TEXT_MUTED))))));
        rows.add(Ui.meter(size == 0 ? 0 : (float) filled / size, filled == size ? Tone.SUCCESS : Tone.ACCENT));
        String luck = luck();
        if (!luck.isEmpty()) rows.add(Ui.hint(luck));
        String title = first ? (filled == size ? "All drops found" : "New in your log") : "Collection log ×" + count;
        return Ui.card(Ui.header(title, Ui.chip(logFilled + "/" + logSize, Tone.ACCENT)), rows);
    }

    /** "At 1,532 kills · 1 in 1,000" with a lucky or dry word when the rate is known. */
    String luck() {
        var parts = new ArrayList<String>();
        if (kc > 0 && !kcLabel.isEmpty()) parts.add("At " + number(kc) + " " + kcLabel.toLowerCase(Locale.ROOT));
        oneIn.ifPresent(n -> {
            parts.add("1 in " + number(n));
            if (kc > 0 && first) parts.add(kc <= n ? "lucky" : "unlucky ×" + String.format(Locale.ROOT, "%.1f", (double) kc / n));
        });
        return String.join(" · ", parts);
    }

    static String number(long n) {
        return NumberFormat.getIntegerInstance(Locale.ROOT).format(n);
    }

    static HudWidget widget() {
        var example = new CollectionBanner("SCYTHE_BLADE", "Scythe Blade", "Revenant Horror", 7, 12, "Kills", 1532,
                Optional.of(500L), true, 1, 112, 542);
        return HudWidget.builder("everyday.collection_banner").name("Collection log banner")
                .settings("everyday.collection_log").rows(2)
                .placement(Placement.screen(Anchor.TOP_CENTER, 0, 24))
                .activity(VIEW).happening(v -> v.get(VIEW).isPresent())
                .content(v -> v.get(VIEW).map(CollectionBanner::content).orElse(Element.EMPTY))
                .preview(VIEW, example).build();
    }
}
