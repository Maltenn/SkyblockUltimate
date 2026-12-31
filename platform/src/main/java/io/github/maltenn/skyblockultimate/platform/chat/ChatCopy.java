package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import io.github.maltenn.skyblockultimate.platform.chat.CopyText.Variant;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Local clipboard action for open chat, including outside SkyBlock. */
public final class ChatCopy {
    static final Id FEATURE = Id.of("chat.copy");
    static final Setting<String> CONFIRM = Setting.choice("chat.copy.confirm", "hint", "hint", "chat", "off");
    static final Setting<Boolean> MODIFIERS = Setting.toggle("chat.copy.modifiers", true);
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static Settings settings;
    private static Alerts alerts;
    private static boolean active;
    private static boolean hookSeen;
    private static boolean checked;
    private static boolean failed;

    private ChatCopy() {
    }

    public static ModuleDescriptor module() {
        return new ModuleDescriptor(Id.of("chat"), Set.of(), List.of(feature(), CommandCompletion.feature(), ChatHistory.feature(),
                ClickTarget.feature()));
    }

    public static void watchHook() {
        // Independent of the optional mixin. No click in the first session is inconclusive.
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!checked && screen instanceof ChatScreen) {
                ScreenEvents.remove(screen).register(removed -> {
                    if (!checked && active && !hookSeen) {
                        LOG.info("Chat copy hook unverified: no right click observed in the first chat screen");
                    }
                    checked = true;
                });
            }
        });
    }

    static FeatureDescriptor feature() {
        Feature feature = context -> {
            settings = context.service(Settings.class);
            alerts = context.service(Alerts.class);
            active = true;
            context.own(() -> {
                active = false;
                settings = null;
                alerts = null;
            });
        };
        return new FeatureDescriptor(FEATURE, Scope.always(), RulesRating.SAFE, true,
                () -> feature, () -> List.of(CONFIRM, MODIFIERS));
    }

    /** Called only for right clicks. Keep the event's modifier snapshot and the screen's display mode. */
    public static boolean click(MouseButtonEvent event, ChatComponent.DisplayMode mode) {
        hookSeen = true;
        if (!active) return false;
        boolean copied = false;
        try {
            Minecraft client = Minecraft.getInstance();
            ChatComponent chat = client.gui.hud.getChat();
            ChatStyle.View view = (ChatStyle.View) chat;
            Hit hit = new Hit(client.font, event.x(), event.y());
            chat.captureClickableText(hit, client.getWindow().getGuiScaledHeight(), client.gui.hud.getGuiTicks(), mode);
            if (hit.sequence == null) return false;
            for (GuiMessage.Line line : view.sbu$lines()) {
                if (line.content() != hit.sequence) continue;
                Variant variant = CopyText.variant(settings.get(MODIFIERS), event.hasShiftDown(),
                        event.hasControlDown(), event.hasAltDown());
                String text = build(variant, line.parent().content(), line.content());
                if (text.isEmpty()) return false;
                client.keyboardHandler.setClipboard(text);
                copied = true;
                confirm(alerts, settings.get(CONFIRM), variant, text);
                return true;
            }
        } catch (RuntimeException | LinkageError e) {
            if (!failed) {
                failed = true;
                LOG.warn(copied ? "Chat copy confirmation unavailable" : "Chat copy unavailable", e);
            }
        }
        return copied;
    }

    static String build(Variant variant, Component content, FormattedCharSequence line) {
        if (variant == Variant.LINE) {
            StringBuilder plain = new StringBuilder();
            line.accept((index, style, codePoint) -> {
                plain.appendCodePoint(codePoint);
                return true;
            });
            return CopyText.build(variant, "", "", plain.toString(), List.of());
        }
        var message = GameTexts.of(content);
        return CopyText.build(variant, message.plain(), message.formatted(), "",
                variant == Variant.WITH_HOVER ? GameTexts.hovers(content) : List.of());
    }

    static void confirm(Alerts output, String mode, Variant variant, String text) {
        if (mode.equals("off")) return;
        output.sound(Alerts.Sound.PING);
        if (mode.equals("chat")) {
            String label = switch (variant) {
                case MESSAGE -> "Copied message";
                case LINE -> "Copied line";
                case FORMATTED -> "Copied with colors";
                case WITH_HOVER -> "Copied with hover";
            };
            int count = Math.min(200, text.codePointCount(0, text.length()));
            output.chat(label, text.substring(0, text.offsetByCodePoints(0, count)));
        }
    }

    /** The line under the pointer, wherever on it: clickable or plain. */
    private static final class Hit extends ActiveTextCollector.ClickableStyleFinder {
        private final Font font;
        private final float mouseX;
        private final float mouseY;
        private FormattedCharSequence sequence;

        Hit(Font font, double x, double y) {
            super(font, (int) x, (int) y);
            this.font = font;
            mouseX = (float) x;
            mouseY = (float) y;
        }

        @Override
        public void accept(TextAlignment alignment, int x, int y, Parameters params, FormattedCharSequence text) {
            if (sequence != null) return;
            // The whole line counts, not only its letters: a click between two of them copied nothing.
            if (params.scissor() != null && !params.scissor().containsPoint((int) mouseX, (int) mouseY)) return;
            int left = alignment.calculateLeft(x, font, text);
            var at = params.pose().invert(new Matrix3x2f()).transformPosition(mouseX, mouseY, new Vector2f());
            if (at.x >= left && at.x < left + font.width(text) && at.y >= y && at.y < y + font.lineHeight) sequence = text;
        }
    }
}
