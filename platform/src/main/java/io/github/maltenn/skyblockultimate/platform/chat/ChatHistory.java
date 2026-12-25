package io.github.maltenn.skyblockultimate.platform.chat;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.health.HookWatch;
import io.github.maltenn.skyblockultimate.domain.chat.ChatChannel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatClassifier;
import io.github.maltenn.skyblockultimate.domain.chat.ChatHistoryEntry;
import io.github.maltenn.skyblockultimate.domain.chat.ChatHistoryLimits;
import io.github.maltenn.skyblockultimate.domain.chat.ChatHistoryLog;
import io.github.maltenn.skyblockultimate.domain.chat.ChatHistoryScope;
import io.github.maltenn.skyblockultimate.domain.chat.ChatHistoryStore;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.platform.capture.ChatFilterHook;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.RegistryOps;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Client-thread snapshots of the actual merged chat. Only immutable entries cross the IO boundary. */
public final class ChatHistory {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    // Full relayout on merged repeats exceeded the 8 ms frame budget above 900 messages.
    private static final Setting<Long> LIMIT = Setting.wholeNumber("chat.history.limit", 900, 100, 900);
    private static final Setting<Boolean> SAVE = Setting.toggle("chat.history.save", true);
    private static final Setting<Long> SAVED = Setting.wholeNumber("chat.history.saved", 300, 0, 5000);
    private static final Setting<Long> DAYS = Setting.wholeNumber("chat.history.keep_days", 7, 0, 30);
    private static final Setting<Boolean> PRIVATE = Setting.toggle("chat.history.save_private", false);
    private static final Setting<Boolean> DIVIDER = Setting.toggle("chat.history.divider", true);
    private static final Setting<Boolean> SEARCH = Setting.toggle("chat.history.search", true);
    private static final ValueKey<Long> RESTORED = ValueKey.of("chat.history_restored", Long.class);
    private static final HookWatch HOOK = new HookWatch("chat history");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.ENGLISH)
            .withZone(ZoneId.systemDefault());
    // GuiMessage is a record. Two identical messages can arrive within one GUI tick.
    private static final Map<GuiMessage, Long> STAMPS = new IdentityHashMap<>();
    private static final Map<GuiMessage, ChatHistoryEntry> CACHE = new IdentityHashMap<>();
    private static final Set<GuiMessage> CLEARED = Collections.newSetFromMap(new IdentityHashMap<>());
    private static Settings settings;
    private static Triggers triggers;
    private static ValuePublisher<Long> limitValue;
    private static ValuePublisher<Long> restoredValue;
    private static ChatClassifier classifier;
    private static ChatHistoryStore store;
    private static ChatHistoryScope scope;
    private static GuiMessage divider;
    private static GuiMessage lastSaved;
    /** The newest line when the game last cleared the chat, or null when there was none. */
    private static GuiMessage newestCleared;
    private static boolean active, failed, messagesSeen, linesSeen, loading;
    static boolean restored;
    private static int generation, ticks;
    private static int configured = 100;
    private static long nextSave;

    private ChatHistory() {}

    static FeatureDescriptor feature() {
        Feature feature = context -> {
            settings = context.service(Settings.class);
            triggers = context.service(Triggers.class);
            restoredValue = context.own(context.service(Values.class).publish(RESTORED));
            active = true;
            configure(settings.get(LIMIT));
            context.own(settings.onChange(LIMIT, ChatHistory::configure));
            context.own(() -> {
                active = false;
                generation++;
                loading = false;
                publishLimit();
            });
        };
        return new FeatureDescriptor(Id.of("chat.history"), Scope.always(), RulesRating.SAFE, true,
                () -> feature, () -> List.of(SEARCH, LIMIT, SAVE, SAVED, DAYS, PRIVATE, DIVIDER));
    }

    public static void install(Path config, Executor io, PatternCatalog catalog, Values values) {
        classifier = new ChatClassifier(catalog);
        store = new ChatHistoryStore(config.resolve("chat-history"), io, LOG::warn);
        // Client lifetime, since the effective limit remains meaningful while the feature is off.
        limitValue = values.publish(ValueKey.of("chat.history_limit", Long.class));
        publishLimit();
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> guard(() -> {
            var server = client.getCurrentServer();
            var joined = ChatHistoryScope.of(client.getUser().getProfileId(), server == null ? "" : server.ip,
                    server == null, server != null && server.isRealm());
            joined(joined, view(client.gui.hud.getChat()).sbu$messages());
            beginRestore();
        }));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            if (client.getConnection() != null && client.getConnection() != handler) return;
            beforeClear(client.gui.hud.getChat());
            STAMPS.clear();
            reset();
            scope = null;
        }));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (++ticks % 20 != 0 || client.gui == null || client.gui.hud == null) return;
            if (client.gui.hud.getChat() instanceof ChatStyle.View view) prune(view.sbu$messages());
            if (active && scope != null) guard(() -> tick(view(client.gui.hud.getChat())));
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            beforeClear(client.gui.hud.getChat());
            store.flush();
            limitValue.close();
            limitValue = null;
        });
    }

    public static void arriving(GuiMessage message) {
        if (message != divider) STAMPS.computeIfAbsent(message, ignored -> System.currentTimeMillis());
    }

    public static long stamp(GuiMessage message) {
        Long stamp = STAMPS.get(message);
        return stamp == null ? -1 : stamp;
    }

    /** Our own line between this session and the restored chat. */
    static boolean isDivider(GuiMessage message) {
        return message == divider;
    }

    // Batch evictions instead of scanning history on each arrival or each row of a refresh.
    static void prune(List<GuiMessage> messages) {
        // Between two islands the chat is empty, and its lines come back a moment later.
        if (messages.isEmpty()) return;
        if (STAMPS.size() <= messages.size() - (divider == null ? 0 : 1)) return;
        var retained = Collections.newSetFromMap(new IdentityHashMap<GuiMessage, Boolean>());
        retained.addAll(messages);
        STAMPS.keySet().retainAll(retained);
    }

    public static void patternsChanged() {
        if (classifier != null) classifier.clearCache();
    }

    static boolean searchOn() {
        return active && ChatSearchBar.available() && settings.get(SEARCH);
    }

    /** {@code /sbu chat find}: whether the search will open; {@code words} may be empty. */
    public static boolean find(String words) {
        if (searchOn()) ChatSearchBar.next(words);
        return searchOn();
    }

    public static boolean available() {
        return !failed && HOOK.status() != HookWatch.Status.MISSING;
    }

    private static int limit() {
        return active && HOOK.status() != HookWatch.Status.MISSING ? configured : 100;
    }

    private static void configure(long value) {
        configured = ChatHistoryLimits.messages(value);
        publishLimit();
    }

    private static void publishLimit() {
        if (limitValue != null) limitValue.set((long) limit());
    }

    public static int messageLimit(int vanilla) {
        messagesSeen = true;
        return hook(vanilla, false);
    }

    public static int lineLimit(int vanilla) {
        linesSeen = true;
        return hook(vanilla, true);
    }

    private static int hook(int vanilla, boolean lines) {
        try {
            HOOK.fired();
            if (active && HOOK.status() != HookWatch.Status.MISSING) {
                return lines ? ChatHistoryLimits.lines(limit()) : limit();
            }
        } catch (RuntimeException | LinkageError e) {
            missing();
        }
        return vanilla;
    }

    private static void missing() {
        if (HOOK.status() == HookWatch.Status.MISSING) return;
        HOOK.applied(false);
        LOG.warn("Chat history limit unavailable, using vanilla limits");
        publishLimit();
    }

    private static ChatStyle.View view(Object chat) {
        if (chat instanceof ChatStyle.View view) return view;
        throw new IllegalStateException("No chat view");
    }

    private static void guard(Runnable work) {
        if (failed) return;
        try {
            work.run();
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LOG.warn("Chat history persistence unavailable", e);
        }
    }

    private static void tick(ChatStyle.View view) {
        var messages = view.sbu$messages();
        if (messages.size() >= 100 && limit() > 100 && (!messagesSeen || !linesSeen)) missing();
        if (!messages.isEmpty() && messages.getFirst() != lastSaved && System.nanoTime() >= nextSave) snapshot(view);
    }

    public static void beforeClear(Object chat) {
        if (active && scope != null) guard(() -> snapshot(view(chat)));
        cleared(chat instanceof ChatStyle.View view ? view.sbu$messages() : List.of());
    }

    /**
     * The game is about to empty the chat. On an island change it puts the very same lines back before the
     * join, so what is known about them stays until {@link #joined} sees whether they came back.
     */
    static void cleared(List<GuiMessage> messages) {
        newestCleared = messages.isEmpty() ? null : messages.getFirst();
        generation++; // earlier chat that is still loading would land in the emptied chat
        loading = false;
    }

    /** A server was joined. Only a chat that starts anew gets the earlier chat below it. */
    static void joined(ChatHistoryScope next, List<GuiMessage> messages) {
        var newest = newestCleared;
        newestCleared = null;
        if (!next.equals(scope) || newest != null && messages.stream().noneMatch(m -> m == newest)) reset();
        scope = next;
    }

    private static void reset() {
        generation++;
        restored = loading = false;
        divider = lastSaved = null;
        CACHE.clear();
        CLEARED.clear();
        nextSave = System.nanoTime() + 30_000_000_000L;
    }

    private static ChatHistoryLog log() {
        // A single component can contain several lines. Protect a DM even after a public first line.
        return new ChatHistoryLog(settings.get(DAYS).intValue(), plain ->
                plain.lines().anyMatch(line -> classifier.classify(line).channel() == ChatChannel.PRIVATE));
    }

    private static DynamicOps<JsonElement> ops() {
        var connection = Minecraft.getInstance().getConnection();
        return connection == null ? JsonOps.INSTANCE : RegistryOps.create(JsonOps.INSTANCE, connection.registryAccess());
    }

    private static void snapshot(ChatStyle.View view) {
        var messages = view.sbu$messages();
        if (!settings.get(SAVE) || messages.isEmpty()) return;
        long now = System.currentTimeMillis();
        var ops = ops();
        var entries = new ArrayList<ChatHistoryEntry>();
        var retained = new IdentityHashMap<GuiMessage, ChatHistoryEntry>();
        for (var message : messages) {
            if (message == divider || CLEARED.contains(message)) continue;
            var entry = CACHE.computeIfAbsent(message, m -> encode(m, now, ops));
            retained.put(message, entry);
            entries.add(entry);
        }
        CACHE.clear();
        CACHE.putAll(retained);
        int saved = ChatHistoryLimits.saved(settings.get(SAVED), limit());
        var snapshot = log().snapshot(entries, new ChatHistoryLog.Settings(saved, settings.get(PRIVATE), now));
        if (!entries.isEmpty()) store.save(scope, snapshot);
        lastSaved = messages.getFirst();
        nextSave = System.nanoTime() + 30_000_000_000L;
    }

    private static ChatHistoryEntry encode(GuiMessage message, long now, DynamicOps<JsonElement> ops) {
        String json = ComponentSerialization.CODEC.encodeStart(ops, message.content()).result()
                .map(JsonElement::toString).orElse("");
        return snapshotEntry(message, now, json);
    }

    static ChatHistoryEntry snapshotEntry(GuiMessage message, long now, String json) {
        String source = switch (message.source()) {
            case PLAYER -> "player";
            case SYSTEM_CLIENT -> "client";
            case SYSTEM_SERVER -> "server";
        };
        String tag = message.tag() == null ? "" : message.tag().logTag();
        long arrival = stamp(message);
        return new ChatHistoryEntry(arrival < 0 ? now : arrival, source, tag == null ? "" : tag, json,
                ChatFilterHook.beforeLayout(message.content(), message.content().getString()));
    }

    /** The game test lives in the parent package. Wait on its test thread, never on the client. */
    public static CompletableFuture<Void> restoreNowForTest() {
        if (scope != null) joined(scope, view(Minecraft.getInstance().gui.hud.getChat()).sbu$messages());
        return beginRestore();
    }

    private static CompletableFuture<Void> beginRestore() {
        if (!active || failed || loading || restored || scope == null || !settings.get(SAVE)) {
            return CompletableFuture.completedFuture(null);
        }
        int token = generation;
        loading = true;
        return store.load(scope).thenAcceptAsync(entries -> guard(() -> {
            if (token != generation) return;
            loading = false;
            if (!active || !settings.get(SAVE)) return;
            restore(entries);
        }), Minecraft.getInstance());
    }

    private static void restore(List<ChatHistoryEntry> entries) {
        var hud = Minecraft.getInstance().gui.hud;
        var view = view(hud.getChat());
        var messages = view.sbu$messages();
        int room = limit() - messages.size() - (settings.get(DIVIDER) ? 1 : 0);
        long now = System.currentTimeMillis();
        var log = log();
        if (!settings.get(PRIVATE)) entries = entries.stream().filter(e -> !log.isPrivate().test(e.plain())).toList();
        var block = log.restorable(entries, now, Math.min(room, ChatHistoryLimits.saved(settings.get(SAVED), limit())));
        restored = true;
        restoredValue.set((long) block.size());
        if (block.isEmpty()) return;
        long newest = block.getFirst().epochMs();
        int old = hud.getGuiTicks() - 10000;
        if (settings.get(DIVIDER)) {
            divider = new GuiMessage(old, Component.literal("Earlier chat · " + DATE.format(Instant.ofEpochMilli(newest)))
                    .withStyle(ChatFormatting.DARK_GRAY), null, GuiMessageSource.SYSTEM_CLIENT, null);
            messages.add(divider);
        }
        var ops = ops();
        for (var entry : block) {
            var message = restoreMessage(entry, old, ops);
            messages.add(message);
            CACHE.put(message, entry);
        }
        view.sbu$refresh();
        triggers.fire(RESTORED.id(), Map.of("count", (long) block.size(), "age_minutes", Math.max(0, now - newest) / 60000));
    }

    static GuiMessage restoreMessage(ChatHistoryEntry entry, int old, DynamicOps<JsonElement> ops) {
        GuiMessageSource source = switch (entry.source()) {
            case "player" -> GuiMessageSource.PLAYER;
            case "client" -> GuiMessageSource.SYSTEM_CLIENT;
            default -> GuiMessageSource.SYSTEM_SERVER;
        };
        GuiMessageTag tag = switch (entry.tag()) {
            case "System" -> GuiMessageTag.system();
            case "Not Secure" -> GuiMessageTag.chatNotSecure();
            case "Modified" -> GuiMessageTag.chatModified(entry.plain());
            case "Chat Error" -> GuiMessageTag.chatError();
            default -> null;
        };
        var content = decode(entry, ops);
        ChatFilterHook.restored(content, entry.plain());
        var message = new GuiMessage(old, content, null, source, tag);
        STAMPS.put(message, entry.epochMs());
        return message;
    }

    private static Component decode(ChatHistoryEntry entry, DynamicOps<JsonElement> ops) {
        try {
            if (!entry.json().isEmpty()) {
                return ComponentSerialization.CODEC.parse(ops, JsonParser.parseString(entry.json()))
                        .result().orElseGet(() -> Component.literal(entry.plain()));
            }
        } catch (RuntimeException ignored) {
            // Registry contents can change between versions.
        }
        return Component.literal(entry.plain());
    }

    public static int command(boolean clear, Consumer<String> reply) {
        if (scope == null) {
            reply.accept("No saved chat here. Join Hypixel first");
            return 0;
        }
        var client = Minecraft.getInstance();
        if (clear) {
            generation++;
            loading = false;
            if (client.gui.hud.getChat() instanceof ChatStyle.View view) {
                CLEARED.clear();
                CLEARED.addAll(view.sbu$messages());
            }
            CACHE.clear();
            store.clear(scope).thenAcceptAsync(ok -> reply.accept(ok ? "Saved chat deleted" : "The saved chat could not be deleted. Try again"), client);
        } else {
            store.stats(scope).thenAcceptAsync(stats -> reply.accept(stats.count() + " chat messages saved on this PC ("
                    + Math.ceilDiv(stats.bytes(), 1024) + " KB). Chat shows up to " + limit() + ". Delete them: /sbu chat history clear"), client);
        }
        return 1;
    }
}
