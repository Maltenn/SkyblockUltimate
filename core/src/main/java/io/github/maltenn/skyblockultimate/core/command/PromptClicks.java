package io.github.maltenn.skyblockultimate.core.command;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Reads which command each bracketed choice of a server line runs when it is clicked. */
public final class PromptClicks {
    /**
     * The commands Hypixel puts on its own prompts, and nothing else: {@code /chatprompt} and
     * {@code /selectnpcoption} (Skyblocker ConfirmationPromptHelper.java, SkyHanni TrevorFeatures.kt)
     * and {@code /cb} for a ringing Abiphone (SkyHanni AbiphoneFeatures.kt).
     */
    private static final Pattern ANSWER = Pattern.compile("/(?:chatprompt|selectnpcoption|cb) [^\\p{Cntrl}§]{1,230}"
            + "|/sbu-click \\d{1,18}");

    /**
     * Stands for a choice that answers with the game's own click packet instead of a command (Skyblocker
     * ConfirmationPromptHelper.java, December 2026). The platform keeps what the number means and never sends the text.
     */
    public static String custom(long number) { return "/sbu-click " + number; }

    /** Whether this is such a stand-in, without its slash. */
    public static boolean isCustom(String command) { return command.startsWith("sbu-click "); }

    /** Whether this command, without its slash, answers a prompt of Hypixel's. */
    public static boolean isAnswer(String command) { return ANSWER.matcher("/" + command).matches(); }

    /** @param label the text between the brackets */
    public record Choice(String label, String command) {}

    private PromptClicks() {}

    /**
     * @param texts the pieces of the line, without formatting codes
     * @param commands the click command of each piece, or null
     * @return the choices whose whole bracket runs one known command; labels that occur twice are left out
     */
    public static List<Choice> read(List<String> texts, List<String> commands) {
        String line = String.join("", texts);
        if (line.indexOf('[') < 0) return List.of();
        String[] at = new String[line.length()];
        int offset = 0;
        for (int i = 0; i < texts.size(); i++) {
            for (int end = offset + texts.get(i).length(); offset < end; offset++) at[offset] = commands.get(i);
        }
        var found = new ArrayList<Choice>();
        var twice = new ArrayList<String>();
        int open = -1;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '[') {
                open = i;
            } else if (c == ']' && open >= 0) {
                String label = line.substring(open + 1, i).strip();
                String command = command(at, line, open, i);
                open = -1;
                if (label.isEmpty()) continue;
                if (found.stream().anyMatch(choice -> choice.label().equals(label))) twice.add(label);
                if (command != null) found.add(new Choice(label, command));
            }
        }
        found.removeIf(choice -> twice.contains(choice.label()));
        return List.copyOf(found);
    }

    private static String command(String[] at, String line, int from, int to) {
        String command = at[from];
        if (command == null || !ANSWER.matcher(command).matches()) return null;
        for (int i = from; i <= to; i++) {
            if (!Character.isWhitespace(line.charAt(i)) && !command.equals(at[i])) return null;
        }
        return command;
    }
}
