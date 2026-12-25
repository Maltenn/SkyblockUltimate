package io.github.maltenn.skyblockultimate.features.everyday;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

final class TodoBook {
    static final String PREFIX = "sbu-todo1:";
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).disableHtmlEscaping().create();
    private final List<TodoTask> entries = new ArrayList<>();
    private final List<String> problems = new ArrayList<>();

    TodoBook(String saved) {
        if (saved.isBlank()) return;
        try {
            JsonArray array = JSON.fromJson(saved, JsonArray.class);
            if (array == null) throw new IllegalArgumentException();
            for (int i = 0; i < array.size(); i++) {
                try {
                    var object = array.get(i).getAsJsonObject();
                    if (!object.has("count")) object.addProperty("count", 1);
                    for (var key : object.keySet()) {
                        var item = object.get(key);
                        switch (key) {
                            case "count", "hour", "hours", "minutes" -> {
                                if (!item.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException();
                            }
                            case "islands" -> {
                                for (var island : item.getAsJsonArray())
                                    if (!island.getAsJsonPrimitive().isString()) throw new IllegalArgumentException();
                            }
                            case "id", "label", "reset", "trigger", "field", "value", "chat", "icon" -> {
                                if (!item.getAsJsonPrimitive().isString()) throw new IllegalArgumentException();
                            }
                            default -> throw new IllegalArgumentException("This task has a part that is not known");
                        }
                    }
                    add(JSON.fromJson(object, TodoTask.class));
                } catch (RuntimeException e) {
                    Throwable cause = e;
                    while (cause.getCause() != null) cause = cause.getCause();
                    String reason = cause instanceof IllegalArgumentException && cause.getMessage() != null
                            ? cause.getMessage() : "This task cannot be read";
                    problems.add("Task " + (i + 1) + " · " + reason);
                }
            }
        } catch (RuntimeException e) {
            problems.add("The saved tasks cannot be read. Start again with /sbu todo clear");
        }
    }

    List<TodoTask> tasks() { return List.copyOf(entries); }
    List<String> problems() { return List.copyOf(problems); }

    TodoTask find(String id) {
        return entries.stream().filter(t -> t.id().equalsIgnoreCase(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No task called \"" + id + "\". See /sbu todo list"));
    }

    void add(TodoTask task) {
        if (entries.size() >= 50) throw new IllegalArgumentException("The list is full: 50 tasks. Remove one first");
        if (entries.stream().anyMatch(t -> t.id().equals(task.id())))
            throw new IllegalArgumentException("There is already a task called \"" + task.id() + "\"");
        entries.add(task);
    }

    void replace(TodoTask task) { entries.set(entries.indexOf(find(task.id())), task); }
    void remove(String id) { entries.remove(find(id)); }

    void move(String id, int position) {
        if (position < 1 || position > entries.size()) throw new IllegalArgumentException("Use a place from 1 to " + entries.size());
        var task = find(id);
        entries.remove(task);
        entries.add(position - 1, task);
    }

    /** The task under an id of its own when another task has it: ids of other mods' tasks are only made from labels. */
    TodoTask beside(TodoTask task) {
        if (entries.contains(task) || entries.stream().noneMatch(t -> t.id().equals(task.id()))) return task;
        String id = ListIds.free(task.label(), "task", 24, taken -> entries.stream().anyMatch(t -> t.id().equals(taken)));
        return new TodoTask(id, task.label(), task.reset(), task.hour(), task.hours(), task.count(), task.trigger(),
                task.field(), task.value(), task.chat(), task.islands(), task.minutes(), task.icon());
    }

    record Added(int added, int skipped) {}

    Added appendAll(List<TodoTask> tasks) {
        int before = entries.size();
        for (var task : tasks) {
            if (entries.size() < 50 && entries.stream().noneMatch(t -> t.id().equals(task.id()))) entries.add(task);
        }
        int added = entries.size() - before;
        return new Added(added, tasks.size() - added);
    }

    String save() {
        var array = new JsonArray();
        for (var t : entries) {
            JsonObject o = JSON.toJsonTree(t).getAsJsonObject();
            if (t.hour() == 0) o.remove("hour");
            if (t.hours() == 0) o.remove("hours");
            if (t.minutes() == 0) o.remove("minutes");
            if (t.count() == 1) o.remove("count");
            if (t.reset().equals("daily")) o.remove("reset");
            if (t.islands().isEmpty()) o.remove("islands");
            for (String key : List.of("trigger", "field", "value", "chat", "icon"))
                if (o.get(key).getAsString().isEmpty()) o.remove(key);
            array.add(o);
        }
        return JSON.toJson(array);
    }

    String share() {
        String text = PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(save().getBytes(StandardCharsets.UTF_8));
        if (text.length() > 8000) throw new IllegalArgumentException("The list is too long for one code. Remove a few tasks");
        return text;
    }

    static TodoBook importShare(String text) {
        if (text.length() <= 8000 && TodoImport.is(text)) return TodoImport.read(text);
        if (text.length() > 8000 || !text.startsWith(PREFIX)) throw new IllegalArgumentException("This is not a to-do code. It starts with " + PREFIX);
        String json;
        try {
            byte[] bytes = Base64.getUrlDecoder().decode(text.substring(PREFIX.length()));
            json = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (IllegalArgumentException | CharacterCodingException e) {
            throw new IllegalArgumentException("The code is damaged. Copy it again");
        }
        if (json.isBlank()) throw new IllegalArgumentException("The code holds no tasks");
        var book = new TodoBook(json);
        if (!book.problems.isEmpty()) throw new IllegalArgumentException(book.problems.getFirst());
        return book;
    }
}
