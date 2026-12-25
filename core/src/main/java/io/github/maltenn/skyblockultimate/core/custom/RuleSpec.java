package io.github.maltenn.skyblockultimate.core.custom;

import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Reads a rule as a player types it after {@code /sbu rule add <name>}:
 *
 * <pre>
 * chat "RARE DROP" do title "{message}" sound bell
 * matches "^You caught a (?&lt;fish&gt;.+)!$" if skyblock.area == "Crimson Isle" do chat "Fish: {fish}"
 * trigger event.starting_soon if event == "jacobs_contest" do title "Jacob in {seconds:time}" cooldown 60
 * </pre>
 *
 * <p>The start is {@code chat "text"}, {@code matches "regex"} or {@code trigger <id>}; an optional
 * {@code if <condition>} runs up to {@code do}; after {@code do} come {@code title "text"},
 * {@code bar "text"}, {@code toast "text"} (headed by the rule name
 * or {@code heading "text"}, with the picture of {@code icon <item>}), {@code for <seconds>} (how long these stay),
 * {@code chat "text"}, {@code sound <source> [volume] [pitch]}, {@code cooldown <seconds>},
 * {@code hide} (the chat line is not shown) and {@code replace "text"} (shown as this text instead)
 * in any order. Text goes in double quotes; {@code \"} is a quote inside.
 */
public final class RuleSpec {
    private RuleSpec() {
    }

    /**
     * @throws IllegalArgumentException with a message a player can act on
     */
    public static CustomContent.Rule parse(String name, String spec) {
        List<String> words = words(spec);
        int i = 0;
        if (i < words.size() && words.get(i).equalsIgnoreCase("when")) {
            i++;
        }
        if (i + 1 >= words.size()) {
            throw new IllegalArgumentException("start with chat \"text\", matches \"pattern\" or trigger <name>");
        }
        String kind = words.get(i).toLowerCase(Locale.ROOT);
        String what = unquote(words.get(i + 1));
        CustomContent.When when = switch (kind) {
            case "chat" -> CustomContent.When.chatContains(what);
            case "matches" -> CustomContent.When.chatMatches(what);
            case "trigger" -> CustomContent.When.trigger(what);
            default -> throw new IllegalArgumentException(
                    "start with chat \"text\", matches \"pattern\" or trigger <name>, not '" + words.get(i) + "'");
        };
        i += 2;
        Optional<Expression> condition = Optional.empty();
        if (i < words.size() && words.get(i).equalsIgnoreCase("if")) {
            int doAt = indexOf(words, "do", i + 1);
            if (doAt < 0) {
                throw new IllegalArgumentException("after the condition, write 'do' and the actions");
            }
            condition = Optional.of(Expression.parse(String.join(" ", words.subList(i + 1, doAt))));
            i = doAt;
        }
        if (i >= words.size() || !words.get(i).equalsIgnoreCase("do")) {
            throw new IllegalArgumentException("write 'do' and then the actions: title, chat, sound, bar, toast, heading, icon, for, hide, replace, cooldown");
        }
        i++;
        Optional<Template> title = Optional.empty();
        Optional<Template> chat = Optional.empty();
        Optional<SoundChoice> sound = Optional.empty();
        int cooldown = 0;
        boolean hide = false;
        Optional<Template> replace = Optional.empty();
        Optional<Template> line = Optional.empty();
        Optional<Template> toast = Optional.empty();
        Optional<Template> heading = Optional.empty();
        String icon = "";
        int seconds = 0;
        while (i < words.size()) {
            String action = words.get(i).toLowerCase(Locale.ROOT);
            if (action.equals("hide")) {
                hide = true;
                i++;
                continue;
            }
            if (i + 1 >= words.size()) {
                if (action.equals("sound")) throw new IllegalArgumentException("which sound? For example: sound bell");
                throw new IllegalArgumentException("'" + action + "' needs a value after it");
            }
            String value = words.get(i + 1);
            switch (action) {
                case "title" -> title = Optional.of(Template.parse(unquote(value)));
                case "chat" -> chat = Optional.of(Template.parse(unquote(value)));
                case "replace" -> replace = Optional.of(Template.parse(unquote(value)));
                case "bar" -> line = Optional.of(Template.parse(unquote(value)));
                case "toast" -> toast = Optional.of(Template.parse(unquote(value)));
                case "heading" -> heading = Optional.of(Template.parse(unquote(value)));
                case "icon" -> icon = unquote(value);
                case "for" -> {
                    try {
                        seconds = Integer.parseInt(unquote(value).replaceFirst("s$", ""));
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("for is a number of seconds");
                    }
                    if (seconds < 1) throw new IllegalArgumentException("a text stays 1 to " + CustomContent.Rule.Look.LONGEST + " seconds");
                }
                case "sound" -> {
                    String soundSpec = unquote(value);
                    if ((soundSpec.equalsIgnoreCase("file:") || soundSpec.equalsIgnoreCase("game:")) && i + 2 < words.size()) {
                        soundSpec += words.get(i + 2);
                        i++;
                    }
                    int named = fileEnd(soundSpec, words, i + 2);
                    if (named >= 0) {
                        // The words up to the ending are the name, also "for" and "icon".
                        soundSpec = "file:\"" + (soundSpec.substring(5) + " " + String.join(" ", words.subList(i + 2, named + 1))).strip() + "\"";
                        i = named - 1;
                    }
                    while (i + 2 < words.size() && !List.of("hide", "title", "chat", "replace", "bar",
                            "toast", "heading", "icon", "for", "sound", "cooldown").contains(words.get(i + 2).toLowerCase(Locale.ROOT))) {
                        soundSpec += " " + words.get(i + 2);
                        i++;
                    }
                    sound = SoundChoice.parse(soundSpec);
                    if (sound.isEmpty()) throw new IllegalArgumentException("no sound called \"" + soundSpec + "\". For example: sound bell");
                }
                case "cooldown" -> {
                    try {
                        cooldown = Integer.parseInt(unquote(value));
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("cooldown is a number of seconds");
                    }
                }
                default -> throw new IllegalArgumentException(
                        "unknown action '" + words.get(i) + "'; use title, chat, sound, bar, toast, heading, icon, for, hide, replace or cooldown");
            }
            i += 2;
        }
        if (toast.isEmpty() && (heading.isPresent() || !icon.isEmpty())) {
            throw new IllegalArgumentException("heading and icon belong to a card: add toast \"text\"");
        }
        return new CustomContent.Rule(name, true, when, condition, title, chat, sound.flatMap(SoundChoice::cue),
                cooldown, hide, replace, line, toast, sound,
                new CustomContent.Rule.Look(seconds, heading, icon));
    }

    /** The word that ends an unquoted file name with spaces, or -1 when the name is one word or in quotes. */
    private static int fileEnd(String start, List<String> words, int from) {
        if (!start.regionMatches(true, 0, "file:", 0, 5) || start.contains("\"") || soundFile(start)) return -1;
        for (int i = from; i < words.size() && !words.get(i).startsWith("\""); i++) {
            if (soundFile(words.get(i))) return i;
        }
        return -1;
    }

    private static boolean soundFile(String word) {
        String lower = word.toLowerCase(Locale.ROOT);
        return lower.endsWith(".ogg") || lower.endsWith(".wav") || lower.endsWith(".mp3");
    }

    private static int indexOf(List<String> words, String word, int from) {
        for (int i = from; i < words.size(); i++) {
            if (words.get(i).equalsIgnoreCase(word)) {
                return i;
            }
        }
        return -1;
    }

    /** Quoted words keep their quotes here, so a condition can tell text from names. */
    static List<String> words(String spec) {
        List<String> out = new ArrayList<>();
        int i = 0;
        while (i < spec.length()) {
            char c = spec.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
            } else if (c == '"') {
                StringBuilder word = new StringBuilder("\"");
                i++;
                while (i < spec.length() && spec.charAt(i) != '"') {
                    if (spec.charAt(i) == '\\' && i + 1 < spec.length() && spec.charAt(i + 1) == '"') {
                        word.append("\\\"");
                        i += 2;
                        continue;
                    }
                    word.append(spec.charAt(i++));
                }
                if (i >= spec.length()) {
                    throw new IllegalArgumentException("a quote is not closed");
                }
                i++;
                out.add(word.append('"').toString());
            } else {
                int start = i;
                while (i < spec.length() && !Character.isWhitespace(spec.charAt(i)) && spec.charAt(i) != '"') {
                    i++;
                }
                out.add(spec.substring(start, i));
            }
        }
        return out;
    }

    private static String unquote(String word) {
        if (word.length() >= 2 && word.startsWith("\"") && word.endsWith("\"")) {
            return word.substring(1, word.length() - 1).replace("\\\"", "\"");
        }
        return word;
    }
}
