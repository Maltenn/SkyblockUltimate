package io.github.maltenn.skyblockultimate.platform;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.InputConstants;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.hud.HudRuntime;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import io.github.maltenn.skyblockultimate.domain.guide.RecordingGuide;
import io.github.maltenn.skyblockultimate.domain.playtest.Playtest;
import io.github.maltenn.skyblockultimate.domain.playtest.PlaytestLog;
import io.github.maltenn.skyblockultimate.domain.playtest.PlaytestScript;
import io.github.maltenn.skyblockultimate.platform.chat.PressOnce;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.LongSupplier;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The guided playtest ({@code /sbu playtest}, docs/guides/playtest.md): walks the player through the
 * route in {@link PlaytestScript}, one step at a time, while {@code /sbu record} runs. Every step
 * change, marked moment and capture goes into {@code <recording>.playtest.jsonl} with the wall clock,
 * and the opt-in microphone ({@link MicRecorder}) writes {@code <recording>.wav} beside it, so
 * {@code tools/playtest/report.py} can put each spoken remark under its step.
 *
 * <p>Guidance only: the mod never moves, clicks or sends anything for the player. While the
 * microphone is on, the panel shows a red mic chip and every start says so in chat.
 */
final class PlaytestHost {
    private static final Logger LOG = LoggerFactory.getLogger(SkyblockUltimateClient.MOD_ID);
    private static final ValueKey<Integer> REVISION = ValueKey.of("sbu.playtest.revision", Integer.class);
    private static final Gson GSON = new Gson();

    private final Playtest playtest;
    private final Path progressFile;
    private final Executor io;
    private final FactRecorder recorder;
    private final LongSupplier ticks;
    private final ValuePublisher<Integer> revision;
    private final MicRecorder mic = new MicRecorder();
    private HudRuntime hud;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "SkyblockUltimate playtest log");
        thread.setDaemon(true);
        return thread;
    });
    private BufferedWriter log;
    private Path logFile;
    private boolean startedRecording;
    /** The player's choice, kept between sessions; the microphone only runs during a playtest. */
    private boolean micWanted;
    private boolean micSilentShown;
    /** True while the microphone should be running, to notice when it stops by itself. */
    private boolean micLive;
    private int counter;
    private KeyMapping nextKey;
    private KeyMapping backKey;
    private KeyMapping markKey;
    private final PressOnce nextOnce = new PressOnce(), backOnce = new PressOnce(), markOnce = new PressOnce();
    private Runnable flagOutside = () -> { };

    private final Kernel kernel;
    /** Feature switches this run turned on (as temporary overrides, never saved), to undo at the end. */
    private final List<Setting<Boolean>> switchedOn = new ArrayList<>();

    PlaytestHost(Kernel kernel, Values values, Path configDir, Executor io,
                 FactRecorder recorder, LongSupplier ticks) {
        this.kernel = kernel;
        this.progressFile = configDir.resolve("playtest.json");
        this.io = io;
        this.recorder = recorder;
        this.ticks = ticks;
        this.revision = values.publish(REVISION);
        List<String> done = new ArrayList<>();
        try {
            Optional<JsonObject> saved = AtomicFiles.read(progressFile, AtomicFiles::isJson)
                    .map(bytes -> JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject());
            if (saved.isPresent()) {
                JsonArray steps = saved.get().getAsJsonArray("done");
                if (steps != null) {
                    steps.forEach(e -> done.add(e.getAsString()));
                }
                micWanted = saved.get().has("mic") && saved.get().get("mic").getAsBoolean();
            }
        } catch (IOException | RuntimeException e) {
            LOG.warn("Skyblock Ultimate could not read {}; playtest progress starts over", progressFile, e);
        }
        this.playtest = new Playtest(() -> route(configDir.resolve("playtest-route.json")), done);
    }

    /**
     * The route: {@code config/skyblockultimate/playtest-route.json} when present and valid (so a
     * changed route needs no new build), otherwise the one built into the mod.
     */
    private static PlaytestScript route(Path override) {
        if (Files.isRegularFile(override)) {
            try (var reader = Files.newBufferedReader(override, StandardCharsets.UTF_8)) {
                return PlaytestScript.parse(reader);
            } catch (IOException | RuntimeException e) {
                LOG.warn("Skyblock Ultimate: {} is not a valid playtest route; using the built-in one", override, e);
            }
        }
        return PlaytestScript.builtIn();
    }

    void register(HudRuntime hud, KeyMapping.Category keys) {
        this.hud = hud;
        hud.add(HudWidget.builder("sbu.playtest")
                .system()
                .show(Show.ALWAYS)
                .rows(2)
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 4))
                .content(values -> values.get(REVISION).map(r -> panel()).orElse(Element.EMPTY))
                .preview(REVISION, 0)
                .build());
        nextKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.playtest.next",
                InputConstants.KEY_RBRACKET, keys));
        backKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.playtest.back",
                InputConstants.KEY_LBRACKET, keys));
        markKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.playtest.mark",
                InputConstants.KEY_BACKSLASH, keys));
    }

    Playtest playtest() {
        return playtest;
    }

    boolean running() {
        return playtest.running();
    }

    boolean micWanted() {
        return micWanted;
    }

    MicRecorder mic() {
        return mic;
    }

    Path logFile() {
        return logFile;
    }

    /** Called once per tick: the keys, and the mic chip when the microphone goes quiet. */
    void tick() {
        boolean next = consume(nextKey, nextOnce);
        boolean back = consume(backKey, backOnce);
        boolean mark = consume(markKey, markOnce);
        if (mark) {
            flag();
        }
        if (!playtest.running()) {
            return;
        }
        if (next) {
            next(true);
        }
        if (back) {
            back();
        }
        if (micLive && !mic.isOn()) {
            micLive = false;
            write(PlaytestLog.mic(System.currentTimeMillis(), "failed", null, 0, "stopped by itself"));
            say("§eThe microphone stopped by itself; see the game log. §f/sbu playtest mic on §7retries.");
            refresh();
        }
        if (mic.silent() != micSilentShown) {
            micSilentShown = mic.silent();
            if (micSilentShown) {
                say("§eThe microphone hears nothing. Check the input device, or /sbu playtest mic off.");
            }
            refresh();
        }
    }

    private static boolean consume(KeyMapping key, PressOnce once) {
        boolean pressed = false;
        while (key != null && key.consumeClick()) {
            pressed = true;
        }
        return key != null && once.fresh(pressed, Minecraft.getInstance().gui.screen() != null, () -> PressOnce.down(key));
    }

    /** Starts (or restarts) a run over one area, or the whole route with an empty id; optional steps on request. */
    String start(String areaId, boolean optional) {
        if (playtest.running()) {
            stop("restart");
        }
        if (!playtest.start(areaId, optional)) {
            return "No area called " + areaId + ". Areas: " + String.join(", ",
                    playtest.script().areas().stream().map(PlaytestScript.Area::id).toList());
        }
        try {
            startedRecording = !recorder.isRecording();
            Path recording = recorder.start();
            String name = recording.getFileName().toString().replaceFirst("\\.jsonl$", "");
            logFile = recording.resolveSibling(name + ".playtest.jsonl");
            log = Files.newBufferedWriter(logFile, StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (IOException e) {
            playtest.stop();
            if (startedRecording) {
                recorder.stop(); // it may be running already: opening the log came after it
            }
            return "Could not start recording: " + e.getMessage();
        }
        write(PlaytestLog.session(System.currentTimeMillis(), ticks.getAsLong(),
                recorder.file().getFileName().toString(), playtest.scope(), playtest.length()));
        int on = switchOn();
        if (on > 0) {
            say("§7Turned on " + on + " features for this playtest; your own settings come back at /sbu playtest stop.");
        }
        say("§eRecord your screen now§7 (OBS or Win+Alt+R). Do what the panel says, hold each view"
                + " a couple of seconds, then press §f]§7. Something off? Press §f\\§7.");
        if (micWanted) {
            startMic();
        }
        announce();
        refresh();
        return "Playtest started (" + playtest.length() + " steps). The steps are on the left; §f] §7next, §f[ §7back, "
                + "§f\\ §7mark a moment";
    }

    String stop(String reason) {
        if (!playtest.running()) {
            return "No playtest running";
        }
        playtest.current().ifPresent(s -> write(PlaytestLog.left(System.currentTimeMillis(), ticks.getAsLong(),
                s.id(), "stopped")));
        playtest.stop();
        focus();
        switchBack();
        stopMic();
        write(PlaytestLog.end(System.currentTimeMillis(), ticks.getAsLong(), reason));
        BufferedWriter target = log;
        log = null;
        writer.execute(() -> {
            try {
                target.close();
            } catch (IOException e) {
                LOG.warn("Could not close the playtest log", e);
            }
        });
        if (startedRecording) {
            recorder.stop();
        }
        save();
        refresh();
        return "Playtest stopped. Files: " + logFile.getParent();
    }

    /**
     * Turns on every feature the run's steps test, as overrides on top of the player's settings: nothing
     * is saved, and a feature the remote kill switch turned off stays off.
     */
    private int switchOn() {
        var settings = kernel.settings();
        int count = 0;
        for (String id : playtest.enables()) {
            var toggle = Setting.toggle(id + ".enabled", true);
            if (settings.isOverridden(toggle)) {
                continue;
            }
            if (!settings.get(toggle)) {
                count++;
            }
            settings.override(toggle, true);
            switchedOn.add(toggle);
        }
        kernel.features().refresh();
        return count;
    }

    private void switchBack() {
        if (switchedOn.isEmpty()) {
            return;
        }
        var settings = kernel.settings();
        for (var toggle : switchedOn) {
            if (settings.get(toggle)) { // off now: the kill switch took it over during the run
                settings.clearOverride(toggle);
            }
        }
        switchedOn.clear();
        kernel.features().refresh();
    }

    void next(boolean done) {
        Optional<PlaytestScript.Step> leaving = playtest.current();
        leaving.ifPresent(s -> write(PlaytestLog.left(System.currentTimeMillis(), ticks.getAsLong(), s.id(),
                done ? "done" : "skipped")));
        if (done) {
            playtest.next();
        } else {
            playtest.skip();
        }
        save();
        if (playtest.finished()) {
            say("§aThat was the last step of this run. Thank you! §7/sbu playtest stop saves it all.");
        } else {
            announce();
        }
        refresh();
    }

    void back() {
        Optional<PlaytestScript.Step> leaving = playtest.current();
        leaving.ifPresent(s -> write(PlaytestLog.left(System.currentTimeMillis(), ticks.getAsLong(), s.id(), "back")));
        playtest.back();
        announce();
        refresh();
    }

    KeyMapping markKey() {
        return markKey;
    }

    /** What the flag key does outside a playtest: open the note box ({@link NoteHost}). */
    void onFlagOutside(Runnable value) {
        flagOutside = value;
    }

    /** The flag key: marks the moment in a playtest, starts a note otherwise. */
    void flag() {
        if (playtest.running()) {
            mark("");
        } else {
            flagOutside.run();
        }
    }

    void mark(String note) {
        write(PlaytestLog.mark(System.currentTimeMillis(), ticks.getAsLong(), note));
        say("§b✦ Marked" + (note.isBlank() ? "" : ": §f" + note));
    }

    /** The recording guide ticked something off: kept with the step it happened in. */
    void captured(RecordingGuide.Item item) {
        if (playtest.running()) {
            write(PlaytestLog.captured(System.currentTimeMillis(), ticks.getAsLong(), item.key().value(), item.hint()));
        }
    }

    String setMic(boolean on) {
        micWanted = on;
        save();
        if (!on) {
            stopMic();
            refresh();
            return "Microphone off.";
        }
        if (playtest.running()) {
                startMic();
            return mic.isOn() ? "Microphone on." : "Microphone could not start.";
        }
        return "Microphone will record during the next playtest (only then). It stays on your PC.";
    }

    private void startMic() {
        if (mic.isOn() || logFile == null) {
            return;
        }
        String name = logFile.getFileName().toString().replaceFirst("\\.playtest\\.jsonl$", "");
        Path wav = nextFree(logFile.resolveSibling(name + ".wav"));
        try {
            mic.start(wav);
            micLive = true;
            write(PlaytestLog.mic(mic.startWall(), "on", wav.getFileName().toString(), mic.sampleRate(), null));
            say("§c● Microphone ON§7, recording to " + wav.getFileName() + " on this PC. §f/sbu playtest mic off");
        } catch (IOException | RuntimeException e) {
            write(PlaytestLog.mic(System.currentTimeMillis(), "failed", null, 0, e.getMessage()));
            say("§eMicrophone could not start: " + e.getMessage()
                    + ". §7Use OBS or another recorder instead; see the playtest guide.");
            LOG.warn("Skyblock Ultimate: microphone could not start", e);
        }
        refresh();
    }

    private void stopMic() {
        micLive = false;
        if (mic.isOn()) {
            mic.stop();
            write(PlaytestLog.mic(System.currentTimeMillis(), "off", null, 0, null));
            say("§7Microphone off.");
        }
    }

    /** {@code x.wav}, or {@code x-2.wav} and so on when the microphone restarts in one session. */
    private static Path nextFree(Path wav) {
        Path candidate = wav;
        String base = wav.getFileName().toString().replaceFirst("\\.wav$", "");
        for (int n = 2; Files.exists(candidate); n++) {
            candidate = wav.resolveSibling(base + "-" + n + ".wav");
        }
        return candidate;
    }

    /** Lists the areas with their progress and times, for {@code /sbu playtest}. */
    List<String> overview() {
        List<String> lines = new ArrayList<>();
        int required = 0;
        for (PlaytestScript.Area area : playtest.script().areas()) {
            required += area.extra() ? 0 : area.requiredMinutes();
            lines.add("§f" + area.id() + "§7  " + area.name() + "  " + playtest.doneIn(area) + "/"
                    + area.steps().size() + " done, about " + area.requiredMinutes() + " to " + area.minutes()
                    + " min  §8(" + area.where() + ")");
        }
        lines.add("§7All areas: about " + required + " min, " + playtest.script().minutes()
                + " with the optional steps. §f/sbu playtest start <area>§7, add §ffull§7 for those");
        lines.add("§7Short on time: §f/sbu playtest start quick§7, the most useful checks first");
        return lines;
    }

    private void announce() {
        focus();
        playtest.current().ifPresent(step -> {
            write(PlaytestLog.step(System.currentTimeMillis(), ticks.getAsLong(), step, playtest.position(),
                    playtest.length()));
            say("§9" + playtest.position() + "/" + playtest.length() + " " + step.title()
                    + (step.optional() ? " §7(if you can; ] skips)" : ""));
        });
    }

    /**
     * Shows only this step's cards, every line, in one column under the playtest card (nothing
     * overlaps), or the normal HUD again when no playtest runs.
     */
    private void focus() {
        if (hud == null) {
            return;
        }
        Optional<PlaytestScript.Step> step = playtest.current();
        if (!playtest.running()) {
            hud.setFocus(null);
            return;
        }
        List<Id> ids = new ArrayList<>();
        ids.add(Id.of("sbu.playtest"));
        step.ifPresent(s -> s.enable().forEach(id -> ids.add(Id.of(id))));
        hud.setFocus(ids);
    }

    private Element panel() {
        if (!playtest.running()) {
            return Element.EMPTY;
        }
        Element chip = mic.isOn()
                ? Ui.chip(mic.silent() ? "● mic silent" : "● mic", mic.silent() ? Tone.WARNING : Tone.DANGER)
                : Element.EMPTY;
        Optional<PlaytestScript.Step> step = playtest.current();
        List<Element> rows = new ArrayList<>();
        if (step.isEmpty()) {
            rows.add(Ui.line("All steps done  ·  /sbu playtest stop"));
            return Ui.card(Ui.header("Playtest", chip), rows);
        }
        PlaytestScript.Step s = step.get();
        String area = playtest.script().area(s.area()).map(PlaytestScript.Area::name).orElse(s.area());
        rows.add(Ui.flat(Span.of(s.title(), ThemeTokens.TEXT)));
        rows.add(Ui.flat(Span.of("at  ", ThemeTokens.TEXT_MUTED), Span.of(s.where(), ThemeTokens.TEXT)));
        for (int i = 0; i < s.todo().size(); i++) {
            rows.add(Ui.flat(Span.of((i + 1) + "  ", ThemeTokens.ACCENT_TEXT), Span.of(s.todo().get(i), ThemeTokens.TEXT)));
        }
        // The checks (judge lines) stay off screen: the screen recording is reviewed against them later.
        rows.add(Ui.hint("Hold each view 2 s on screen"));
        rows.add(Ui.hint("]  next    [  back    \\  something off"));
        return Ui.card(Ui.header(area + "  " + playtest.position() + "/" + playtest.length(), chip), rows);
    }

    private void refresh() {
        if (playtest.running()) {
            revision.set(++counter);
        } else {
            revision.clear();
        }
    }

    private void write(String line) {
        BufferedWriter target = log;
        if (target == null) {
            return;
        }
        writer.execute(() -> {
            try {
                target.write(line);
                target.newLine();
                target.flush();
            } catch (IOException e) {
                LOG.warn("Could not write to the playtest log", e);
            }
        });
    }

    private void save() {
        JsonObject o = new JsonObject();
        JsonArray done = new JsonArray();
        playtest.done().forEach(done::add);
        o.add("done", done);
        o.addProperty("mic", micWanted);
        byte[] json = GSON.toJson(o).getBytes(StandardCharsets.UTF_8);
        io.execute(() -> {
            try {
                AtomicFiles.write(progressFile, json);
            } catch (IOException e) {
                LOG.error("Skyblock Ultimate could not save {}", progressFile, e);
            }
        });
    }

    void reset() {
        playtest.reset();
        save();
        if (playtest.running()) {
            announce(); // back at the first step: with its cards, not those of the step before
        }
        refresh();
    }

    /** Closes everything when the game quits mid-run. */
    void shutdown() {
        if (playtest.running()) {
            stop("game closed");
        }
        mic.stop();
        writer.shutdown();
        try {
            writer.awaitTermination(2, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void say(String text) {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            player.sendSystemMessage(Component.literal("[SBU] " + text));
        }
    }
}
