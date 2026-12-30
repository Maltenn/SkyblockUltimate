package io.github.maltenn.skyblockultimate.core.item;

import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The item list's {@code obtainment} as a sentence. It names things in braces, {@code {npc:baker}}, sometimes with an
 * ending, {@code {item:CROPIE|s}}, and puts colours between percent signs.
 */
final class ObtainText {
    private static final Pattern COLOR = Pattern.compile("%%\\w+%%");
    private static final Pattern TOKEN = Pattern.compile("\\{([a-z_]+):?([^{}|]*)(?:\\|([^{}]*))?}");
    /** Where the id alone does not give the name on a sign. */
    private static final Map<String, String> NAMES = Map.of("spiders_den", "Spider's Den", "shen_auction", "Shen's Auction",
            "fear_mongerer", "Fear Mongerer", "agnes_shop", "Agnes", "security_hall_main", "Security Hall",
            "forge", "the Forge", "rift", "the Rift", "hub", "the Hub", "archaeologist", "the Archaeologist");

    private ObtainText() {}

    /** @param item an item's name by its id */
    static String read(String raw, UnaryOperator<String> item) {
        String text = COLOR.matcher(raw).replaceAll("");
        var out = new StringBuilder();
        Matcher token = TOKEN.matcher(text);
        while (token.find()) {
            String id = token.group(2);
            String word = switch (token.group(1)) {
                case "item" -> item.apply(id);
                case "recipe_unlock" -> "a collection or Slayer level";
                case "slayer" -> title(id) + " Slayer";
                case "location" -> id;
                case "obfuscated" -> "";
                default -> NAMES.getOrDefault(id, title(id));
            };
            String ending = token.group(3) == null ? "" : token.group(3);
            // Something Tooth, plural s: the list leaves the grammar to us.
            token.appendReplacement(out, Matcher.quoteReplacement(word + ending));
        }
        token.appendTail(out);
        return out.toString().replace("the the ", "the ").replace("The the ", "The ").replaceAll("\\s+", " ").strip();
    }

    private static String title(String id) {
        var words = new StringJoiner(" ");
        for (String word : id.toLowerCase(Locale.ROOT).split("_")) {
            if (word.isEmpty()) continue;
            boolean small = words.length() > 0 && (word.equals("of") || word.equals("the"));
            words.add(small ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1));
        }
        return words.toString();
    }
}
