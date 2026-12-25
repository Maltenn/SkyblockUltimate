package io.github.maltenn.skyblockultimate.features.everyday;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.Strictness;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

final class NavBook {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    static final String PREFIX = "sbu-nav1:";
    private final List<NavButton> entries = new ArrayList<>();
    private final List<String> problems = new ArrayList<>();

    NavBook(String saved) {
        if (saved.isBlank()) {
            reset();
            return;
        }
        try {
            var array = JSON.fromJson(saved, JsonArray.class);
            if (array == null) throw new IllegalArgumentException();
            for (var item : array) {
                try {
                    if (!item.isJsonObject()) throw new IllegalArgumentException("This is not a button");
                    add(JSON.fromJson(item, NavButton.class));
                } catch (RuntimeException e) {
                    Throwable cause = e;
                    while (cause.getCause() != null) cause = cause.getCause();
                    problems.add(cause.getMessage() == null ? "This button cannot be read" : cause.getMessage());
                }
            }
        } catch (RuntimeException e) {
            reset();
            problems.add("The saved buttons cannot be read. Start again with /sbu nav reset");
        }
    }

    List<NavButton> buttons() { return List.copyOf(entries); }
    List<String> problems() { return List.copyOf(problems); }
    String json() { return JSON.toJson(entries); }

    String share() {
        return PREFIX + Base64.getEncoder().encodeToString(json().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * A layout from another player. Buttons whose command is a risk are left out and named in {@link #problems()};
     * anything damaged refuses the whole layout.
     */
    static NavBook importShare(String text, Function<String, Optional<String>> risk) {
        if (!text.startsWith(PREFIX)) throw new IllegalArgumentException("This is not a menu button code. It starts with " + PREFIX);
        var data = Base64.getDecoder().decode(text.substring(PREFIX.length()));
        if (data.length == 0 || new String(data, StandardCharsets.UTF_8).isBlank())
            throw new IllegalArgumentException("The code holds no buttons");
        var result = new NavBook(new String(data, StandardCharsets.UTF_8));
        if (!result.problems.isEmpty()) throw new IllegalArgumentException(result.problems.getFirst());
        for (var button : result.buttons()) risk.apply(button.command()).ifPresent(reason -> {
            result.entries.remove(button);
            result.problems.add("Skipped " + button.id() + " (" + reason + ")");
        });
        return result;
    }

    void reset() {
        problems.clear();
        entries.clear();
        entries.addAll(NavDefaults.DEFAULTS);
    }

    void add(NavButton button) {
        if (entries.size() >= 16) throw new IllegalArgumentException("The list is full: 16 buttons. Remove one first");
        if (entries.stream().anyMatch(b -> b.id().equals(button.id())))
            throw new IllegalArgumentException("There is already a button called \"" + button.id() + "\"");
        entries.add(button);
    }

    NavButton find(String id) {
        return entries.stream().filter(b -> b.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No button called \"" + id + "\". See /sbu nav list"));
    }

    void replace(NavButton button) { entries.set(entries.indexOf(find(button.id())), button); }
    void remove(String id) { entries.remove(find(id)); }

    void move(String id, int position) {
        if (position < 1 || position > entries.size()) throw new IllegalArgumentException("Use a place from 1 to " + entries.size());
        var tab = find(id);
        entries.remove(tab);
        entries.add(position - 1, tab);
    }
}
