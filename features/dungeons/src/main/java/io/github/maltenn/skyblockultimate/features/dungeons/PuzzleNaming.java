package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.Locale;

final class PuzzleNaming {
    private PuzzleNaming() {}

    static String key(String name) {
        String compact = name.toLowerCase(Locale.ROOT).replace("-", "").replace(" ", "");
        return switch (compact) {
            case "higherorlower" -> "blaze";
            case "trivia" -> "quiz";
            default -> compact;
        };
    }

    static String failure(String what) {
        String words = key(what);
        if (words.contains("tictactoe")) return "Tic Tac Toe";
        if (words.contains("blaze") || words.contains("higherorlower")) return "Blaze";
        if (words.contains("weirdo") || words.contains("wasfooledby")) return "Three Weirdos";
        if (words.contains("quiz") || words.contains("trivia")) return "Quiz";
        return "";
    }
}
