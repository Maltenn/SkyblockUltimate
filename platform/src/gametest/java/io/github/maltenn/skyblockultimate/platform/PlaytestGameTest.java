package io.github.maltenn.skyblockultimate.platform;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.guide.RecordingGuide;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * {@code /sbu playtest} and {@code /sbu guide} as typed: the steps, the card, the marker file, and that everything a run
 * switched on is gone after it. The microphone is never opened.
 */
record PlaytestGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    private static final Id CARD = Id.of("sbu.playtest");
    private static final Id GUIDE = Id.of("sbu.recording_guide");
    private static final String AREA = "fishing";

    void run() {
        check.accept("no run and no microphone before", client(() -> !mod.playtest().running()
                && !mod.playtest().micWanted() && !mod.playtest().mic().isOn() && !mod.recorder().isRecording()));
        try {
            idle();
            oneRun();
            resetInside();
            guide();
            capture();
        } finally {
            context.runOnClient(c -> {
                mod.playtest().stop("test");
                mod.playtest().reset();
                mod.recorder().stop();
                mod.guide().reset();
                if (mod.guide().toggle()) mod.guide().toggle();
                mod.kernel().features().refresh();
            });
            context.waitTicks(5);
        }
        check.accept("no microphone after", client(() -> !mod.playtest().mic().isOn() && mod.playtest().mic().file() == null));
    }

    private void idle() {
        var lines = CommandsGameTest.answers(context, "playtest");
        for (var area : mod.playtest().playtest().script().areas()) {
            check.accept("the overview names " + area.id(), lines.stream().anyMatch(l -> l.contains(area.name() + "  0/" + area.steps().size() + " done")));
        }
        check.accept("and says that the microphone is off", lines.stream().anyMatch(l -> l.contains("Microphone: off")));
        for (String word : List.of("next", "back", "skip", "mark", "mark here")) {
            says("playtest " + word, "No playtest running");
        }
        says("playtest stop", "No playtest running");
        says("playtest start nowhere", "No area called nowhere. Areas: hub");
        check.accept("an unknown area starts nothing", client(() -> !mod.playtest().running() && !mod.recorder().isRecording()));
    }

    private void oneRun() {
        var settings = mod.kernel().settings();
        var steps = mod.playtest().playtest().script().area(AREA).orElseThrow().steps().stream().filter(s -> !s.optional()).toList();
        check.accept("the area has a few required steps", steps.size() >= 2);
        var switches = steps.stream().flatMap(s -> s.enable().stream()).distinct().map(PlaytestGameTest::toggle).toList();
        // One the player keeps off, and one something else already holds off.
        var off = switches.getFirst();
        var held = switches.getLast();
        boolean own = client(() -> settings.own(off));
        context.runOnClient(c -> {
            settings.set(off, false);
            settings.override(held, false);
            mod.kernel().features().refresh();
        });
        var before = client(() -> settings.toJson());
        try {
            says("playtest start " + AREA, "Playtest started (" + steps.size() + " steps)");
            check.accept("it runs and records", client(() -> mod.playtest().running() && mod.recorder().isRecording()));
            check.accept("the features to test are on", client(() -> switches.stream().filter(s -> s != held).allMatch(settings::get)));
            check.accept("only as overrides, nothing to save", client(() -> settings.isOverridden(off) && !settings.own(off)
                    && changed(before, settings.toJson()).isEmpty()));
            check.accept("a switch held off stays off", client(() -> !settings.get(held)));
            shows("the card shows the first step", steps.get(0).title(), "1/" + steps.size(), steps.get(0).where());
            check.accept("with the step's own cards only", focus().getFirst().equals(CARD)
                    && focus().stream().skip(1).map(Id::value).toList().equals(steps.get(0).enable()));
            check.accept("the checks stay off the screen", !card().contains(steps.get(0).judge().getFirst()));
            context.takeScreenshot("sbu-playtest-step");

            context.runOnClient(c -> mod.playtest().back());
            shows("back at the first step stays there", steps.get(0).title(), "1/" + steps.size());
            says("playtest mark", "Marked");
            says("playtest mark odd colours", "Marked: §fodd colours");
            CommandsGameTest.answers(context, "playtest next");
            shows("next shows the second step", steps.get(1).title(), "2/" + steps.size());
            check.accept("and its cards", focus().stream().skip(1).map(Id::value).toList().equals(steps.get(1).enable()));
            CommandsGameTest.answers(context, "playtest back");
            shows("back returns", steps.get(0).title(), "1/" + steps.size());
            check.accept("a step gone back to stays done", done().equals(List.of(steps.get(0).id())));
            CommandsGameTest.answers(context, "playtest next");
            for (int i = 1; i < steps.size(); i++) CommandsGameTest.answers(context, "playtest skip");
            shows("after the last step it says so", "All steps done");
            check.accept("a skipped step is not done", done().equals(List.of(steps.get(0).id())));
            says("playtest next", "That was the last step");

            Path log = client(() -> mod.playtest().logFile());
            Path recording = client(() -> mod.recorder().file());
            says("playtest stop", "Playtest stopped. Files: ");
            check.accept("nothing runs or records any more", client(() -> !mod.playtest().running() && !mod.recorder().isRecording()));
            check.accept("the overrides are gone", client(() -> switches.stream().filter(s -> s != held).noneMatch(settings::isOverridden)
                    && !settings.get(off)));
            check.accept("somebody else's override stays", client(() -> settings.isOverridden(held) && !settings.get(held)));
            String changed = changed(before, client(() -> settings.toJson()));
            check.accept("and the player's settings are as before" + changed, changed.isEmpty());
            check.accept("the card is gone and the others are back", until(() -> mod.hud().runtime().focus() == null
                    && !mod.hud().runtime().onScreen(CARD)));
            log(log, recording, steps.getFirst().id(), steps.get(1).id());
            check.accept("progress is kept", CommandsGameTest.says(context, "playtest", "Fishing  1/"));
        } finally {
            context.runOnClient(c -> {
                mod.playtest().stop("test");
                settings.clearOverride(held);
                settings.set(off, own);
                mod.kernel().features().refresh();
            });
        }
    }

    /**
     * The saved settings that are not the same any more, shortened. The profile viewer's sheets are left out: it saves
     * what it has seen 30 seconds after a change, which can fall into any section and is no choice of the player.
     */
    private static String changed(String before, String after) {
        if (before.equals(after)) return "";
        JsonObject was = JsonParser.parseString(before).getAsJsonObject();
        JsonObject is = JsonParser.parseString(after).getAsJsonObject();
        var ids = new java.util.TreeSet<>(was.keySet());
        ids.addAll(is.keySet());
        ids.remove("everyday.profile.sheets");
        ids.removeIf(id -> java.util.Objects.equals(was.get(id), is.get(id)));
        if (ids.isEmpty()) return "";
        return " " + ids.stream()
                .map(id -> id + ": " + was.get(id) + " -> " + is.get(id))
                .map(l -> l.substring(0, Math.min(300, l.length()))).toList();
    }

    /** The marker file: every step entered and left, in order, and the end; the recording beside it is closed. */
    private void log(Path file, Path recording, String first, String second) {
        var lines = new ArrayList<JsonObject>();
        for (int i = 0; i < 200 && (lines.isEmpty() || !text(lines.getLast(), "type").equals("end")); i++) {
            context.waitTick();
            lines.clear();
            try {
                Files.readAllLines(file).forEach(l -> lines.add(JsonParser.parseString(l).getAsJsonObject()));
            } catch (IOException | RuntimeException halfWritten) {
                lines.clear();
            }
        }
        var types = lines.stream().map(l -> switch (text(l, "type")) {
            case "step" -> "step " + text(l, "step");
            case "left" -> text(l, "how") + " " + text(l, "step");
            case "mark" -> "mark " + text(l, "note");
            default -> text(l, "type");
        }).filter(l -> !l.equals("captured")).toList();
        var start = List.of("session", "step " + first, "back " + first, "step " + first, "mark ", "mark odd colours",
                "done " + first, "step " + second, "back " + second, "step " + first, "done " + first, "step " + second,
                "skipped " + second);
        check.accept("the marker file tells the run " + types, types.size() > start.size()
                && types.subList(0, start.size()).equals(start) && types.getLast().equals("end"));
        check.accept("it names its recording", !lines.isEmpty() && Files.exists(recording)
                && text(lines.getFirst(), "recording").equals(recording.getFileName().toString()));
    }

    /** Clearing the progress in the middle of a run begins again, with the cards of the first step. */
    private void resetInside() {
        CommandsGameTest.answers(context, "playtest start " + AREA + " full");
        var steps = mod.playtest().playtest().script().area(AREA).orElseThrow().steps();
        check.accept("full takes the optional steps too", client(() -> mod.playtest().playtest().length()) == steps.size());
        CommandsGameTest.answers(context, "playtest skip");
        CommandsGameTest.answers(context, "playtest skip");
        says("playtest reset", "Playtest progress cleared");
        shows("a reset shows the first step", steps.get(0).title(), "1/" + steps.size());
        check.accept("with its cards " + focus(), focus().stream().skip(1).map(Id::value).toList().equals(steps.get(0).enable()));
        check.accept("and nothing is done", done().isEmpty());
        CommandsGameTest.answers(context, "playtest stop");
        check.accept("stop leaves no override", client(() -> steps.stream().flatMap(s -> s.enable().stream())
                .map(PlaytestGameTest::toggle).noneMatch(mod.kernel().settings()::isOverridden)));
    }

    private void guide() {
        says("guide", "Recording guide shown");
        check.accept("the checklist is on screen", until(() -> mod.hud().runtime().onScreen(GUIDE)));
        int total = client(() -> mod.guide().guide().steps().size());
        int left = client(this::stepsLeft);
        String text = client(() -> mod.hud().runtime().text(GUIDE));
        check.accept("it counts what is captured and names the next (" + text + ")", total > 4 && text.contains("Recording")
                && text.contains((total - left) + "/" + total) && text.contains("+" + (left - 4) + " more"));
        context.takeScreenshot("sbu-recording-guide");
        var list = CommandsGameTest.answers(context, "guide list");
        check.accept("the list begins with the count", list.stream().anyMatch(l -> l.contains(left + " of " + total)) || list.size() >= 100);
        says("guide", "Recording guide hidden");
        check.accept("and goes again", until(() -> !mod.hud().runtime().onScreen(GUIDE)));
    }

    private int stepsLeft() {
        return (int) mod.guide().guide().steps().stream().filter(step -> !step.done()).count();
    }

    /** While recording, what the game shows ticks the list; in a playtest without a word in chat. */
    private void capture() {
        context.runOnClient(c -> {
            try {
                mod.recorder().start();
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        });
        check.accept("a recording shows the checklist by itself", until(() -> mod.hud().runtime().onScreen(GUIDE)));
        var told = tick();
        check.accept("a new line is ticked off and said " + told, told.stream().anyMatch(l -> l.contains("Captured: ")));
        int left = client(this::stepsLeft);
        context.runOnClient(c -> mod.guide().tick(true));
        check.accept("the card counts it", until(() -> mod.hud().runtime().text(GUIDE)
                .contains((mod.guide().guide().steps().size() - left) + "/" + mod.guide().guide().steps().size())));
        CommandsGameTest.answers(context, "playtest start " + AREA);
        check.accept("a playtest card takes the checklist's place", until(() -> !mod.hud().runtime().onScreen(GUIDE)
                && mod.hud().runtime().onScreen(CARD)));
        told = tick();
        check.accept("in a playtest it is ticked off silently " + told, told.stream().noneMatch(l -> l.contains("Captured: ")));
        CommandsGameTest.answers(context, "playtest stop");
        check.accept("a recording that ran before goes on", client(() -> mod.recorder().isRecording()));
        context.runOnClient(c -> mod.recorder().stop());
        says("guide reset", "Recording guide starts over");
        check.accept("cleared is cleared", client(() -> mod.guide().guide().remaining().size() == mod.guide().guide().total()));
    }

    /** Feeds one uncaptured chat line to the guide, as the recorder does, and gives what chat said. */
    private List<String> tick() {
        int before = client(() -> mod.guide().guide().remaining().size());
        context.runOnClient(c -> {
            c.gui.hud.getChat().clearMessages(false);
            var open = mod.guide().guide().remaining().stream().map(RecordingGuide.Item::key).toList();
            var entry = mod.session().patterns().entries().stream().filter(e -> open.contains(e.declared().key())
                    && e.declared().key().value().startsWith("chat.") && !e.declared().examples().isEmpty()).findFirst().orElseThrow();
            mod.guide().recorded(new Facts.Chat(GameText.of(CleanText.clean(entry.declared().examples().getFirst())), false));
        });
        check.accept("the guide has less to capture", client(() -> mod.guide().guide().remaining().size()) < before);
        context.waitTick();
        return context.computeOnClient(c -> ((io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle.View)
                c.gui.hud.getChat()).sbu$messages().stream().map(m -> m.content().getString()).toList());
    }

    private static Setting<Boolean> toggle(String id) {
        return Setting.toggle(id + ".enabled", true);
    }

    private static String text(JsonObject line, String key) {
        return line.has(key) ? line.get(key).getAsString() : "";
    }

    private List<Id> focus() {
        return client(() -> mod.hud().runtime().focus());
    }

    private List<String> done() {
        return client(() -> mod.playtest().playtest().done());
    }

    private String card() {
        return client(() -> mod.hud().runtime().text(CARD));
    }

    private void shows(String what, String... parts) {
        boolean all = until(() -> mod.hud().runtime().onScreen(CARD)
                && List.of(parts).stream().allMatch(mod.hud().runtime().text(CARD)::contains));
        check.accept(what + (all ? "" : " (" + card() + ")"), all);
    }

    private void says(String command, String part) {
        var said = CommandsGameTest.answers(context, command);
        check.accept("/sbu " + command + " says \"" + part + "\" " + said, said.stream().anyMatch(l -> l.contains(part)));
    }

    private boolean until(BooleanSupplier state) {
        for (int i = 0; i < 60; i++) {
            if (client(state::getAsBoolean)) return true;
            context.waitTick();
        }
        return false;
    }

    private <T> T client(Supplier<T> read) {
        return context.computeOnClient(c -> read.get());
    }
}
