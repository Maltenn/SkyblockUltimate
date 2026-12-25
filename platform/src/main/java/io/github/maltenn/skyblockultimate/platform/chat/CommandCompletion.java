package io.github.maltenn.skyblockultimate.platform.chat;

import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.CommandAliases;
import io.github.maltenn.skyblockultimate.api.command.Completion;
import io.github.maltenn.skyblockultimate.core.command.CommandAliasRegistry;
import io.github.maltenn.skyblockultimate.api.command.CommandCompletions;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.data.GameData;
import io.github.maltenn.skyblockultimate.core.health.HookWatch;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalogService;
import io.github.maltenn.skyblockultimate.core.price.PriceService;
import io.github.maltenn.skyblockultimate.domain.command.CommandLine;
import io.github.maltenn.skyblockultimate.domain.command.CompletionEngine;
import io.github.maltenn.skyblockultimate.domain.command.CompletionLearner;
import io.github.maltenn.skyblockultimate.domain.command.CompletionMemory;
import io.github.maltenn.skyblockultimate.domain.command.CompletionResult;
import io.github.maltenn.skyblockultimate.domain.command.RecipeCommand;
import io.github.maltenn.skyblockultimate.domain.command.SkyblockCompletions;
import io.github.maltenn.skyblockultimate.domain.command.SkyblockCompletions.Options;
import io.github.maltenn.skyblockultimate.domain.command.SocialBook;
import io.github.maltenn.skyblockultimate.domain.command.StashWaiting;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CommandCompletion {
    public static final HookWatch HOOK = new HookWatch("command suggestions hook");
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final String ID = "chat.autocomplete";
    private static final Setting<Boolean> FUZZY = Setting.toggle(ID + ".fuzzy", true).more();
    private static final Setting<Boolean> TIPS = Setting.toggle(ID + ".tooltips", true).more();
    private static final Setting<Boolean> LEARN = Setting.toggle(ID + ".learn", true).more();
    private static final Setting<Boolean> WARPS = Setting.toggle(ID + ".warps", true);
    private static final Setting<Boolean> ITEMS = Setting.toggle(ID + ".items", true);
    private static final Setting<Boolean> CONTACTS = Setting.toggle(ID + ".contacts", true);
    private static final Setting<Boolean> PLAYERS = Setting.toggle(ID + ".players", true);
    private static final Setting<Long> LIMIT = Setting.wholeNumber(ID + ".limit", 50, 10, 200).more();
    private static final Kept<StashWaiting> STASH = new Kept<>(StashWaiting::new);
    private static final Kept<SocialBook> SOCIAL = new Kept<>(SocialBook::new);
    private static CommandCompletion instance;
    private static boolean failed;
    private boolean active;
    private boolean checked;
    private final CommandAliasRegistry aliases;
    private final Settings settings;
    private final Executor io;
    private final GameSession session;
    private final SkyblockState state;
    private final ItemCatalogService items;
    private final PriceService prices;
    private final Supplier<GameData> data;
    private final CompletionMemory memory;
    private final SkyblockCompletions sources;
    private final CompletionEngine engine;
    private final Map<String, CompletionLearner> learned = new HashMap<>();
    private int revision = -1;
    private GameData current;

    public CommandCompletion(Kernel kernel, GameSession session, ItemCatalogService items, PriceService prices,
                             Supplier<GameData> data, Path config, Executor io) {
        aliases = (CommandAliasRegistry) kernel.services().get(CommandAliases.class);
        this.settings = kernel.settings();
        this.io = io;
        this.session = session;
        this.state = kernel.services().get(SkyblockState.class);
        this.items = items;
        this.prices = prices;
        this.data = data;
        memory = new CompletionMemory(config.resolve("completions.json"), io, Clock.systemUTC(),
                e -> LOG.warn("Cannot read or save autocomplete history", e));
        memory.load(Minecraft.getInstance());
        sources = new SkyblockCompletions(memory, learner());
        engine = new CompletionEngine(sources, memory);
        kernel.services().register(CommandCompletions.class, engine);
        instance = this;
        ClientSendMessageEvents.MODIFY_COMMAND.register(command -> {
            if (!active || !settings.get(ITEMS) || !session.context().onSkyblock()) return command;
            try {
                var catalog = items.catalog();
                return RecipeCommand.repair(command, catalog.names()::containsKey, name -> catalog.idForName(name).orElse(null));
            } catch (RuntimeException | LinkageError e) {
                problem(e);
                return command;
            }
        });
        ClientSendMessageEvents.COMMAND.register(command -> {
            if (!active) return;
            try {
                stash().sent(command);
                if (!settings.get(LEARN)) return;
                context();
                engine.sent(command, options());
            } catch (RuntimeException | LinkageError e) {
                problem(e);
            }
        });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (active && screen instanceof ChatScreen) prepareItems();
            if (!checked && active && screen instanceof ChatScreen) {
                ScreenEvents.remove(screen).register(removed -> {
                    if (!checked && active && HOOK.status() != HookWatch.Status.WORKING) {
                        LOG.info("Command suggestions hook unverified on first chat screen");
                    }
                    checked = true;
                });
            }
        });
    }

    static FeatureDescriptor feature() {
        Feature feature = context -> {
            CommandCompletion host = instance;
            host.active = true;
            host.revision = -1;
            context.own(() -> host.active = false);
            STASH.open(context);
            SOCIAL.open(context);
            host.memory.enabled(host.settings.get(LEARN));
            context.own(host.settings.onChange(LEARN, value -> {
                host.memory.enabled(value);
                host.learned.clear();
            }));
            context.on(PricesUpdated.class, event -> {
                if (event.source() == PricesUpdated.Source.BAZAAR) host.revision = -1;
            });
            context.on(MenuChanged.class, event -> event.menu().ifPresent(menu -> {
                host.learner().menu(menu);
                host.stash().menu(menu);
            }));
            context.on(ChatReceived.class, event -> {
                host.learner().chat(event);
                host.stash().chat(event, host.session.patterns());
                if (host.settings.get(PLAYERS)) host.social().chat(event, host.session.patterns(), host.memory);
            });
        };
        return new FeatureDescriptor(Id.of(ID), Scope.skyblock(), RulesRating.SAFE, true,
                () -> feature, () -> List.of(FUZZY, TIPS, LEARN, WARPS, ITEMS, CONTACTS, PLAYERS, LIMIT));
    }

    private Options options() {
        return new Options(settings.get(FUZZY), settings.get(TIPS), settings.get(LEARN), settings.get(WARPS),
                settings.get(ITEMS), settings.get(CONTACTS), settings.get(PLAYERS), settings.get(LIMIT).intValue());
    }

    private String profile() {
        return session.values().get(SkyblockValues.PROFILE_ID).orElse("");
    }

    private CompletionLearner learner() {
        return learned.computeIfAbsent(profile(), _ -> new CompletionLearner(session.patterns()));
    }

    private StashWaiting stash() {
        return STASH.of(session.values());
    }

    private SocialBook social() {
        return SOCIAL.of(session.values());
    }

    /** A published list of names, without members whose name is not known yet. */
    private List<String> names(String id) {
        String text = session.values().get(Id.of(id)).map(Object::toString).orElse("");
        return Arrays.stream(text.split(", ")).filter(name -> !name.isEmpty() && !name.equals("Member")).toList();
    }

    private void context() {
        var player = Minecraft.getInstance().player;
        sources.context(profile(), session.values().get(SkyblockValues.ISLAND).orElse(""),
                player == null ? "" : player.getName().getString(), learner());
        sources.stash(stash());
        // Published by the party features. Without them, the names seen in chat serve.
        social().party(names("party.members"), names("party_invite.names"));
        sources.social(social());
    }

    public static Optional<CompletionResult> query(String input, int cursor) {
        if (instance == null || !instance.active || !input.startsWith("/")) return Optional.empty();
        return instance.complete(input, cursor);
    }

    private Optional<CompletionResult> complete(String input, int cursor) {
        if (cursor > 1 && cursor == input.length() && input.indexOf(' ') < 0
                && Character.isLetter(input.charAt(1)) && session.context().onSkyblock()) {
            String prefix = input.substring(1).toLowerCase(Locale.ROOT);
            var rows = aliases.names().entrySet().stream()
                    .filter(e -> e.getKey().startsWith(prefix) && !e.getKey().equals("sbu")
                            && !AliasHost.declared(e.getKey()))
                    .sorted(Map.Entry.comparingByKey(java.util.Comparator.comparingInt(String::length)
                            .thenComparing(String::compareTo)))
                    .limit(8)
                    .map(e -> new Completion(e.getKey(), Optional.of("→ /" + e.getValue()), 0, false))
                    .toList();
            return rows.isEmpty() ? Optional.empty() : Optional.of(new CompletionResult(1, rows));
        }
        var line = CommandLine.parse(input, cursor);
        if (line.isEmpty()) return Optional.empty();
        context();
        switch (line.get().command()) {
            case "warp", "travel" -> {
                GameData next = data.get();
                if (next != current) {
                    sources.data(next);
                    current = next;
                }
            }
            case "bz", "bazaar", "gfs", "getfromsacks", "recipe", "viewrecipe" -> {
                prepareItems();
            }
            default -> {
                if (settings.get(PLAYERS)) learner().tab(state.tabList());
            }
        }
        return engine.complete(input, cursor, options());
    }

    // Warm on opening chat. A refresh during typing keeps the last complete index until the swap.
    private void prepareItems() {
        if (!settings.get(ITEMS) || revision == items.revision()) return;
        revision = items.revision();
        io.execute(() -> {
            try {
                sources.items(items.catalog().names(), prices.bazaarProducts(), prices::bazaarBuy, prices::bazaarSell);
            } catch (RuntimeException | LinkageError e) {
                Minecraft.getInstance().execute(() -> problem(e));
            }
        });
    }

    /** Keep individual replacement ranges. A server row may replace just the last word. */
    public static Suggestions merge(List<Suggestion> local, Suggestions server) {
        var seen = new HashSet<String>();
        for (Suggestion row : local) seen.add(row.getText().toLowerCase(Locale.ROOT));
        List<Suggestion> combined = new ArrayList<>(local);
        for (Suggestion row : server.getList()) {
            if (seen.add(row.getText().toLowerCase(Locale.ROOT))) combined.add(row);
        }
        return new Suggestions(local.getFirst().getRange(), combined);
    }

    public static void problem(Throwable e) {
        if (!failed) {
            failed = true;
            LOG.warn("Command autocomplete unavailable, keeping vanilla suggestions", e);
        }
    }

    public static void disconnect() {
        if (instance != null) instance.learned.clear();
    }

    public static void tick() {
        if (instance != null) instance.memory.tick();
    }

    public static void flush() {
        if (instance != null) instance.memory.flush();
    }
}
