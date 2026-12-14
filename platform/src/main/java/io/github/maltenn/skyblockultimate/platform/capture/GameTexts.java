package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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
        return new GameText(LEGACY_CODE.matcher(component.getString()).replaceAll(""), withCodes);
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
