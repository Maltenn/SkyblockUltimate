package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.*;

final class TabLinePicks {
    private final Map<String, List<String>> picks = new LinkedHashMap<>();

    TabLinePicks(TabLinePicks other) {
        picks.putAll(other.picks);
    }

    TabLinePicks(String saved) {
        for (String pair : saved.split(";")) {
            int eq = pair.indexOf('=');
            if (eq > 0) set(pair.substring(0, eq), pair.substring(eq + 1));
        }
    }

    boolean set(String key, String choice) {
        if (!TabSections.key(key).equals(key) || choice.contains(";") || choice.contains("=")) return false;
        var tokens = new LinkedHashSet<String>();
        for (String item : choice.toLowerCase(Locale.ROOT).split(",", -1)) {
            String token = item.strip();
            if (token.isEmpty() || token.startsWith("-") || token.equals("0")) return false;
            if (Character.isDigit(token.charAt(0)) && !token.contains(")")) {
                try {
                    if (Integer.parseInt(token) <= 0) return false;
                } catch (NumberFormatException e) {
                    return false;
                }
            }
            tokens.add(token);
        }
        if (tokens.size() > 1 && (tokens.contains("all") || tokens.contains("default"))) return false;
        if (tokens.contains("default")) picks.remove(key);
        else picks.put(key, List.copyOf(tokens));
        return true;
    }

    List<String> choice(String key) { return picks.getOrDefault(key, List.of()); }

    String save() {
        StringJoiner out = new StringJoiner(";");
        picks.forEach((k, v) -> out.add(k + "=" + String.join(",", v)));
        return out.toString();
    }

    static List<String> select(List<String> lines, List<String> choice, int limit, boolean expanded) {
        if (choice.isEmpty()) return lines;
        var order = new LinkedHashSet<Integer>();
        if (!choice.contains("all")) {
            for (String token : choice) {
                for (int i = 0; i < lines.size(); i++) {
                    var pair = TabSectionPatterns.KEY_VALUE.compiled().matcher(lines.get(i));
                    if (token.equals(Integer.toString(i + 1))
                            || pair.matches() && token.equalsIgnoreCase(pair.group("label").strip())) {
                        order.add(i);
                        break;
                    }
                }
            }
        }
        if (expanded || choice.contains("all")) {
            for (int i = 0; i < lines.size(); i++) order.add(i);
        }
        return order.stream().limit(expanded ? lines.size() : limit).map(lines::get).toList();
    }
}
