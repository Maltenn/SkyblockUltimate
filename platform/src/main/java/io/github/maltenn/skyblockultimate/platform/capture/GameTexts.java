package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.platform.chat.OwnChat;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/** Converts Minecraft text components into {@link GameText}. */
public final class GameTexts {
    /** Hypixel still puts legacy codes inside literal strings (sidebar, tab list); plain text drops them. */
    private static final Pattern LEGACY_CODE = Pattern.compile("§.");
    /** The sixteen named colours and their legacy code characters. */
    private static final Map<TextColor, Character> COLOR_CODES = new HashMap<>();

    static {
        for (char code : "0123456789abcdef".toCharArray()) {
            COLOR_CODES.put(TextColor.fromLegacyFormat(ChatFormatting.getByCode(code)), code);
        }
    }

    private static boolean hoverFailed;

    /** Optional detail. A changed game API must never interrupt capture of the line. */
    public static List<String> hovers(Component component) {
        try {
            List<String> result = new ArrayList<>();
            collect(component, result);
            return List.copyOf(result);
        } catch (Exception | LinkageError e) {
            if (!hoverFailed) {
                hoverFailed = true;
                org.slf4j.LoggerFactory.getLogger("skyblockultimate").warn("Cannot read chat hover", e);
            }
            return List.of();
        }
    }

    private static void collect(Component component, List<String> result) {
        // What our own name in front of a line says is about the mod, not about the message.
        if (component.getStyle().getHoverEvent() instanceof HoverEvent.ShowText show && !OwnChat.named(component.getStyle())) {
            String text = LEGACY_CODE.matcher(show.value().getString()).replaceAll("");
            text = text.substring(0, Math.min(4000, text.length()));
            if (!text.isBlank() && (result.isEmpty() || !result.getLast().equals(text))) {
                result.add(text);
            }
        }
        for (Component sibling : component.getSiblings()) {
            if (result.size() == 8) {
                break;
            }
            collect(sibling, result);
        }
    }

    private GameTexts() {
    }

    public static GameText of(Component component) {
        if (component == null) {
            return GameText.EMPTY;
        }
        StringBuilder formatted = new StringBuilder();
        String[] lastCodes = {""};
        component.visitUnbounded((style, text) -> {
            if (!text.isEmpty()) {
                String codes = codes(style);
                if (!codes.equals(lastCodes[0])) {
                    formatted.append("§r").append(codes);
                    lastCodes[0] = codes;
                }
                formatted.append(text);
            }
            return Optional.empty();
        }, Style.EMPTY);
        String withCodes = formatted.toString();
        if (withCodes.startsWith("§r")) {
            withCodes = withCodes.substring(2);
        }
        return new GameText(plain(component), withCodes);
    }

    /** Only the text without colour codes, for readers that never look at the formatted form. */
    public static String plain(Component component) {
        if (component == null) {
            return "";
        }
        String text = component.getString();
        return text.indexOf('§') < 0 ? text : LEGACY_CODE.matcher(text).replaceAll("");
    }

    /** A menu title as the menu state holds it, for anything that compares the open screen with it. */
    public static String title(Component component) {
        return component == null ? "" : CleanText.clean(component.getString()).strip();
    }

    /**
     * Stop at the first visible character even if only later text has a colour. Hypixel's icons (private use) are
     * passed over: they have colours of their own, such as a yellow one before every Livid.
     */
    public static OptionalInt leadColor(Component component) {
        if (component == null) return OptionalInt.empty();
        return component.<OptionalInt>visitUnbounded((style, text) -> {
            TextColor color = style.getColor();
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == '§' && i + 1 < text.length()) {
                    char code = Character.toLowerCase(text.charAt(++i));
                    if (code == 'r') color = null;
                    for (var entry : COLOR_CODES.entrySet()) {
                        if (entry.getValue() == code) {
                            color = entry.getKey();
                            break;
                        }
                    }
                } else if (!Character.isWhitespace(c) && !Character.isSpaceChar(c)
                        && Character.getType(c) != Character.PRIVATE_USE) {
                    return Optional.of(color == null ? OptionalInt.empty() : OptionalInt.of(color.getValue()));
                }
            }
            return Optional.empty();
        }, Style.EMPTY).orElse(OptionalInt.empty());
    }

    private static String codes(Style style) {
        StringBuilder codes = new StringBuilder();
        TextColor color = style.getColor();
        if (color != null) {
            Character code = COLOR_CODES.get(color);
            if (code != null) {
                codes.append('§').append(code.charValue());
            }
        }
        if (style.isObfuscated()) {
            codes.append("§k");
        }
        if (style.isBold()) {
            codes.append("§l");
        }
        if (style.isStrikethrough()) {
            codes.append("§m");
        }
        if (style.isUnderlined()) {
            codes.append("§n");
        }
        if (style.isItalic()) {
            codes.append("§o");
        }
        return codes.toString();
    }
}
