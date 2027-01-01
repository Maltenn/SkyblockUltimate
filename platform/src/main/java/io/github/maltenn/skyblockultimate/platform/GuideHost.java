package io.github.maltenn.skyblockultimate.platform;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import io.github.maltenn.skyblockultimate.platform.chat.OwnChat;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.guide.RecordingGuide;
import io.github.maltenn.skyblockultimate.domain.text.LiveEvidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The guided recording checklist in game: a HUD panel listing what no live recording has captured
 * yet and what to do for it, ticked off automatically while {@code /sbu record} runs, silent or not. Progress is
 * kept in {@code config/skyblockultimate/recording_guide.json}, so several sessions add up.
 * Guidance only: the mod never clicks or sends anything for the player.
 */
final class GuideHost {
    private static final Logger LOG = LoggerFactory.getLogger(SkyblockUltimateClient.MOD_ID);
    private static final ValueKey<Integer> REVISION = ValueKey.of("sbu.recording_guide.revision", Integer.class);
    private static final int SHOWN = 4;
    private static final int MAX_HINT = 40;
    private static final Gson GSON = new Gson();

    private final RecordingGuide guide;
    private final Path file;
    private final Executor io;
    private final ValuePublisher<Integer> revision;
    private int counter;
    private boolean shownByPlayer;
    private boolean visible;
    private java.util.function.Consumer<RecordingGuide.Item> onCaptured = item -> { };

    private java.util.function.BooleanSupplier quiet = () -> false;

    GuideHost(PatternCatalog patterns, Values values, Path configDir, Executor io) {
        this.file = configDir.resolve("recording_guide.json");
        this.io = io;
        this.guide = new RecordingGuide(patterns, load(file), LiveEvidence.recorded());
        this.revision = values.publish(REVISION);
    }

    private static List<Id> load(Path file) {
        try {
            return AtomicFiles.read(file, AtomicFiles::isJson)
                    .map(bytes -> {
                        List<String> keys = GSON.fromJson(new String(bytes, StandardCharsets.UTF_8),
                                new TypeToken<List<String>>() { }.getType());
                        List<Id> ids = new ArrayList<>();
                        for (String key : keys == null ? List.<String>of() : keys) {
                            ids.add(Id.of(key));
                        }
                        return ids;
                    })
                    .orElse(List.of());
        } catch (IOException | RuntimeException e) {
            LOG.warn("Skyblock Ultimate could not read {}; the recording guide starts over", file, e);
            return List.of();
        }
    }

    /** Adds the panel to the HUD; it is empty (and takes no space) while hidden. */
    void register(Hud hud) {
        hud.add(HudWidget.builder("sbu.recording_guide")
                .system() // the mod's own panel: never in the HUD editor
                .show(Show.ALWAYS) // the recording checklist is a tool: it stays while recording
                .placement(Placement.screen(Anchor.CENTER_LEFT, 4, 0))
                .content(values -> values.get(REVISION).map(r -> panel()).orElse(Element.EMPTY))
                .preview(REVISION, 0)
                .build());
    }

    private Element panel() {
        List<RecordingGuide.Step> steps = guide.steps();
        List<RecordingGuide.Step> left = steps.stream().filter(step -> !step.done()).toList();
        int captured = steps.size() - left.size();
        Tone tone = left.isEmpty() ? Tone.SUCCESS : Tone.ACCENT;
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.meter(steps.isEmpty() ? 1 : (float) captured / steps.size(), tone));
        if (left.isEmpty()) {
            rows.add(Ui.line("Everything is captured. Thank you!"));
        } else if (left.getFirst().optional()) {
            rows.add(Ui.hint("Only if you can:"));
        }
        for (RecordingGuide.Step step : left.subList(0, Math.min(SHOWN, left.size()))) {
            rows.add(Ui.flat(Span.of(step.area() + "  ", ThemeTokens.TEXT_MUTED),
                    Span.of(shorten(step.hint()), ThemeTokens.TEXT)));
        }
        if (left.size() > SHOWN) {
            rows.add(Ui.hint("+" + (left.size() - SHOWN) + " more  \u00B7  /sbu guide list"));
        }
        return Ui.card(Ui.header("Recording", Ui.chip(captured + "/" + steps.size(), tone)), rows);
    }

    /** Keeps the panel narrow. Our own hints fit; only a pattern without one shows its example, which can be long. */
    private static String shorten(String hint) {
        return hint.length() <= MAX_HINT ? hint : hint.substring(0, MAX_HINT - 1).strip() + "…";
    }

    /** Called once per tick: shows the panel while recording or when the player turned it on. */
    void tick(boolean recording) {
        boolean show = shownByPlayer || recording;
        if (show != visible) {
            visible = show;
            refresh();
        }
    }

    /** Ticks off what a recorded fact contains. Call only for facts that went into a recording. */
    void recorded(Fact fact) {
        accept(fact, quiet.getAsBoolean());
    }

    /** The same for a fact in a silent recording, which says nothing. The player is never asked for it again. */
    void captured(Fact fact) {
        accept(fact, true);
    }

    private void accept(Fact fact, boolean silently) {
        List<RecordingGuide.Item> ticked = new ArrayList<>();
        if (guide.accept(fact, ticked::add)) {
            ticked.forEach(onCaptured);
            if (!silently) {
                long left = guide.steps().stream().filter(step -> !step.done()).count();
                ticked.stream().map(guide::step).distinct().forEach(step -> say("§a✔ Captured: §f" + step.hint() + " §7("
                        + (step.done() ? "" : step.seen() + " of " + step.parts() + ", ") + left + " left)"));
            }
            save();
            refresh();
        }
    }

    /** No chat line per capture while this holds: during a playtest they bury the game's own chat. */
    void quietWhile(java.util.function.BooleanSupplier condition) {
        this.quiet = condition;
    }

    /** Also told about every item ticked off (the playtest keeps them with the step). */
    void onCaptured(java.util.function.Consumer<RecordingGuide.Item> listener) {
        this.onCaptured = listener;
    }

    boolean toggle() {
        shownByPlayer = !shownByPlayer;
        return shownByPlayer;
    }

    void reset() {
        guide.reset();
        save();
        refresh();
    }

    RecordingGuide guide() {
        return guide;
    }

    private void refresh() {
        if (visible) {
            revision.set(++counter);
        } else {
            revision.clear();
        }
    }

    private void save() {
        List<String> keys = guide.seen().stream().map(Id::value).toList();
        byte[] json = GSON.toJson(keys).getBytes(StandardCharsets.UTF_8);
        io.execute(() -> {
            try {
                AtomicFiles.write(file, json);
            } catch (IOException e) {
                LOG.error("Skyblock Ultimate could not save {}", file, e);
            }
        });
    }

    private static void say(String text) {
        OwnChat.mod(text);
    }
}
