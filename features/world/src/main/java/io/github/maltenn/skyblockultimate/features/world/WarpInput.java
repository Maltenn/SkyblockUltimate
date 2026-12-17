package io.github.maltenn.skyblockultimate.features.world;

import java.util.Locale;
import java.util.Optional;

/** A complete destination and a possible hint prefix are independent (e.g. /hub vs /warp). */
record WarpInput(Optional<String> id, Optional<String> prefix) {
    private static final WarpInput NONE = new WarpInput(Optional.empty(), Optional.empty());

    static WarpInput parse(String text) {
        String line = text.strip();
        if (!line.startsWith("/")) return NONE;
        line = line.toLowerCase(Locale.ROOT);
        String shortcut = switch (line) {
            case "/hub" -> "hub";
            case "/is" -> "home";
            case "/warpforge" -> "forge";
            case "/savethejerrys" -> "jerry";
            default -> null;
        };
        if (shortcut != null) return new WarpInput(Optional.of(shortcut), Optional.empty());
        int space = line.indexOf(' ');
        String command = space < 0 ? line : line.substring(0, space);
        if (!command.equals("/warp") && !command.equals("/travel")) return NONE;
        String arg = space < 0 ? "" : line.substring(space + 1).strip();
        for (int i = 0; i < arg.length(); i++) {
            char c = arg.charAt(i);
            if (c != '_' && (c < 'a' || c > 'z')) return NONE;
        }
        return new WarpInput(WarpList.BUNDLED.resolve(arg).map(WarpList.Warp::id), Optional.of(arg));
    }
}
