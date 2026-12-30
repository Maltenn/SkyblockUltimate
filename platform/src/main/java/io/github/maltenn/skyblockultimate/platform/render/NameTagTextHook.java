package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.api.world.NameTagText;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
import io.github.maltenn.skyblockultimate.core.world.NameTagTextRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.slf4j.LoggerFactory;

public final class NameTagTextHook {
    public interface Applied {}

    private static NameTagTextRegistry registry;
    private static BooleanSupplier active;
    private static NameTagCache<Component> cache;
    private static NameTagCache<Component> playerCache;
    private static boolean failed;
    /** Our hook in the mob's renderer has seen the name of the mob being prepared. */
    private static boolean seen;

    private NameTagTextHook() {}

    public static void install(NameTagTextRegistry service, BooleanSupplier onSkyblock) {
        registry = service;
        active = onSkyblock;
        cache = new NameTagCache<>(new Components(), service::edit);
        playerCache = new NameTagCache<>(service::editPlayer, new Components());
    }

    /** The mark behind a row of the tab list, null for none. Never in the way of drawing the list. */
    public static NameTagText.Span tabMark(String row) {
        if (registry == null || registry.tabEmpty() || !active.getAsBoolean()) return null;
        return registry.tabMark(row).orElse(null);
    }

    /** The row with its mark, for the game's own list. */
    public static Component tabRow(Component row) {
        if (registry == null || registry.tabEmpty()) return row;
        var mark = tabMark(row.getString());
        return mark == null ? row : Component.empty().append(row).append(Component.literal(" " + mark.text().strip())
                .withStyle(style -> style.withColor(mark.rgb())));
    }

    public static boolean applied() {
        return Applied.class.isAssignableFrom(EntityRenderer.class);
    }

    public static String status() {
        return "name tag text: " + (failed ? "failed" : applied() ? "applied" : "missing")
                + ", rewriters " + (registry == null ? 0 : registry.size())
                + ", player rewriters " + (registry == null ? 0 : registry.playerSize());
    }

    /** What is drawn for a mob's name: our own version of it, and the very same object while nothing changes. */
    public static Component replace(Entity entity, Component original) {
        seen = true;
        Component tag = UnseenWork.tag(entity, original);
        return UnseenWork.rewritten(tag,
                io.github.maltenn.skyblockultimate.platform.world.FloatingFont.name(entity, draw(entity, tag)));
    }

    /** Before anyone prepares the next mob. */
    public static void extracting() {
        seen = false;
    }

    /**
     * For a name that did not come from the mob's renderer, as when another mod draws nothing but the name. A name
     * that did is left alone, even when another mod changed it after us: ours must not go on twice. The renderer of
     * item frames has a name of its own and never asks us.
     */
    public static void culled(Entity entity, EntityRenderState state) {
        if (UnseenWork.buildsAllNames() || seen || state == null || state.nameTag == null || entity instanceof ItemFrame) return;
        try {
            state.nameTag = replace(entity, state.nameTag);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    public static Component draw(Entity entity, Component original) {
        return io.github.maltenn.skyblockultimate.platform.capture.TextRewriteHook.draw(
                io.github.maltenn.skyblockultimate.api.text.TextRewrites.Place.NAME_TAG, decorate(entity, original));
    }

    private static Component decorate(Entity entity, Component original) {
        try {
            if (!failed && registry != null && !registry.playersEmpty() && original != null
                    && entity instanceof AbstractClientPlayer player && active.getAsBoolean()) {
                var client = Minecraft.getInstance();
                var uuid = player.getUUID();
                var connection = client.getConnection();
                if (player != client.player && uuid.version() == 4 && connection != null
                        && connection.getPlayerInfo(uuid) != null) {
                    return playerCache.lookup(player.level(), registry.version(), player.getId(), uuid, original,
                            player.getGameProfile().name());
                }
                return original;
            }
            if (failed || original == null || registry == null || registry.empty()
                    || !(entity instanceof ArmorStand stand) || !stand.isInvisible() || !active.getAsBoolean()) {
                return original;
            }
            return cache.lookup(stand.level(), registry.version(), stand.getId(), stand.getCustomName(), original);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return original;
        }
    }

    public static void fail(Throwable error) {
        if (!failed) {
            failed = true;
            cache = null;
            playerCache = null;
            LoggerFactory.getLogger("skyblockultimate").error("Name tag rewrite failed, keeping originals", error);
        }
    }

    private static final class Components implements NameTagCache.Codec<Component>,
            FormattedText.ContentConsumer<Boolean> {
        // Compare against the cached string without constructing a new one every frame.
        private String expected;
        private int offset;

        @Override
        public boolean matches(Component original, String plain) {
            expected = plain;
            offset = 0;
            return original.visitUnbounded(this).isEmpty() && offset == plain.length();
        }

        @Override
        public Optional<Boolean> accept(String text) {
            if (!expected.startsWith(text, offset)) {
                return Optional.of(false);
            }
            offset += text.length();
            return Optional.empty();
        }

        @Override
        public Tag flatten(int id, Component original) {
            List<Span> spans = new ArrayList<>();
            StringBuilder plain = new StringBuilder();
            original.visit((style, text) -> {
                var color = style.getColor();
                spans.add(new Span(text, color == null ? 0xffffff : color.getValue(), style.isBold()));
                plain.append(text);
                return Optional.empty();
            }, Boolean.TRUE, Style.EMPTY);
            return new Tag(id, plain.toString(), spans);
        }

        @Override
        public Component build(List<Span> spans) {
            var result = Component.empty();
            for (Span span : spans) {
                result.append(Component.literal(span.text())
                        .withStyle(Style.EMPTY.withColor(span.rgb()).withBold(span.bold())));
            }
            return result;
        }
    }
}
