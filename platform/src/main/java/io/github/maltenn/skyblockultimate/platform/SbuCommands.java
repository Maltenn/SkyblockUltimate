package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.features.items.GuiScale;
import io.github.maltenn.skyblockultimate.platform.capture.DisplayMaskHook;
import io.github.maltenn.skyblockultimate.features.combat.PlayerTagCommand;
import io.github.maltenn.skyblockultimate.features.combat.PlayerTags;
import io.github.maltenn.skyblockultimate.features.dungeons.PracticeCommand;
import io.github.maltenn.skyblockultimate.features.items.RecipeBook;
import io.github.maltenn.skyblockultimate.features.items.RecipeBookCommand;
import io.github.maltenn.skyblockultimate.features.everyday.TabWidgets;
import io.github.maltenn.skyblockultimate.features.everyday.profile.ProfilePatterns;
import io.github.maltenn.skyblockultimate.features.everyday.profile.ProfileViewer;
import io.github.maltenn.skyblockultimate.features.dungeons.TermPractice;
import io.github.maltenn.skyblockultimate.features.everyday.AliasCommand;
import io.github.maltenn.skyblockultimate.features.world.WaypointStyleCommand;
import io.github.maltenn.skyblockultimate.features.everyday.WarpAlias;
import io.github.maltenn.skyblockultimate.platform.chat.AliasHost;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.core.PauseCommand;
import io.github.maltenn.skyblockultimate.features.mining.HollowsCommand;
import io.github.maltenn.skyblockultimate.features.mining.HollowsLocations;
import io.github.maltenn.skyblockultimate.core.command.CommandHelp;
import io.github.maltenn.skyblockultimate.core.command.CommandTable;
import io.github.maltenn.skyblockultimate.core.command.HighlightCommand;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.custom.Expression;
import io.github.maltenn.skyblockultimate.core.custom.RuleSpec;
import io.github.maltenn.skyblockultimate.core.custom.ShareCode;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import io.github.maltenn.skyblockultimate.core.keys.KeyCombo;
import io.github.maltenn.skyblockultimate.core.keys.KeyContext;
import io.github.maltenn.skyblockultimate.core.keys.KeyPlan;
import io.github.maltenn.skyblockultimate.core.keys.KeyBook;
import io.github.maltenn.skyblockultimate.core.keys.KeyShare;
import io.github.maltenn.skyblockultimate.core.keys.KeyTemplate;
import io.github.maltenn.skyblockultimate.core.keys.KeyVariant;
import io.github.maltenn.skyblockultimate.core.world.IslandNames;
import io.github.maltenn.skyblockultimate.core.world.RouteNames;
import io.github.maltenn.skyblockultimate.core.world.WaypointCodec;
import io.github.maltenn.skyblockultimate.core.world.WaypointFormat;
import io.github.maltenn.skyblockultimate.core.world.WaypointImport;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

/**
 * The {@code /sbu} client command. What each word is for, its forms and the feature it needs stand in
 * {@link CommandTable}: add a new word there too. Help, wrong input and tab completion come from it.
 * These commands only print locally; nothing is sent to the server.
 */
final class SbuCommands {
    private static final int COST_SECONDS = 10;
    private static final int COST_ROWS = 12;
    private static final int VALUE_CHARS = 200;

    private SbuCommands() {
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> itemLookup(SkyblockUltimateClient mod,
            String action) {
        return ClientCommands.literal(action).executes(ctx -> {
            if (unavailable(ctx, mod, action)) return 0;
            var held = mod.itemHooks().bridge().read(ctx.getSource().getPlayer().getMainHandItem());
            if (held.isEmpty()) {
                say(ctx, "Hold an item, or name one: /sbu " + action + " hyperion");
                return 0;
            }
            var item = held.orElseThrow();
            mod.kernel().events().post(new ItemKeyPressed(action, held, item.name(), item.lore(),
                    Optional.empty()));
            return 1;
        }).then(ClientCommands.argument("name", StringArgumentType.greedyString()).executes(ctx -> {
            if (unavailable(ctx, mod, action)) return 0;
            mod.kernel().events().post(new ItemKeyPressed(action, Optional.empty(),
                    StringArgumentType.getString(ctx, "name"), List.of(), Optional.empty()));
            return 1;
        }));
    }

    static LiteralArgumentBuilder<FabricClientCommandSource> build(SkyblockUltimateClient mod) {
        if (mod != null) registerProfilePatterns(mod);
        return CommandTree.finish(root(mod));
    }

    private static void registerProfilePatterns(SkyblockUltimateClient mod) {
        var catalog = mod.session().patterns();
        for (var pattern : ProfilePatterns.ALL) {
            if (!catalog.contains(pattern.key())) {
                String source = pattern.key().value().endsWith("_counter") ? "SkyHanni CollectionApi.kt counter.new"
                        : pattern.key().value().equals("everyday.networth.soulbound") ? "SkyHanni ItemUtils.kt isSoulbound"
                        : pattern.key().value().endsWith("_total") ? "testkit recordings/live, SkyHanni SkillApi.kt"
                        : "SkyHanni SkillApi.kt" + (pattern.key().value().startsWith("tab.") ? ", Skyblocker SkillsWidget.java" : "");
                catalog.observed(source, pattern);
            }
        }
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> root(SkyblockUltimateClient mod) {
        return ClientCommands.literal("sbu").executes(ctx -> help(ctx, mod, ""))
                .then(ClientCommands.literal("help").executes(ctx -> help(ctx, mod, ""))
                        .then(ClientCommands.argument("topic", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> {
                                    mod.services().modCommands().help().topics().stream()
                                            .filter(topic -> topic.startsWith(builder.getRemainingLowerCase()))
                                            .forEach(builder::suggest);
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> help(ctx, mod, StringArgumentType.getString(ctx, "topic")))))
                .then(profile(mod, "pv"))
                .then(profile(mod, "profile"))
                .then(ClientCommands.literal("status").executes(ctx -> status(ctx, mod)))
                .then(ClientCommands.literal("discord")
                        .executes(ctx -> unavailable(ctx, mod, "discord") ? 0
                                : reply(ctx, switch (mod.services().richPresence().status()) {
                            case OFF -> "Discord status is not running. Try /sbu discord retry";
                            case NO_APP -> "Discord status is not ready in this version of the mod";
                            case WAITING -> "Discord is not open on this PC. Trying again by itself";
                            case CONNECTING -> "Connecting to Discord";
                            case CONNECTED -> "Discord status works";
                            case REJECTED -> "Discord refused the connection. Try /sbu discord retry";
                        }))
                        .then(ClientCommands.literal("retry").executes(ctx -> {
                            if (unavailable(ctx, mod, "discord")) return 0;
                            mod.services().richPresence().retry();
                            return reply(ctx, "Trying Discord again. See /sbu discord");
                        })))
                .then(ClientCommands.literal("guiscale").executes(ctx -> {
                    if (unavailable(ctx, mod, "guiscale")) return 0;
                    say(ctx, GuiScale.command(mod.kernel().settings(), mod.services().menuScale(), ""));
                    return 1;
                }).then(ClientCommands.argument("size", StringArgumentType.greedyString())
                        .suggests((ctx, builder) -> {
                            String input = builder.getRemainingLowerCase();
                            for (String prefix : List.of("", "last ", "tooltip ")) {
                                for (String size : List.of("0.75", "1", "1.25", "1.5")) {
                                    if ((prefix + size).startsWith(input)) builder.suggest(prefix + size);
                                }
                            }
                            if ("last reset".startsWith(input)) builder.suggest("last reset");
                            return builder.buildFuture();
                        }).executes(ctx -> {
                            if (unavailable(ctx, mod, "guiscale")) return 0;
                            say(ctx, GuiScale.command(mod.kernel().settings(), mod.services().menuScale(),
                                    StringArgumentType.getString(ctx, "size")));
                            return 1;
                        })))
                .then(ClientCommands.literal("mouselock").executes(ctx -> {
                    if (unavailable(ctx, mod, "mouselock")) return 0;
                    return CameraLock.toggle("command") ? 1 : reply(ctx, "/sbu mouselock works in the Garden");
                }))
                .then(ClientCommands.literal("zoom").executes(ctx -> {
                    if (unavailable(ctx, mod, "zoom")) return 0;
                    var zoom = mod.services().cameraZoom();
                    if (!zoom.available()) {
                        return reply(ctx, "Zoom does not work with your other mods. See /sbu diagnostics");
                    }
                    zoom.command();
                    return 1;
                }))
                .then(ChatCommands.chat(mod))
                .then(itemLookup(mod, "wiki"))
                .then(itemLookup(mod, "history"))
                .then(ClientCommands.literal("protect").executes(ctx -> {
                    var held = mod.itemHooks().bridge().read(ctx.getSource().getPlayer().getMainHandItem());
                    if (held.isEmpty()) {
                        say(ctx, "Hold the item you want to lock or unlock");
                        return 0;
                    }
                    var item = held.get();
                    boolean locked = ItemLocks.toggle(mod.kernel().settings(), item);
                    say(ctx, (locked ? "Locked " : "Unlocked ") + item.name()
                            + (item.uuid().isEmpty() ? " (every stack of it)" : ""));
                    remindOff(ctx, mod, "protect");
                    return 1;
                }))
                .then(ClientCommands.literal("hud").executes(ctx -> {
                    mod.requestHudEditor();
                    return 1;
                }).then(ClientCommands.literal("held").executes(ctx -> {
                    if (unavailable(ctx, mod, "hud held", "everyday.hud_layer")) return 0;
                    mod.services().hudLayer().command();
                    return 1;
                })))
                .then(ClientCommands.literal("tour").executes(ctx -> {
                    mod.requestTour();
                    return 1;
                }))
                .then(ClientCommands.literal("style").executes(ctx -> {
                    mod.requestStyles("");
                    return 1;
                }).then(ClientCommands.argument("code", StringArgumentType.greedyString()).executes(ctx -> {
                    mod.requestStyles(StringArgumentType.getString(ctx, "code"));
                    return 1;
                })))
                .then(ClientCommands.literal("settings").executes(ctx -> {
                    mod.requestSettings("");
                    return 1;
                }).then(ClientCommands.argument("search", StringArgumentType.greedyString()).executes(ctx -> {
                    mod.requestSettings(StringArgumentType.getString(ctx, "search"));
                    return 1;
                })))
                .then(ClientCommands.literal("tab").executes(ctx -> tab(ctx, mod, ""))
                        .then(ClientCommands.argument("selection", StringArgumentType.greedyString())
                                .suggests(CommandTree.words("tab"))
                                .executes(ctx -> tab(ctx, mod, StringArgumentType.getString(ctx, "selection")))))
                .then(ClientCommands.literal("recipe").executes(ctx -> recipe(ctx, mod, ""))
                        .then(ClientCommands.argument("query", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> {
                                    if (recipeEnabled(mod)) RecipeBook.suggestions(mod.services().recipes(),
                                            mod.prices(), builder.getRemaining()).forEach(builder::suggest);
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> recipe(ctx, mod, StringArgumentType.getString(ctx, "query")))))
                .then(ClientCommands.literal("practice").executes(ctx -> practice(ctx, mod, ""))
                        .then(ClientCommands.argument("terminal", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> {
                                    for (String word : PracticeCommand.WORDS) {
                                        if (word.startsWith(builder.getRemainingLowerCase())) builder.suggest(word);
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> practice(ctx, mod, StringArgumentType.getString(ctx, "terminal")))))
                .then(ClientCommands.literal("log").executes(ctx -> log(ctx, mod, ""))
                        .then(ClientCommands.argument("search", StringArgumentType.greedyString())
                                .suggests(CommandTree.words("log"))
                                .executes(ctx -> log(ctx, mod, StringArgumentType.getString(ctx, "search")))))
                .then(ClientCommands.literal("record")
                        .then(ClientCommands.literal("start").executes(ctx -> startRecording(ctx, mod)))
                        .then(ClientCommands.literal("silent").executes(ctx -> silentRecording(ctx, mod, "on"))
                                .then(ClientCommands.literal("off").executes(ctx -> silentRecording(ctx, mod, "off"))))
                        .then(ClientCommands.literal("stop").executes(ctx -> stopRecording(ctx, mod))))
                .then(ClientCommands.literal("notices").executes(ctx -> listNotices(ctx, mod))
                        .then(ClientCommands.literal("clear").executes(ctx -> hideNotices(ctx, mod)))
                        .then(ClientCommands.literal("dismiss").executes(ctx -> hideNotices(ctx, mod))))
                .then(widgetCommands(mod))
                .then(keyCommands(mod))
                .then(ClientCommands.literal("hollows").executes(ctx -> hollows(ctx, mod, ""))
                        .then(ClientCommands.argument("edit", StringArgumentType.greedyString())
                                .suggests(CommandTree.words("hollows"))
                                .executes(ctx -> hollows(ctx, mod, StringArgumentType.getString(ctx, "edit")))))
                .then(ClientCommands.literal("todo").executes(ctx -> todo(ctx, mod, "list"))
                        .then(ClientCommands.argument("edit", StringArgumentType.greedyString())
                                .suggests(CommandTree.words("todo"))
                                .executes(ctx -> todo(ctx, mod, StringArgumentType.getString(ctx, "edit")))))
                .then(ClientCommands.literal("alias").executes(ctx -> alias(ctx, mod, "list"))
                        .then(ClientCommands.argument("edit", StringArgumentType.greedyString())
                                .suggests(CommandTree.words("alias"))
                                .executes(ctx -> alias(ctx, mod, StringArgumentType.getString(ctx, "edit")))))
                .then(ClientCommands.literal("nav").executes(ctx -> nav(ctx, mod, "list"))
                        .then(ClientCommands.argument("edit", StringArgumentType.greedyString())
                                .suggests(CommandTree.words("nav"))
                                .executes(ctx -> nav(ctx, mod, StringArgumentType.getString(ctx, "edit")))))
                .then(ClientCommands.literal("radial").executes(ctx -> radial(ctx, mod, "list"))
                        .then(ClientCommands.argument("edit", StringArgumentType.greedyString())
                                .suggests(CommandTree.words("radial"))
                                .executes(ctx -> radial(ctx, mod, StringArgumentType.getString(ctx, "edit")))))
                .then(ClientCommands.literal("tag").executes(ctx -> tag(ctx, mod, ""))
                        .then(ClientCommands.argument("edit", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> {
                                    var rows = mod.kernel().services()
                                            .get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState.class).tabList().players();
                                    PlayerTagCommand.suggest(mod.kernel().settings().get(PlayerTags.ENTRIES), rows,
                                            builder.getRemaining()).forEach(builder::suggest);
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> tag(ctx, mod, StringArgumentType.getString(ctx, "edit")))))
                .then(waypointCommands(mod))
                .then(ClientCommands.literal("line").executes(ctx -> line(ctx, mod, ""))
                        .then(ClientCommands.argument("target", StringArgumentType.greedyString())
                                .suggests(CommandTree.words("line"))
                                .executes(ctx -> line(ctx, mod, StringArgumentType.getString(ctx, "target")))))
                .then(ClientCommands.literal("compass")
                        .then(ClientCommands.literal("reset").executes(ctx -> resetCompass(ctx, mod)))
                        .then(ClientCommands.literal("clear").executes(ctx -> resetCompass(ctx, mod))))
                .then(ClientCommands.literal("highlight").executes(ctx -> highlight(ctx, mod, ""))
                        .then(ClientCommands.argument("names", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> {
                                    CommandTable.suggest("highlight", builder.getRemaining()).forEach(builder::suggest);
                                    HighlightCommand.names(mod.kernel().settings().get(HIGHLIGHT_NAMES)).stream()
                                            .map(name -> "remove " + name)
                                            .filter(line -> line.toLowerCase(Locale.ROOT).startsWith(builder.getRemainingLowerCase()))
                                            .forEach(builder::suggest);
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> highlight(ctx, mod, StringArgumentType.getString(ctx, "names")))))
                .then(ClientCommands.literal("cost").executes(ctx -> cost(ctx, mod)))
                .then(perfCommands(mod))
                .then(soundCommands(mod))
                .then(ruleCommands(mod))
                .then(ClientCommands.literal("values").executes(ctx -> listValues(ctx, mod, ""))
                        .then(ClientCommands.argument("filter", StringArgumentType.word())
                                .executes(ctx -> listValues(ctx, mod, StringArgumentType.getString(ctx, "filter")))))
                .then(ClientCommands.literal("tracker").executes(ctx -> listTrackers(ctx, mod))
                        .then(ClientCommands.literal("list").executes(ctx -> listTrackers(ctx, mod)))
                        .then(ClientCommands.literal("pause").executes(ctx -> pauseTrackers(ctx, mod)))
                        .then(ClientCommands.literal("copy").executes(ctx -> copyTrackers(ctx, mod, true))
                                .then(ClientCommands.literal("no").executes(ctx -> copyTrackers(ctx, mod, false))))
                        .then(ClientCommands.literal("reset")
                                .then(ClientCommands.argument("tracker", StringArgumentType.word())
                                        .suggests((ctx, builder) -> {
                                            offer(builder, mod.services().trackers().counting().stream().map(Id::value).toList());
                                            return builder.buildFuture();
                                        })
                                        .executes(ctx -> resetTracker(ctx, mod)))))
                .then(playtestCommands(mod))
                .then(ClientCommands.literal("note").executes(ctx -> {
                    mod.notes().command("");
                    return 1;
                }).then(ClientCommands.argument("text", StringArgumentType.greedyString()).executes(ctx -> {
                    mod.notes().command(StringArgumentType.getString(ctx, "text"));
                    return 1;
                })))
                .then(ClientCommands.literal("notes").executes(ctx -> notes(ctx, mod)))
                .then(ClientCommands.literal("marks").executes(ctx -> {
                    mod.requestMarks();
                    return 1;
                }))
                .then(ClientCommands.literal("recent").executes(ctx -> {
                    mod.requestList(PlayerLists.recent(mod));
                    return 1;
                }))
                .then(ClientCommands.literal("guide").executes(ctx -> toggleGuide(ctx, mod))
                        .then(ClientCommands.literal("list").executes(ctx -> listGuide(ctx, mod)))
                        .then(ClientCommands.literal("reset").executes(ctx -> {
                            mod.guide().reset();
                            say(ctx, "Recording guide starts over");
                            return 1;
                        })))
                .then(ClientCommands.literal("pause").executes(ctx -> pause(ctx, mod, ""))
                        .then(ClientCommands.argument("minutes", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    for (String word : List.of("5", "15", "30", "60", "off")) {
                                        if (word.startsWith(builder.getRemainingLowerCase())) builder.suggest(word);
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> pause(ctx, mod, StringArgumentType.getString(ctx, "minutes")))))
                // The button of an offer in chat. The number names the offer; it never holds a command.
                .then(ClientCommands.literal("do").then(ClientCommands.argument("number", IntegerArgumentType.integer(1))
                        .executes(ctx -> {
                            mod.helpKey().click(IntegerArgumentType.getInteger(ctx, "number"));
                            return 1;
                        })))
                // Last: Brigadier only comes here when no word above matches.
                .then(ClientCommands.argument("command", StringArgumentType.greedyString())
                        .suggests((ctx, builder) -> {
                            mod.services().modCommands().suggest(builder.getRemaining()).forEach(builder::suggest);
                            return builder.buildFuture();
                        })
                        .executes(ctx -> feature(ctx, mod, StringArgumentType.getString(ctx, "command"))));
    }

    /** Hands what was typed after {@code /sbu} to the feature that owns its first word. */
    private static int feature(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String line) {
        var reply = mod.services().modCommands().run(line);
        if (!reply.done()) return CommandTree.answer(ctx, new CommandHelp.Answer(reply.text(), reply.fill()));
        if (!reply.text().isEmpty()) say(ctx, reply.text());
        return 1;
    }

    private static int help(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String topic) {
        mod.services().modCommands().help().about(topic).forEach(line -> ctx.getSource().sendFeedback(CommandTree.line(line)));
        return 1;
    }

    /** Says why and returns true when the feature behind a command does not run now. */
    private static boolean unavailable(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String word) {
        var why = mod.services().modCommands().help().unavailable(word);
        why.ifPresent(answer -> CommandTree.answer(ctx, answer));
        return why.isPresent();
    }

    private static boolean unavailable(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod,
                                       String word, String feature) {
        var why = mod.services().modCommands().help().unavailable(word, Id.of(feature), "on SkyBlock");
        why.ifPresent(answer -> CommandTree.answer(ctx, answer));
        return why.isPresent();
    }

    /** For a list that can be edited while its feature is off: says so after the edit. */
    private static void remindOff(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String word) {
        var help = mod.services().modCommands().help();
        if (help.off(word)) unavailable(ctx, mod, word);
    }

    /** Says what is missing or wrong and returns true when a command cannot use what was typed. */
    private static boolean wrong(CommandContext<FabricClientCommandSource> ctx, String word, String input) {
        var needs = CommandHelp.check(word, input);
        needs.ifPresent(answer -> CommandTree.answer(ctx, answer));
        return needs.isPresent();
    }

    private static String none(String what, String name) {
        return "No " + what + " called \"" + name + "\". See /sbu " + what + " list";
    }

    private static SuggestionProvider<FabricClientCommandSource> names(Supplier<List<String>> names) {
        return (ctx, builder) -> {
            offer(builder, names.get());
            return builder.buildFuture();
        };
    }

    private static void offer(SuggestionsBuilder builder, List<String> words) {
        for (String word : words) {
            if (word.toLowerCase(Locale.ROOT).startsWith(builder.getRemainingLowerCase())) builder.suggest(word);
        }
    }

    private static int highlight(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String input) {
        var settings = mod.kernel().settings();
        var result = HighlightCommand.run(settings.get(HIGHLIGHT_NAMES), input);
        if (result.saved() != null) settings.set(HIGHLIGHT_NAMES, result.saved());
        say(ctx, result.message());
        remindOff(ctx, mod, "highlight");
        return 1;
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> perfCommands(SkyblockUltimateClient mod) {
        var root = ClientCommands.literal("perf").executes(ctx -> {
            say(ctx, "Preset: " + mod.kernel().settings().get(PERF_PRESET) + ". Change it: /sbu perf light");
            remindOff(ctx, mod, "perf");
            return 1;
        });
        for (String preset : PERF_PRESETS) {
            root.then(ClientCommands.literal(preset).executes(ctx -> {
                mod.kernel().settings().set(PERF_PRESET, preset);
                say(ctx, "Preset: " + preset);
                remindOff(ctx, mod, "perf");
                return 1;
            }));
        }
        return root;
    }

    private static int pause(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String text) {
        var result = PauseCommand.run(mod.kernel().settings(), text);
        say(ctx, result);
        return 1;
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> widgetCommands(SkyblockUltimateClient mod) {
        return ClientCommands.literal("widget")
                .executes(ctx -> listWidgets(ctx, mod))
                .then(ClientCommands.literal("list").executes(ctx -> listWidgets(ctx, mod)))
                .then(ClientCommands.literal("edit").executes(ctx -> {
                    mod.requestStudio(false);
                    return 1;
                }))
                .then(ClientCommands.literal("share")
                        .then(ClientCommands.argument("name", StringArgumentType.greedyString())
                                .suggests(names(() -> mod.services().custom().widgets().stream().map(w -> w.id()).toList()))
                                .executes(ctx -> shareCustom(ctx, mod, false))))
                .then(ClientCommands.literal("import")
                        .executes(ctx -> importCustom(ctx, mod, Minecraft.getInstance().keyboardHandler.getClipboard()))
                        .then(ClientCommands.argument("code", StringArgumentType.greedyString())
                                .executes(ctx -> importCustom(ctx, mod, StringArgumentType.getString(ctx, "code")))))
                .then(ClientCommands.literal("add")
                        .then(ClientCommands.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> putWidget(ctx, mod, mod.services().custom().freeWidgetId()))))
                .then(ClientCommands.literal("set")
                        .then(ClientCommands.argument("name", StringArgumentType.string())
                                .suggests(names(() -> mod.services().custom().widgets().stream().map(w -> w.id()).toList()))
                                .then(ClientCommands.argument("text", StringArgumentType.greedyString())
                                        .executes(ctx -> putWidget(ctx, mod, StringArgumentType.getString(ctx, "name"))))))
                .then(ClientCommands.literal("if")
                        .then(ClientCommands.argument("name", StringArgumentType.string())
                                .suggests(names(() -> mod.services().custom().widgets().stream().map(w -> w.id()).toList()))
                                .then(ClientCommands.argument("condition", StringArgumentType.greedyString())
                                        .executes(ctx -> widgetCondition(ctx, mod)))))
                .then(ClientCommands.literal("remove")
                        .then(ClientCommands.argument("name", StringArgumentType.greedyString())
                                .suggests(names(() -> mod.services().custom().widgets().stream().map(w -> w.id()).toList()))
                                .executes(ctx -> {
                                    String name = StringArgumentType.getString(ctx, "name");
                                    var custom = mod.services().custom();
                                    say(ctx, custom.widget(name).map(found -> custom.removeWidget(found.id())).orElse(false)
                                            ? "Removed " + name : none("widget", name));
                                    return 1;
                                })));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> keyCommands(SkyblockUltimateClient mod) {
        var root = ClientCommands.literal("key")
                .executes(ctx -> listKeys(ctx, mod))
                .then(ClientCommands.literal("list").executes(ctx -> listKeys(ctx, mod)))
                .then(ClientCommands.literal("edit").executes(ctx -> {
                    mod.requestKeys();
                    return 1;
                }))
                .then(ClientCommands.literal("share")
                        .executes(ctx -> shareKeys(ctx, mod.commandKeys(), ""))
                        .then(ClientCommands.argument("numbers", StringArgumentType.greedyString())
                                .executes(ctx -> shareKeys(ctx, mod.commandKeys(), StringArgumentType.getString(ctx, "numbers")))))
                .then(ClientCommands.literal("import").executes(ctx -> importKeys(ctx, mod.commandKeys(), "clipboard"))
                        .then(ClientCommands.literal("clipboard").executes(ctx -> importKeys(ctx, mod.commandKeys(), "clipboard")))
                        .then(ClientCommands.literal("confirm").executes(ctx -> importKeys(ctx, mod.commandKeys(), "confirm")))
                        .then(ClientCommands.literal("cancel").executes(ctx -> importKeys(ctx, mod.commandKeys(), "cancel")))
                        .then(ClientCommands.argument("share", StringArgumentType.greedyString())
                                .executes(ctx -> importKeys(ctx, mod.commandKeys(), StringArgumentType.getString(ctx, "share")))));
        for (String action : List.of("set", "combo", "when", "remove", "move", "test", "clear")) {
            var key = ClientCommands.argument("n", IntegerArgumentType.integer(1, CommandKeys.COUNT));
            com.mojang.brigadier.Command<FabricClientCommandSource> run =
                    ctx -> editKey(ctx, mod.commandKeys(), action, IntegerArgumentType.getInteger(ctx, "n"));
            switch (action) {
                case "set", "combo", "when" -> key.then(ClientCommands.argument("text", StringArgumentType.greedyString())
                        .executes(run));
                case "remove" -> key.then(ClientCommands.argument("i", IntegerArgumentType.integer(1, KeyPlan.MAX_VARIANTS))
                        .executes(run));
                case "move" -> key.then(ClientCommands.argument("from", IntegerArgumentType.integer(1, KeyPlan.MAX_VARIANTS))
                        .then(ClientCommands.argument("to", IntegerArgumentType.integer(1, KeyPlan.MAX_VARIANTS))
                                .executes(run)));
                default -> key.executes(run);
            }
            root.then(ClientCommands.literal(action).then(key));
        }
        return root;
    }

    private static int editKey(CommandContext<FabricClientCommandSource> ctx, CommandKeys keys, String action, int n) {
        KeyPlan plan = keys.book.plan(n);
        try {
            switch (action) {
                case "test" -> {
                    var lookup = keys.lookup(Minecraft.getInstance());
                    say(ctx, "Key " + n + " would do this now (nothing is sent):");
                    KeyContext.explain(plan, lookup).forEach(line -> say(ctx, line));
                    say(ctx, KeyContext.names().stream()
                            .map(name -> name + "=" + java.util.Objects.toString(lookup.apply(name), "missing"))
                            .collect(java.util.stream.Collectors.joining(", ")));
                }
                case "set" -> {
                    var updated = new KeyPlan(plan.variants(), StringArgumentType.getString(ctx, "text"));
                    keys.book.put(n, updated);
                    say(ctx, "Key " + n + " sends /" + updated.otherwise() + (keys.game().binding(n).isEmpty()
                            ? ". Give it a key in /sbu key edit" : " on " + keys.binding(n)));
                    warnKey(ctx, updated.otherwise());
                }
                case "combo" -> {
                    String text = StringArgumentType.getString(ctx, "text");
                    var combo = text.strip().equalsIgnoreCase("off") ? null : KeyCombo.parse(text);
                    keys.book.combo(n, combo);
                    int blocker = keys.book.blocker(n);
                    say(ctx, combo == null ? "Key " + n + " has no combination now" : "Key " + n + " also on "
                            + combo.label(keys.game()::keyName) + (blocker == 0 ? "" : ", but key " + blocker + " comes first"));
                }
                case "when" -> {
                    var variant = KeyVariant.parse(StringArgumentType.getString(ctx, "text"));
                    keys.book.put(n, plan.with(variant));
                    say(ctx, "Key " + n + " if " + variant.condition().source() + " → /" + variant.command());
                    warnKey(ctx, variant.command());
                }
                case "clear" -> {
                    keys.book.put(n, KeyPlan.EMPTY);
                    say(ctx, "Key " + n + " is empty now");
                }
                case "remove" -> {
                    int index = IntegerArgumentType.getInteger(ctx, "i");
                    keys.book.put(n, plan.without(index));
                    say(ctx, "Removed " + index + " from key " + n);
                }
                case "move" -> {
                    int from = IntegerArgumentType.getInteger(ctx, "from");
                    int to = IntegerArgumentType.getInteger(ctx, "to");
                    keys.book.put(n, plan.moved(from, to));
                    say(ctx, "Moved " + from + " to " + to + " on key " + n);
                }
                default -> throw new IllegalArgumentException("unknown key action");
            }
            return 1;
        } catch (IllegalArgumentException e) {
            return keyError(ctx, e);
        }
    }

    private static int keyError(CommandContext<FabricClientCommandSource> ctx, IllegalArgumentException e) {
        say(ctx, CommandHelp.sentence(e.getMessage()));
        return 0;
    }

    private static void warnKey(CommandContext<FabricClientCommandSource> ctx, String command) {
        KeyShare.risk(command).ifPresent(reason -> ctx.getSource().sendFeedback(
                Component.literal("[SBU] Warning: " + reason + ". Friends who import your keys do not get this one").withStyle(ChatFormatting.GRAY)));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> profile(SkyblockUltimateClient mod, String alias) {
        return ClientCommands.literal(alias).executes(ctx -> openProfile(ctx, mod, ""))
                .then(ClientCommands.argument("profile", StringArgumentType.greedyString())
                        .suggests((ctx, builder) -> {
                            String prefix = builder.getRemainingLowerCase();
                            if ("list".startsWith(prefix)) builder.suggest("list");
                            for (String name : ProfileViewer.names(mod.kernel().settings())) {
                                if (name.toLowerCase(java.util.Locale.ROOT).startsWith(prefix)) builder.suggest(name);
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> openProfile(ctx, mod, StringArgumentType.getString(ctx, "profile"))));
    }

    private static int openProfile(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String profile) {
        if (unavailable(ctx, mod, "pv")) return 0;
        mod.kernel().scheduler().scopedTo(ProfileViewer.OPEN).after(1, () ->
                mod.services().triggers().fire(ProfileViewer.OPEN, java.util.Map.of("profile", profile)));
        return 1;
    }

    private static int tab(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String args) {
        if (unavailable(ctx, mod, "tab")) return 0;
        mod.kernel().scheduler().scopedTo(TabWidgets.COMMAND).after(1, () ->
                mod.services().triggers().fire(TabWidgets.COMMAND, java.util.Map.of("args", args)));
        return 1;
    }

    private static boolean recipeEnabled(SkyblockUltimateClient mod) {
        return mod.session().context().onSkyblock() && mod.kernel().features().state(RecipeBook.ID) == FeatureState.ACTIVE;
    }

    private static int recipe(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String input) {
        var request = RecipeBookCommand.run(input);
        if (unavailable(ctx, mod, "recipe")) return 0;
        if (!recipeEnabled(mod)) say(ctx, "/sbu recipe works on SkyBlock");
        else if (!request.error().isEmpty()) say(ctx, request.error());
        else if (!RecipeBook.matches(mod.services().recipes(), mod.prices(), input)) say(ctx, "No recipe for \"" + input + "\". Search in /sbu recipe");
        else {
            mod.kernel().scheduler().scopedTo(RecipeBook.OPEN).after(1, () ->
                    mod.services().triggers().fire(RecipeBook.OPEN, java.util.Map.of("query", input)));
            return 1;
        }
        return 0;
    }

    private static int practice(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String input) {
        if (unavailable(ctx, mod, "practice")) return 0;
        input = input.strip().toLowerCase(Locale.ROOT);
        if (wrong(ctx, "practice", input)) return 0;
        var result = PracticeCommand.run(input);
        if (!result.error().isEmpty()) {
            say(ctx, result.error());
            return 0;
        }
        // Let chat finish closing before the command installs its screen.
        mod.kernel().scheduler().scopedTo(TermPractice.OPEN).after(1, () ->
                mod.services().triggers().fire(TermPractice.OPEN, result.ping() == null
                        ? java.util.Map.of("terminal", result.terminal())
                        : java.util.Map.of("terminal", result.terminal(), "ping", result.ping())));
        return 1;
    }

    /** {@code /sbu log}: opens the collection log, or edits it (docs/collection-log.md). */
    private static int log(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String input) {
        if (wrong(ctx, "log", input)) return 0;
        var result = io.github.maltenn.skyblockultimate.features.everyday.CollectionCommand.run(input);
        if (result.edit() != null) {
            if (unavailable(ctx, mod, "log")) return 0;
            mod.services().triggers().fire(io.github.maltenn.skyblockultimate.features.everyday.CollectionLog.EDIT,
                    result.edit());
        }
        if (result.message() != null) say(ctx, result.message());
        if (result.search() != null) mod.requestCollection(result.search());
        return 1;
    }

    /** {@code /sbu notes}: how many are waiting; a click opens their folder. */
    private static int notes(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        long count = mod.notes().count();
        if (count == 0) {
            say(ctx, "No notes yet. Write one: /sbu note the clock is too big");
            return 1;
        }
        ctx.getSource().sendFeedback(Component.literal("[SBU] " + count + (count == 1 ? " note" : " notes")
                + " on this PC. Click to open the folder")
                .withStyle(style -> style.withClickEvent(new ClickEvent.OpenFile(mod.notes().folder()))));
        return 1;
    }

    private static int hollows(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String args) {
        var values = mod.session().values();
        if (unavailable(ctx, mod, "hollows")) return 0;
        args = CommandHelp.translate("hollows", args);
        if (wrong(ctx, "hollows", args)) return 0;
        var pos = ctx.getSource().getPlayer().blockPosition();
        var result = HollowsCommand.run(values.get(HollowsLocations.DETAILS).orElse(""),
                Optional.of(new io.github.maltenn.skyblockultimate.api.world.Vec3(pos.getX(), pos.getY(), pos.getZ())), args);
        if ("share".equals(result.edit().get("action"))) mod.requestHollowsShare((String) result.edit().get("place"));
        else if (!result.edit().isEmpty()) mod.services().triggers().fire(HollowsLocations.EDIT, result.edit());
        if (!result.message().isEmpty()) say(ctx, result.message());
        return 1;
    }

    private static int todo(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String edit) {
        var settings = mod.kernel().settings();
        var key = io.github.maltenn.skyblockultimate.features.everyday.Todos.TASKS;
        if (PlayerLists.edit(mod, key, edit)) return 1;
        if (wrong(ctx, "todo", edit)) return 0;
        try {
            if (edit.strip().matches("(?i)import( clipboard)?")) {
                edit = "import " + Minecraft.getInstance().keyboardHandler.getClipboard().strip();
            }
            var result = io.github.maltenn.skyblockultimate.features.everyday.TodoCommand.run(settings.get(key), edit,
                    settings.get(io.github.maltenn.skyblockultimate.api.time.ClockFormat.STYLE));
            if (result.saved() != null) settings.set(key, result.saved());
            if (result.mark() != null) mod.services().triggers().fire(Id.of("everyday.todo_mark"),
                    java.util.Map.of("id", result.mark(), "done", result.done()));
            if (result.share() == null) say(ctx, result.message());
            else ctx.getSource().sendFeedback(Component.literal("[SBU] " + result.message())
                    .withStyle(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(result.share()))));
            if (result.saved() != null) remindOff(ctx, mod, "todo");
            return 1;
        } catch (IllegalArgumentException e) {
            say(ctx, e.getMessage());
            return 0;
        }
    }

    private static int alias(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String edit) {
        var settings = mod.kernel().settings();
        if (PlayerLists.edit(mod, WarpAlias.CUSTOM, edit)) return 1;
        edit = CommandHelp.translate("alias", edit);
        if (wrong(ctx, "alias", edit)) return 0;
        try {
            var result = AliasCommand.run(settings.get(WarpAlias.CUSTOM), settings.get(WarpAlias.OFF),
                    edit, AliasHost::declared);
            if (result.target() != null) {
                var risk = KeyShare.risk(result.target());
                if (risk.isPresent()) throw new IllegalArgumentException("Not saved: " + risk.get());
            }
            if (result.custom() != null) settings.set(WarpAlias.CUSTOM, result.custom());
            if (result.off() != null) settings.set(WarpAlias.OFF, result.off());
            say(ctx, result.message());
            if (result.custom() != null) remindOff(ctx, mod, "alias");
            if (result.added() != null && AliasHost.declared(result.added())) {
                say(ctx, "Hypixel has /" + result.added() + ": yours is not used while it does");
            }
            return 1;
        } catch (IllegalArgumentException e) {
            say(ctx, e.getMessage());
            return 0;
        }
    }

    private static int nav(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String edit) {
        var settings = mod.kernel().settings();
        var key = io.github.maltenn.skyblockultimate.features.everyday.QuickNav.BUTTONS;
        if (PlayerLists.edit(mod, key, edit)) return 1;
        if (wrong(ctx, "nav", edit)) return 0;
        try {
            if (edit.strip().matches("(?i)import( clipboard)?")) {
                edit = "import " + Minecraft.getInstance().keyboardHandler.getClipboard().strip();
            }
            var result = io.github.maltenn.skyblockultimate.features.everyday.NavCommand.run(
                    io.github.maltenn.skyblockultimate.features.everyday.NavList.saved(settings), edit, KeyShare::risk);
            if (result.saved() != null) settings.set(key, result.saved());
            if (result.share() == null) say(ctx, result.message());
            else ctx.getSource().sendFeedback(Component.literal("[SBU] " + result.message())
                    .withStyle(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(result.share()))));
            if (result.saved() != null) remindOff(ctx, mod, "nav");
            return 1;
        } catch (IllegalArgumentException e) {
            say(ctx, e.getMessage());
            return 0;
        }
    }

    private static int radial(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String edit) {
        var settings = mod.kernel().settings();
        var key = io.github.maltenn.skyblockultimate.features.everyday.Radial.SLICES;
        if (PlayerLists.edit(mod, key, edit)) return 1;
        if (wrong(ctx, "radial", edit)) return 0;
        try {
            if (edit.strip().matches("(?i)import( clipboard)?")) {
                edit = "import " + Minecraft.getInstance().keyboardHandler.getClipboard().strip();
            }
            var result = io.github.maltenn.skyblockultimate.features.everyday.RadialCommand.run(
                    settings.get(key), edit, KeyShare::risk);
            if (result.saved() != null) settings.set(key, result.saved());
            if (result.share() == null) say(ctx, result.message());
            else ctx.getSource().sendFeedback(Component.literal("[SBU] " + result.message())
                    .withStyle(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(result.share()))));
            if (result.saved() != null) remindOff(ctx, mod, "radial");
            return 1;
        } catch (IllegalArgumentException e) {
            say(ctx, e.getMessage());
            return 0;
        }
    }

    private static int shareKeys(CommandContext<FabricClientCommandSource> ctx, CommandKeys keys, String numbers) {
        try {
            var plans = new TreeMap<Integer, KeyPlan>();
            if (numbers.isBlank()) {
                for (int n = 1; n <= CommandKeys.COUNT; n++) {
                    plans.put(n, keys.book.plan(n));
                }
            } else {
                for (int n : KeyBook.numbers(numbers)) plans.put(n, keys.book.plan(n));
            }
            String share = KeyShare.export(plans);
            ctx.getSource().sendFeedback(Component.literal("[SBU] Click to copy your keys: " + share)
                    .withStyle(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(share))));
            if (share.length() + "/sbu key import ".length() > 256) {
                say(ctx, "Too long to send in chat. Whoever copies it types /sbu key import");
            }
            return 1;
        } catch (IllegalArgumentException e) {
            return keyError(ctx, e);
        }
    }

    private static int importKeys(CommandContext<FabricClientCommandSource> ctx, CommandKeys keys, String text) {
        try {
            switch (text) {
                case "cancel" -> {
                    keys.pending.cancel();
                    say(ctx, "Keys not taken over");
                }
                case "confirm" -> {
                    int count = keys.pending.confirm(keys.book, System.currentTimeMillis());
                    say(ctx, "Replaced " + count + (count == 1 ? " key" : " keys"));
                }
                default -> {
                    // Clipboard contents are data only, even if the clipboard literally says "confirm".
                    String data = text.equals("clipboard") ? Minecraft.getInstance().keyboardHandler.getClipboard() : text;
                    var preview = keys.pending.preview(data, System.currentTimeMillis());
                    say(ctx, "These keys would be replaced:");
                    preview.keys().forEach((n, plan) -> showKey(ctx, keys, n, plan, -1));
                    for (var skip : preview.skipped()) {
                        String part = skip.variant() == 0 ? "otherwise" : "variant " + skip.variant();
                        say(ctx, "Skipped key " + skip.key() + " " + part + " /" + skip.command() + " (" + skip.reason() + ")");
                    }
                    preview.problems().forEach(line -> say(ctx, line));
                    say(ctx, preview.keys().isEmpty() ? "Nothing in this code can be used"
                            : "Take them over within a minute: /sbu key import confirm");
                }
            }
            return 1;
        } catch (IllegalArgumentException e) {
            return keyError(ctx, e);
        }
    }

    /** The guided playtest (docs/guides/playtest.md). Guidance only: nothing is sent to the server. */
    private static LiteralArgumentBuilder<FabricClientCommandSource> playtestCommands(SkyblockUltimateClient mod) {
        return ClientCommands.literal("playtest")
                .executes(ctx -> {
                    say(ctx, "Guided playtest: walks you through what needs testing, one step at a time.");
                    mod.playtest().overview().forEach(line -> say(ctx, line));
                    say(ctx, "Microphone: " + (mod.playtest().micWanted() ? "§con" : "off")
                            + "§r  (/sbu playtest mic on|off; records to a file on this PC only)");
                    return 1;
                })
                .then(ClientCommands.literal("start")
                        .executes(ctx -> reply(ctx, mod.playtest().start("", false)))
                        .then(ClientCommands.literal("full")
                                .executes(ctx -> reply(ctx, mod.playtest().start("", true))))
                        .then(ClientCommands.argument("area", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    mod.playtest().playtest().script().areas().forEach(a -> builder.suggest(a.id()));
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> reply(ctx, mod.playtest().start(StringArgumentType.getString(ctx, "area"), false)))
                                .then(ClientCommands.literal("full").executes(ctx -> reply(ctx,
                                        mod.playtest().start(StringArgumentType.getString(ctx, "area"), true))))))
                .then(ClientCommands.literal("stop").executes(ctx -> reply(ctx, mod.playtest().stop("player"))))
                .then(ClientCommands.literal("next").executes(ctx -> step(ctx, mod, () -> mod.playtest().next(true))))
                .then(ClientCommands.literal("skip").executes(ctx -> step(ctx, mod, () -> mod.playtest().next(false))))
                .then(ClientCommands.literal("back").executes(ctx -> step(ctx, mod, () -> mod.playtest().back())))
                .then(ClientCommands.literal("mark").executes(ctx -> step(ctx, mod, () -> mod.playtest().mark("")))
                        .then(ClientCommands.argument("note", StringArgumentType.greedyString())
                                .executes(ctx -> step(ctx, mod,
                                        () -> mod.playtest().mark(StringArgumentType.getString(ctx, "note"))))))
                .then(ClientCommands.literal("mic")
                        .then(ClientCommands.literal("on").executes(ctx -> reply(ctx, mod.playtest().setMic(true))))
                        .then(ClientCommands.literal("off").executes(ctx -> reply(ctx, mod.playtest().setMic(false)))))
                .then(ClientCommands.literal("reset").executes(ctx -> {
                    mod.playtest().reset();
                    return reply(ctx, "Playtest progress cleared");
                }));
    }

    private static int step(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, Runnable action) {
        if (!mod.playtest().running()) {
            return reply(ctx, "No playtest running. Begin one: /sbu playtest start");
        }
        action.run();
        return 1;
    }

    static int reply(CommandContext<FabricClientCommandSource> ctx, String text) {
        say(ctx, text);
        return 1;
    }

    private static int resetCompass(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        if (unavailable(ctx, mod, "compass")) return 0;
        mod.services().triggers().fire(Id.of("mining.compass_reset"), java.util.Map.of());
        return reply(ctx, "Compass readings forgotten. Use the Wishing Compass again");
    }

    private static int line(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String text) {
        if (unavailable(ctx, mod, "line")) return 0;
        text = CommandHelp.translate("line", text);
        if (text.strip().equalsIgnoreCase("clipboard")) {
            String clipboard = Minecraft.getInstance().keyboardHandler.getClipboard().strip();
            text = clipboard.substring(0, Math.min(200, clipboard.length()));
        }
        mod.services().triggers().fire(Id.of("world.guide_line_command"), java.util.Map.of("text", text));
        return 1;
    }

    private static int waypointStyle(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod,
                                     String args) {
        var result = WaypointStyleCommand.run(mod.kernel().settings(), args);
        for (var change : result.changes()) {
            applyStyle(mod, change);
            if (change.setting().kind() == Setting.Kind.TOGGLE) mod.kernel().features().refresh();
        }
        say(ctx, result.message());
        return 1;
    }

    private static <T> void applyStyle(SkyblockUltimateClient mod, WaypointStyleCommand.Change<T> change) {
        var settings = mod.kernel().settings();
        if (change.value() == null) settings.reset(change.setting());
        else settings.set(change.setting(), change.value());
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> waypointCommands(SkyblockUltimateClient mod) {
        var paste = ClientCommands.literal("import")
                .executes(ctx -> importWaypoints(ctx, mod, ""))
                .then(ClientCommands.literal("confirm").executes(ctx -> importWaypoints(ctx, mod, "confirm")))
                .then(ClientCommands.literal("cancel").executes(ctx -> importWaypoints(ctx, mod, "cancel")));
        var copy = ClientCommands.literal("export").executes(ctx -> exportWaypoints(ctx, mod, WaypointFormat.SBU, ""));
        for (var format : WaypointFormat.values()) {
            paste.then(ClientCommands.literal(format.id()).executes(ctx -> importWaypoints(ctx, mod, format.id())));
            copy.then(ClientCommands.literal(format.id())
                    .executes(ctx -> exportWaypoints(ctx, mod, format, ""))
                    .then(ClientCommands.argument("route", StringArgumentType.greedyString())
                            .executes(ctx -> exportWaypoints(ctx, mod, format, StringArgumentType.getString(ctx, "route")))));
        }
        return ClientCommands.literal("waypoint")
                .executes(ctx -> listWaypoints(ctx, mod))
                .then(ClientCommands.literal("style")
                        .executes(ctx -> waypointStyle(ctx, mod, ""))
                        .then(ClientCommands.argument("args", StringArgumentType.greedyString())
                                .executes(ctx -> waypointStyle(ctx, mod, StringArgumentType.getString(ctx, "args")))))
                .then(ClientCommands.literal("list").executes(ctx -> listWaypoints(ctx, mod)))
                .then(ClientCommands.literal("edit").executes(ctx -> {
                    if (mod.requestWaypoints()) return 1;
                    say(ctx, "Waypoints belong to a SkyBlock island. Join SkyBlock first");
                    return 0;
                }))
                .then(paste)
                .then(copy)
                .then(ClientCommands.literal("share").executes(ctx -> exportWaypoints(ctx, mod, WaypointFormat.SBU, ""))
                        .then(ClientCommands.argument("route", StringArgumentType.greedyString()).executes(ctx ->
                                exportWaypoints(ctx, mod, WaypointFormat.SBU, StringArgumentType.getString(ctx, "route")))))
                .then(ClientCommands.literal("add").executes(ctx -> {
                    mod.saveWaypointHere();
                    return 1;
                }).then(ClientCommands.argument("name", StringArgumentType.greedyString())
                        .executes(ctx -> addWaypoint(ctx, mod))))
                .then(ClientCommands.literal("remove")
                        .then(ClientCommands.argument("name", StringArgumentType.greedyString())
                                .suggests(names(() -> mod.session().context().island().map(i -> mod.services().waypoints().savedOn(i).stream()
                                        .map(w -> w.name()).toList()).orElse(List.of())))
                                .executes(ctx -> {
                                    Optional<String> island = mod.session().context().island();
                                    String name = StringArgumentType.getString(ctx, "name");
                                    boolean removed = island.isPresent()
                                            && mod.services().waypoints().remove(island.get(), name);
                                    say(ctx, removed ? "Removed " + name : none("waypoint", name));
                                    return 1;
                                })));
    }

    private static IslandNames islandNames(SkyblockUltimateClient mod) {
        return mod.data() == null ? IslandNames.none() : new IslandNames(mod.data().data().islands());
    }

    private static int importWaypoints(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod,
            String action) {
        var pending = mod.waypointImport;
        var store = mod.services().waypoints();
        try {
            if (action.equals("confirm")) {
                var plan = pending.confirm(System.currentTimeMillis());
                plan.apply(store);
                say(ctx, "Added " + plan.summary());
                return 1;
            }
            pending.cancel();
            if (action.equals("cancel")) {
                say(ctx, "Waypoints not added");
                return 1;
            }
            var forced = action.isEmpty() ? Optional.<WaypointFormat>empty() : Optional.of(WaypointFormat.fromId(action));
            var read = WaypointCodec.read(Minecraft.getInstance().keyboardHandler.getClipboard(), forced, islandNames(mod));
            if (read instanceof WaypointCodec.Read.Failed failed) {
                say(ctx, "Cannot read what you copied: " + failed.reason());
                return 0;
            }
            var ok = (WaypointCodec.Read.Ok) read;
            var plan = WaypointImport.plan(ok.groups(), mod.session().context().island(), store::savedOn);
            say(ctx, "You copied " + ok.formatLabel() + ":");
            ok.notes().forEach(note -> say(ctx, note));
            plan.lines().forEach(line -> say(ctx, line));
            if (plan.changes().isEmpty()) return 0;
            pending.preview(plan, System.currentTimeMillis());
            say(ctx, "Add them within a minute: /sbu waypoint import confirm");
            return 1;
        } catch (IllegalArgumentException ex) {
            say(ctx, action.equals("confirm") ? "Nothing to add. Copy waypoints, then type /sbu waypoint import"
                    : CommandHelp.sentence(ex.getMessage()));
            return 0;
        }
    }

    private static int exportWaypoints(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod,
            WaypointFormat format, String route) {
        try {
            var islands = islandNames(mod);
            var island = mod.session().context().island();
            route = route.strip();
            int suffix = route.lastIndexOf('@');
            if (suffix == 0 || suffix > 0 && route.charAt(suffix - 1) == ' ') {
                String id = route.substring(suffix + 1);
                island = Optional.of(Id.of(id).value());
                route = route.substring(0, suffix).strip();
            }
            if (island.isEmpty()) throw new IllegalArgumentException("Join SkyBlock first");
            String id = island.get();
            var saved = mod.services().waypoints().savedOn(id);
            if (saved.isEmpty()) throw new IllegalArgumentException("No waypoints here yet. Add one: /sbu waypoint add gate");
            var groups = RouteNames.groupsOf(saved, id, route.isEmpty() ? Optional.empty() : Optional.of(route));
            if (groups.isEmpty()) throw new IllegalArgumentException("No route called \"" + route + "\" here. See /sbu waypoint list");
            Minecraft.getInstance().keyboardHandler.setClipboard(WaypointCodec.write(format, groups, islands));
            String what = route.isEmpty() ? saved.size() + " waypoints"
                    : groups.getFirst().name() + " (" + groups.getFirst().points().size() + " stops)";
            say(ctx, "Copied " + what + (format == WaypointFormat.SBU ? "" : " as " + format.id()));
            return 1;
        } catch (IllegalArgumentException ex) {
            say(ctx, CommandHelp.sentence(ex.getMessage()));
            return 0;
        }
    }

    private static int addWaypoint(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        Optional<String> island = mod.session().context().island();
        if (island.isEmpty()) {
            say(ctx, "Waypoints belong to a SkyBlock island. Join SkyBlock first");
            return 0;
        }
        if (mod.session().context().visiting()) {
            say(ctx, "You are visiting. Waypoints here are kept for your own island/Garden");
            return 0;
        }
        String name = StringArgumentType.getString(ctx, "name").strip();
        var pos = ctx.getSource().getPlayer().blockPosition();
        try {
            mod.services().waypoints().place(island.get(), name, pos.getX(), pos.getY(), pos.getZ(), WaypointHost.COLOR);
        } catch (IllegalArgumentException e) {
            say(ctx, CommandHelp.sentence(e.getMessage()));
            return 0;
        }
        say(ctx, "Added " + name + " at " + pos.getX() + " " + pos.getY() + " " + pos.getZ()
                + mod.session().values().get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.MINESHAFT_LAYOUT)
                        .map(kind -> ", for every " + kind + " shaft").orElse(""));
        return 1;
    }

    /** The setting of the combat.mob_highlight feature (same id, so the same value). */
    private static final Setting<String> HIGHLIGHT_NAMES = Setting.text("combat.mob_highlight.names", "");
    /** The performance.limits feature's preset (same id and choices, so the same value). */
    private static final List<String> PERF_PRESETS = List.of("off", "light", "strong", "custom");
    private static final Setting<String> PERF_PRESET = Setting.choice("performance.preset", "off", "off", "light",
            "strong", "custom");

    private static int listWaypoints(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        Optional<String> island = mod.session().context().island();
        var list = island.map(i -> mod.services().waypoints().on(i)).orElse(List.of());
        if (list.isEmpty()) {
            say(ctx, "No waypoints here yet. Stand somewhere and type /sbu waypoint add gate");
            return 1;
        }
        say(ctx, "Your waypoints here:");
        for (var w : list) {
            say(ctx, " " + w.name() + " at " + w.x() + " " + w.y() + " " + w.z());
        }
        return 1;
    }

    private static int listKeys(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        CommandKeys keys = mod.commandKeys();
        var lookup = keys.lookup(Minecraft.getInstance());
        say(ctx, "Your keys, * is what each would send now. Change them in /sbu key edit");
        for (int n = 1; n <= CommandKeys.COUNT; n++) {
            KeyPlan plan = keys.book.plan(n);
            showKey(ctx, keys, n, plan, plan.choose(lookup).map(KeyPlan.Choice::variant).orElse(-1));
        }
        keys.book.problems().forEach(line -> say(ctx, line));
        return 1;
    }

    private static void showKey(CommandContext<FabricClientCommandSource> ctx, CommandKeys keys,
                                int n, KeyPlan plan, int chosen) {
        var lookup = keys.lookup(Minecraft.getInstance());
        say(ctx, "Key " + n + " [" + keys.binding(n) + "]"
                + keys.book.combo(n).map(combo -> " or " + combo.label(keys.game()::keyName)).orElse(""));
        int i = 0;
        for (var variant : plan.variants()) {
            i++;
            say(ctx, (chosen == i ? "* " : "  ") + i + ". if " + variant.condition().source()
                    + " → /" + KeyTemplate.preview(variant.command(), lookup));
        }
        say(ctx, (chosen == 0 ? "* " : "  ") + "otherwise "
                + (plan.otherwise().isEmpty() ? "(none)" : "/" + KeyTemplate.preview(plan.otherwise(), lookup)));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> soundCommands(SkyblockUltimateClient mod) {
        return ClientCommands.literal("sound").executes(ctx -> {
                    mod.requestSounds("");
                    return 1;
                })
                .then(ClientCommands.literal("find").then(ClientCommands.argument("words", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            mod.requestSounds(StringArgumentType.getString(ctx, "words"));
                            return 1;
                        })))
                .then(ClientCommands.literal("list").executes(ctx -> {
                    var library = mod.services().alerts();
                    library.rescan(() -> {
                        say(ctx, library.folder() + (library.filesAvailable() ? "" : " (unavailable)"));
                        say(ctx, library.files().isEmpty() ? "No files of your own yet. Put .ogg files there"
                                : "Your files: " + String.join(", ", library.files()));
                        library.skipped().forEach(item -> say(ctx, "Skipped " + item));
                        if (!library.setup().routes().isEmpty()) say(ctx, "Sounds you picked for alerts:");
                        library.setup().routes().forEach((key, choice) -> say(ctx, key + " = " + choice.spec()));
                    });
                    return 1;
                }))
                .then(ClientCommands.literal("play")
                        .then(ClientCommands.argument("spec", StringArgumentType.greedyString()).executes(ctx -> {
                            var choice = SoundChoice.parse(StringArgumentType.getString(ctx, "spec"));
                            if (choice.isEmpty()) {
                                say(ctx, "No sound called \"" + StringArgumentType.getString(ctx, "spec")
                                        + "\". Try /sbu sound play bell, or pick one in /sbu sound");
                                return 0;
                            }
                            mod.services().alerts().play(choice.get());
                            return 1;
                        })));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> ruleCommands(SkyblockUltimateClient mod) {
        return ClientCommands.literal("rule")
                .executes(ctx -> listRules(ctx, mod))
                .then(ClientCommands.literal("list").executes(ctx -> listRules(ctx, mod)))
                .then(ClientCommands.literal("edit").executes(ctx -> {
                    mod.requestStudio(true);
                    return 1;
                }))
                .then(ClientCommands.literal("share")
                        .then(ClientCommands.argument("name", StringArgumentType.greedyString())
                                .suggests(names(() -> mod.services().custom().rules().stream().map(r -> r.name()).toList()))
                                .executes(ctx -> shareCustom(ctx, mod, true))))
                .then(ClientCommands.literal("import")
                        .executes(ctx -> importCustom(ctx, mod, Minecraft.getInstance().keyboardHandler.getClipboard()))
                        .then(ClientCommands.argument("code", StringArgumentType.greedyString())
                                .executes(ctx -> importCustom(ctx, mod, StringArgumentType.getString(ctx, "code")))))
                .then(ClientCommands.literal("add")
                        .then(ClientCommands.argument("name", StringArgumentType.string())
                                .then(ClientCommands.argument("rule", StringArgumentType.greedyString())
                                        .executes(ctx -> addRule(ctx, mod)))))
                .then(ClientCommands.literal("remove")
                        .then(ClientCommands.argument("name", StringArgumentType.greedyString())
                                .suggests(names(() -> mod.services().custom().rules().stream().map(r -> r.name()).toList()))
                                .executes(ctx -> {
                                    String name = StringArgumentType.getString(ctx, "name");
                                    say(ctx, mod.services().custom().removeRule(name)
                                            ? "Removed " + name : none("rule", name));
                                    return 1;
                                })))
                .then(ClientCommands.literal("on")
                        .then(ClientCommands.argument("name", StringArgumentType.greedyString())
                                .suggests(names(() -> mod.services().custom().rules().stream().map(r -> r.name()).toList()))
                                .executes(ctx -> switchRule(ctx, mod, true))))
                .then(ClientCommands.literal("off")
                        .then(ClientCommands.argument("name", StringArgumentType.greedyString())
                                .suggests(names(() -> mod.services().custom().rules().stream().map(r -> r.name()).toList()))
                                .executes(ctx -> switchRule(ctx, mod, false))));
    }

    /** Copies one widget or rule as a code. */
    private static int shareCustom(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, boolean rules) {
        String name = StringArgumentType.getString(ctx, "name");
        var custom = mod.services().custom();
        try {
            var code = rules ? custom.rules().stream().filter(r -> r.name().equals(name)).findFirst()
                    .or(() -> custom.rules().stream().filter(r -> r.name().equalsIgnoreCase(name.strip())).findFirst()).map(ShareCode::of)
                    : custom.widget(name).map(ShareCode::of);
            if (code.isEmpty()) {
                say(ctx, none(rules ? "rule" : "widget", name));
                return 0;
            }
            Minecraft.getInstance().keyboardHandler.setClipboard(code.get());
            say(ctx, "Copied " + name + ". Send the code to a friend, who types /sbu " + (rules ? "rule" : "widget") + " import");
            return 1;
        } catch (IllegalArgumentException e) {
            say(ctx, "Not copied: " + e.getMessage());
            return 0;
        }
    }

    /** Opens what a code holds in the editor, which asks before it is added. Either word takes either kind. */
    private static int importCustom(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String text) {
        // The word that the other imports know.
        String code = text.strip().equals("clipboard") ? Minecraft.getInstance().keyboardHandler.getClipboard() : text;
        var read = ShareCode.read(code);
        if (read instanceof ShareCode.Read.Failed failed) {
            say(ctx, failed.why());
            return 0;
        }
        mod.requestShared(read instanceof ShareCode.Read.OneRule, code);
        return 1;
    }

    /** Lines are separated by " | ". */
    private static int putWidget(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String name) {
        CustomContent custom = mod.services().custom();
        try {
            List<Template> lines = Arrays.stream(StringArgumentType.getString(ctx, "text").split(" \\| "))
                    .map(Template::parse).toList();
            boolean known = custom.widget(name).isPresent();
            custom.putWidget(custom.widget(name).map(w -> w.withLines(lines))
                    .orElseGet(() -> new CustomContent.CustomWidget(name, lines, Optional.empty())));
            say(ctx, (known ? "Changed " : "Added ") + name + ". Move it in /sbu hud");
            return 1;
        } catch (IllegalArgumentException e) {
            say(ctx, CommandHelp.sentence(e.getMessage()));
            return 0;
        }
    }

    private static int widgetCondition(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        CustomContent custom = mod.services().custom();
        String name = StringArgumentType.getString(ctx, "name");
        String condition = StringArgumentType.getString(ctx, "condition");
        var widget = custom.widget(name);
        if (widget.isEmpty()) {
            say(ctx, none("widget", name));
            return 0;
        }
        try {
            Optional<Expression> showIf = condition.equalsIgnoreCase("always") ? Optional.empty()
                    : Optional.of(Expression.parse(condition));
            custom.putWidget(widget.get().withShowIf(showIf));
            say(ctx, showIf.isEmpty() ? name + " always shows"
                    : name + " shows only while " + condition);
            return 1;
        } catch (IllegalArgumentException e) {
            say(ctx, CommandHelp.sentence(e.getMessage()));
            return 0;
        }
    }

    private static int listWidgets(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var widgets = mod.services().custom().widgets();
        if (widgets.isEmpty()) {
            say(ctx, "No cards of your own yet. Make one in /sbu widget edit");
            return 1;
        }
        for (var widget : widgets) {
            say(ctx, widget.id() + (widget.title().equals(widget.id()) ? "" : " (" + widget.title() + ")") + ": " + String.join(" | ", widget.lines().stream().map(Template::source).toList())
                    + widget.showIf().map(e -> " §7(if " + e.source() + ")").orElse(""));
        }
        return 1;
    }

    private static int addRule(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        String name = StringArgumentType.getString(ctx, "name");
        try {
            CustomContent.Rule rule = RuleSpec.parse(name, StringArgumentType.getString(ctx, "rule"));
            var before = mod.services().custom().rules().stream().filter(r -> r.name().equals(name)).findFirst();
            mod.services().custom().putRule(rule);
            before.ifPresent(old -> say(ctx, "Replaced " + old.describe()));
            say(ctx, (before.isEmpty() ? "Added " : "Now ") + rule.describe());
            return 1;
        } catch (IllegalArgumentException e) {
            say(ctx, CommandHelp.sentence(e.getMessage()));
            return 0;
        }
    }

    private static int listRules(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var rules = mod.services().custom().rules();
        if (rules.isEmpty()) {
            say(ctx, "No rules yet. Make one in /sbu rule edit");
            return 1;
        }
        rules.forEach(rule -> say(ctx, rule.describe()));
        return 1;
    }

    private static int switchRule(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, boolean on) {
        String name = StringArgumentType.getString(ctx, "name");
        say(ctx, mod.services().custom().setRuleEnabled(name, on)
                ? name + (on ? " is on" : " is off") : none("rule", name));
        return 1;
    }

    private static int listValues(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod,
                                  String filter) {
        var values = mod.session().values();
        int shown = 0;
        for (Id id : values.published()) {
            if (!id.value().contains(filter)) {
                continue;
            }
            String value = values.get(id).map(v -> Template.format(v, "")).orElse("-");
            if (value.length() > VALUE_CHARS) value = value.substring(0, VALUE_CHARS) + "…"; // a whole log or map in one line
            say(ctx, "{" + id.value() + "} = " + value);
            shown++;
        }
        if (shown == 0) {
            say(ctx, "No values" + (filter.isEmpty() ? "" : " with \"" + filter + "\" in the name") + " right now");
        }
        return 1;
    }

    private static int resetTracker(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        String name = StringArgumentType.getString(ctx, "tracker").toLowerCase(Locale.ROOT);
        var trackers = mod.services().trackers();
        if (!trackers.has(name) || !trackers.resetSession(Id.of(name))) {
            say(ctx, "No tracker called \"" + name + "\". See /sbu tracker list");
            return 0;
        }
        say(ctx, "This session of " + name + " starts again");
        return 1;
    }

    private static int pauseTrackers(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var trackers = mod.services().trackers();
        trackers.setPaused(!trackers.paused());
        say(ctx, trackers.paused() ? "Trackers paused. Go on with /sbu tracker pause" : "Trackers go on");
        return 1;
    }

    private static int copyTrackers(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, boolean wanted) {
        try {
            boolean second = mod.services().trackers().copyOther(wanted);
            say(ctx, !second ? "Only for a second account in the same co-op. This profile's numbers are yours already"
                    : wanted ? "Restart the game to start from a copy of their numbers. Changed your mind? /sbu tracker copy no"
                    : "You keep your own numbers");
            return second ? 1 : 0;
        } catch (IOException e) {
            say(ctx, "That could not be saved. Try again in a moment");
            return 0;
        }
    }

    private static int listTrackers(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var names = mod.services().trackers().counting().stream().map(Id::value).toList();
        say(ctx, names.isEmpty() ? "No tracker has counted anything this session yet"
                : "Counting this session: " + String.join(", ", names) + ". Start one again: /sbu tracker reset " + names.getFirst());
        return 1;
    }

    private static int hideNotices(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        int count = mod.notices().dismissAll();
        return reply(ctx, count == 0 ? "No notices to hide" : count == 1 ? "Hid 1 notice" : "Hid " + count + " notices");
    }

    private static int status(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var session = mod.session();
        var gate = io.github.maltenn.skyblockultimate.core.PauseGate.SWITCH;
        if (mod.kernel().settings().get(gate)) say(ctx, "Paused: features are off until /sbu pause off");
        say(ctx, "Context: " + session.context());
        String profile = mod.services().trackers().profile();
        say(ctx, "Network: " + session.networkStatus() + " | profile " + profile.substring(0,
                Math.min(profile.length(), profile.startsWith("alpha-") ? 14 : 8)));
        say(ctx, "Mod API location: " + session.location().map(Facts.Location::toString).orElse("none yet"));
        say(ctx, "Sidebar: " + session.scoreboard().title().plain() + " (" + session.scoreboard().lines().size()
                + " lines)");
        say(ctx, "Tab list: " + session.tabList().entries().size() + " entries");
        say(ctx, "Menu: " + session.menu().map(menu -> menu.title().plain()).orElse("none")
                + session.menuContents().map(c -> " (" + c.items().size() + " items)").orElse(""));
        String actionBar = session.actionBar().plain();
        say(ctx, "Action bar: " + (actionBar.isBlank() ? "none" : actionBar));
        say(ctx, "Facts: " + session.factsSeen() + " processed, " + mod.queue().dropped() + " dropped");
        say(ctx, "Hooks: " + CaptureHooks.watches());
        var suggestions = io.github.maltenn.skyblockultimate.platform.chat.CommandCompletion.HOOK;
        say(ctx, suggestions.name() + " " + suggestions.status());
        say(ctx, "Settings: " + mod.settingsFile().file()
                + (mod.settingsFile().hasUnsavedChanges() ? " (unsaved changes)" : ""));
        say(ctx, "HUD: " + mod.hud().runtime().widgets().size() + " widget(s), layout " + mod.hud().file()
                + ", " + mod.hud().frames() + " frames drawn");
        say(ctx, "Data: " + (mod.data() == null ? "not loaded" : mod.data().status()));
        say(ctx, "Flares: " + mod.flareStatus());
        say(ctx, "Tic Tac Toe board reading: " + mod.boardStatus());
        say(ctx, "Items: " + mod.items().status());
        if (!mod.wikiKeyAvailable()) say(ctx, "wiki key unavailable");
        say(ctx, "UI text: " + io.github.maltenn.skyblockultimate.platform.ui.UiFonts.status());
        say(ctx, "Menu look: " + io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle.status());
        say(ctx, "Game menus: " + io.github.maltenn.skyblockultimate.platform.ui.VanillaSkin.status());
        say(ctx, "Rectangle batches: " + io.github.maltenn.skyblockultimate.platform.ui.QuadBatch.status());
        mod.prices().status().forEach(line -> say(ctx, "Prices: " + line));
        say(ctx, io.github.maltenn.skyblockultimate.platform.item.ItemHooks.backgroundStatus());
        say(ctx, "Duplicate enchants: " + io.github.maltenn.skyblockultimate.platform.item.ItemHooks.enchantStatus());
        say(ctx, "Menu tooltip filters: " + io.github.maltenn.skyblockultimate.platform.item.ItemHooks.filterStatus());
        say(ctx, "Item protection hook: " + (io.github.maltenn.skyblockultimate.platform.item.ItemGuardHook.applied()
                ? "applied" : "missing, protection is off"));
        say(ctx, "Slot lock key: " + (mod.slotKeyAvailable() ? "registered" : "missing")
                + "; hotbar marks: " + io.github.maltenn.skyblockultimate.platform.item.ItemHooks.markStatus());
        say(ctx, "Item use guard: " + (io.github.maltenn.skyblockultimate.platform.item.ItemGuardHook.useHookApplied()
                ? "registered" : "missing, use guard is off"));
        say(ctx, io.github.maltenn.skyblockultimate.platform.render.NameTagTextHook.status());
        say(ctx, "Smart skip: " + io.github.maltenn.skyblockultimate.platform.render.UnseenWork.status());
        say(ctx, "Names in the world: " + io.github.maltenn.skyblockultimate.platform.world.WorldFont.status()
                + "; floating text: " + io.github.maltenn.skyblockultimate.platform.world.FloatingFont.status());
        say(ctx, "Marks through walls: " + io.github.maltenn.skyblockultimate.platform.world.ThroughWalls.status());
        say(ctx, io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook.cleanupStatus());
        say(ctx, io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook.localStatus());
        say(ctx, "Block change hook: " + (WorldSignals.blockHookApplied() ? "applied" : "missing"));
        say(ctx, "Render limits: entity hook " + (io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook
                .entityHookApplied() ? "applied" : "missing") + ", tree debris "
                + (io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook.treeDebrisAvailable()
                        ? "applied" : "unavailable") + ", particle hook "
                + (io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook.particleHookApplied() ? "applied" : "missing")
                + ", sound hook "
                + (io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook.soundHookApplied() ? "applied" : "missing")
                + ", " + io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook.hiddenCount() + " entities hidden"
                + ", " + io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook.stats().otherHooksHidden() + " hooks hidden"
                + ", " + io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook.stats().fishingParticlesDropped() + " fishing particles dropped"
                + ", block effects hook " + (io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook
                        .blockEffectsHookApplied() ? "applied" : "missing")
                + ", " + io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook.stats().particlesDropped() + " particles dropped"
                + ", " + io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook.stats().blockEffectsDropped() + " block effects dropped"
                + (io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook.failed() ? ", FAILED (off)" : ""));
        say(ctx, "Vanilla HUD: " + mod.hud().vanilla().state()
                + (mod.hud().vanilla().failures() > 0 ? ", " + mod.hud().vanilla().failures() + " failed measurement(s)" : ""));
        say(ctx, "Custom: " + mod.services().custom().widgets().size() + " widget(s), "
                + mod.services().custom().rules().size() + " rule(s); trackers for profile "
                + mod.services().trackers().profile());
        say(ctx, mod.services().chatFilter().status());
        say(ctx, DisplayMaskHook.status());
        say(ctx, io.github.maltenn.skyblockultimate.platform.capture.SidebarLinesHook.status());
        say(ctx, "Recording: " + (mod.recorder().isRecording() ? mod.recorder().file() : "off")
                + ", silent " + (mod.liveCapture().isOn() ? "on" : "off"));
        say(ctx, "Playtest: " + (mod.playtest().running() ? mod.playtest().logFile() : "off")
                + ", microphone " + (mod.playtest().mic().isOn() ? "recording to " + mod.playtest().mic().file()
                : mod.playtest().micWanted() ? "on for the next playtest" : "off"));
        var steps = mod.guide().guide().steps();
        say(ctx, "Recording guide: " + steps.stream().filter(step -> !step.done()).count() + " of " + steps.size()
                + " steps left");
        say(ctx, "Shareable report: /sbu diagnostics");
        return 1;
    }

    private static int listNotices(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var board = mod.notices().board();
        if (board.current().isEmpty()) {
            say(ctx, "No news from us right now");
            return 1;
        }
        for (var notice : board.current()) {
            say(ctx, NoticeHost.colour(notice.severity()) + notice.title() + "§r: " + notice.text()
                    + (board.isDismissed(notice) ? " §7(dismissed)" : ""));
        }
        return 1;
    }

    private static int startRecording(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        try {
            Path file = mod.recorder().start();
            say(ctx, "Recording to " + file);
            return 1;
        } catch (IOException e) {
            say(ctx, "Recording could not start: " + e.getMessage());
            return 0;
        }
    }

    /** Records in the background, on every visit to SkyBlock, and shows nothing (docs/guides/capture.md). */
    private static int silentRecording(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String on) {
        try {
            say(ctx, mod.liveCapture().run(on));
            return 1;
        } catch (IllegalArgumentException e) {
            say(ctx, e.getMessage());
            return 0;
        }
    }

    private static int stopRecording(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        if (mod.liveCapture().isOn()) {
            boolean both = mod.recorder().isRecording();
            int done = silentRecording(ctx, mod, "off");
            if (!both) return done;
        }
        long count = mod.recorder().stop();
        say(ctx, mod.recorder().file() == null ? "Nothing was recorded. Begin with /sbu record start"
                : "Recording stopped. " + count + " events saved in " + mod.recorder().file());
        return 1;
    }

    private static int toggleGuide(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        boolean on = mod.guide().toggle();
        say(ctx, "Recording guide " + (on ? "shown" : "hidden (it still shows while recording)")
                + ". Start recording with /sbu record start; items tick off as you visit them.");
        return 1;
    }

    private static int listGuide(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var steps = mod.guide().guide().steps();
        var left = steps.stream().filter(step -> !step.done()).toList();
        say(ctx, "Recording guide: " + left.size() + " of " + steps.size() + " steps left");
        for (var step : left) {
            say(ctx, " - " + step.area() + ": " + step.hint() + (step.optional() ? " (if you can)" : "")
                    + (step.seen() > 0 ? " §a(" + step.seen() + " of " + step.parts() + " seen)" : "")
                    + (step.detail().isEmpty() ? "" : " §7" + step.detail()));
        }
        return 1;
    }

    /** Measures the next ten seconds and lists what the mod spent its time on. */
    private static int cost(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        CostMeter meter = CostMeter.start();
        long start = System.nanoTime();
        say(ctx, "Measuring for " + COST_SECONDS + " seconds, keep playing");
        mod.kernel().scheduler().scopedTo(Id.of("sbu.cost")).after(COST_SECONDS * 20, () -> {
            if (!CostMeter.stop(meter)) {
                return; // asked again meanwhile: that one answers
            }
            double seconds = (System.nanoTime() - start) / 1e9;
            var costs = meter.costs("");
            double all = costs.stream().mapToLong(CostMeter.Cost::nanos).sum() / 1e6 / seconds;
            say(ctx, String.format(Locale.ROOT, "%.2f ms of every second (%.2f%%). Costliest:", all, all / 10));
            costs.stream().limit(COST_ROWS).forEach(cost -> say(ctx, String.format(Locale.ROOT, "%.3f ms  %s  (%.0f/s)",
                    cost.nanos() / 1e6 / seconds, cost.owner(), cost.calls() / seconds)));
        });
        return 1;
    }

    private static void say(CommandContext<FabricClientCommandSource> ctx, String text) {
        ctx.getSource().sendFeedback(Component.literal("[SBU] " + text));
    }

    private static int tag(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String edit) {
        var settings = mod.kernel().settings();
        var key = PlayerTags.ENTRIES;
        if (PlayerLists.edit(mod, key, edit)) return 1;
        // "/sbu tag <player> <note>" works too, so only a verb alone is wrong here.
        if (!edit.strip().contains(" ") && List.of("add", "remove").contains(edit.strip()) && wrong(ctx, "tag", edit)) return 0;
        edit = CommandHelp.translate("tag", edit);
        try {
            var keyboard = net.minecraft.client.Minecraft.getInstance().keyboardHandler;
            if (edit.strip().equalsIgnoreCase("export")) {
                String saved = settings.get(key);
                if (!saved.isBlank()) keyboard.setClipboard(saved);
                say(ctx, saved.isBlank() ? "No tagged players. /sbu tag <player> <note>" : "Tags copied. /sbu tag import reads them");
                return 1;
            }
            var result = edit.strip().equalsIgnoreCase("import")
                    ? PlayerTagCommand.read(settings.get(key), keyboard.getClipboard())
                    : PlayerTagCommand.run(settings.get(key), edit);
            if (result.saved() != null) settings.set(key, result.saved());
            say(ctx, result.message());
            if (result.saved() != null) remindOff(ctx, mod, "tag");
            return 1;
        } catch (IllegalArgumentException e) {
            say(ctx, e.getMessage());
            return 0;
        }
    }
}
