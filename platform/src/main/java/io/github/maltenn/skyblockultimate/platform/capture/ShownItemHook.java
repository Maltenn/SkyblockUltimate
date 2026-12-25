package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.core.item.TooltipRegistry;
import io.github.maltenn.skyblockultimate.core.item.TooltipRegistry.OwnedEdit;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The hover of an item that somebody shows in chat ({@code /show}) with the lore edits of our item tooltips. The
 * server sends such an item as text. Changed while it is drawn, so the message itself, its copy and the chat log keep
 * the game's words. Without the hook, and on any error, the hover stays as the game made it.
 */
public final class ShownItemHook {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    /** Shorter hovers are names, buttons and tips. */
    private static final int LEAST_LINES = 4;

    private static TooltipRegistry tooltips;
    private static BooleanSupplier onSkyblock = () -> false;
    private static boolean failed;

    private static Component source;
    private static List<Component> lines = List.of();
    private static SkyblockItem item;
    private static List<OwnedEdit> edits = List.of();
    private static Component result;

    private ShownItemHook() {}

    public static void install(TooltipRegistry registry, BooleanSupplier skyblock) {
        tooltips = registry;
        onSkyblock = skyblock;
    }

    /** Called every frame while a text hover is on screen. */
    public static Component draw(Component hover) {
        if (tooltips == null || failed || !onSkyblock.getAsBoolean()) return hover;
        try {
            return draw(hover, tooltips, Minecraft.getInstance().hasShiftDown());
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LOG.warn("Items shown in chat keep the game's lore", e);
            return hover;
        }
    }

    static Component draw(Component hover, TooltipRegistry registry, boolean shift) {
        if (hover != source) {
            source = hover;
            result = hover;
            edits = List.of();
            lines = lines(hover);
            item = lines.size() < LEAST_LINES ? null : ItemReader.shown(GameTexts.plain(lines.getFirst()),
                    lines.stream().skip(1).map(GameTexts::plain).toList());
        }
        // A rarity line at the foot is what tells an item from any other long hover.
        if (item == null || item.rarity().isEmpty()) return hover;
        var now = registry.ownedEdits(item, shift);
        if (!now.equals(edits)) {
            edits = now;
            result = now.isEmpty() ? hover : build(now);
        }
        return result;
    }

    private static Component build(List<OwnedEdit> edits) {
        var out = Component.empty().append(lines.getFirst());
        int at = 0;
        for (var owned : edits) {
            var edit = owned.edit();
            while (at < edit.from()) out.append("\n").append(lines.get(++at));
            for (var line : edit.lines()) {
                out.append("\n");
                if (line.original() >= 0) {
                    out.append(lines.get(line.original() + 1));
                    continue;
                }
                for (var span : line.spans()) {
                    out.append(Component.literal(span.text()).withStyle(style -> style
                            .withColor(span.rgb()).withBold(span.bold()).withItalic(false)));
                }
            }
            at = edit.to();
        }
        while (at < lines.size() - 1) out.append("\n").append(lines.get(++at));
        return out;
    }

    /** One component per line, with the colours the game draws. */
    private static List<Component> lines(Component hover) {
        var texts = new ArrayList<String>();
        var styles = new ArrayList<Style>();
        hover.<Boolean>visitUnbounded((style, text) -> {
            ChatFilterHook.splitLegacy(style, text, texts, styles);
            return Optional.empty();
        }, Style.EMPTY);
        var rows = new ArrayList<Component>();
        MutableComponent row = Component.empty();
        for (int i = 0; i < texts.size(); i++) {
            String[] parts = texts.get(i).split("\n", -1);
            for (int part = 0; part < parts.length; part++) {
                if (part > 0) {
                    rows.add(row);
                    row = Component.empty();
                }
                if (!parts[part].isEmpty()) row.append(Component.literal(parts[part]).setStyle(styles.get(i)));
            }
        }
        rows.add(row);
        return List.copyOf(rows);
    }
}
