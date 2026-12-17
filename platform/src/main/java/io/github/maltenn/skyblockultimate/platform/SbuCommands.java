package io.github.maltenn.skyblockultimate.platform;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.custom.Expression;
import io.github.maltenn.skyblockultimate.core.custom.RuleSpec;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

/**
 * The {@code /sbu} client command. {@code hud} opens the HUD editor; the developer tools: {@code status} shows what
 * the mod currently knows, {@code record start|stop} writes the fact stream to a file for tests.
 * {@code widget}, {@code rule}, {@code values} and {@code tracker} manage the player's own widgets,
 * rules and trackers (docs/customization.md).
 * These commands only print locally; nothing is sent to the server.
 */
final class SbuCommands {
    private SbuCommands() {
    }

    static LiteralArgumentBuilder<FabricClientCommandSource> build(SkyblockUltimateClient mod) {
        return ClientCommands.literal("sbu")
                .then(ClientCommands.literal("status").executes(ctx -> status(ctx, mod)))
                .then(ClientCommands.literal("wiki").executes(ctx -> {
                    var held = mod.itemHooks().bridge().read(ctx.getSource().getPlayer().getMainHandItem());
                    if (held.isEmpty()) {
                        say(ctx, "Hold or hover an item");
                        return 0;
                    }
                    var item = held.orElseThrow();
                    mod.kernel().events().post(new ItemKeyPressed("wiki", held, item.name(), item.lore(),
                            Optional.empty()));
                    return 1;
                }).then(ClientCommands.argument("name", StringArgumentType.greedyString()).executes(ctx -> {
                    mod.kernel().events().post(new ItemKeyPressed("wiki", Optional.empty(),
                            StringArgumentType.getString(ctx, "name"), List.of(), Optional.empty()));
                    return 1;
                })))
                .then(ClientCommands.literal("protect").executes(ctx -> {
                    var held = mod.itemHooks().bridge().read(ctx.getSource().getPlayer().getMainHandItem());
                    if (held.isEmpty()) {
                        say(ctx, "Hold a SkyBlock item to toggle protection.");
                        return 0;
                    }
                    var item = held.get();
                    boolean locked = ItemLocks.toggle(mod.kernel().settings(), item);
                    say(ctx, (locked ? "Locked " : "Unlocked ") + item.name()
                            + (item.uuid().isEmpty() ? " (all stacks)" : ""));
                    return 1;
                }))
                .then(ClientCommands.literal("hud").executes(ctx -> {
                    mod.requestHudEditor();
                    return 1;
                }))
                .then(ClientCommands.literal("tour").executes(ctx -> {
                    mod.requestTour();
                    return 1;
                }))
                .then(ClientCommands.literal("settings").executes(ctx -> {
                    mod.requestSettings("");
                    return 1;
                }).then(ClientCommands.argument("search", StringArgumentType.greedyString()).executes(ctx -> {
                    mod.requestSettings(StringArgumentType.getString(ctx, "search"));
                    return 1;
                })))
                .then(ClientCommands.literal("record")
                        .then(ClientCommands.literal("start").executes(ctx -> startRecording(ctx, mod)))
                        .then(ClientCommands.literal("stop").executes(ctx -> stopRecording(ctx, mod))))
                .then(ClientCommands.literal("notices").executes(ctx -> listNotices(ctx, mod))
                        .then(ClientCommands.literal("dismiss").executes(ctx -> {
                            int count = mod.notices().dismissAll();
                            say(ctx, count == 0 ? "No notices to dismiss" : "Dismissed " + count + " notice(s)");
                            return 1;
                        })))
                .then(widgetCommands(mod))
                .then(keyCommands(mod))
                .then(waypointCommands(mod))
                .then(ClientCommands.literal("compass").then(ClientCommands.literal("reset").executes(ctx -> {
                    mod.services().triggers().fire(Id.of("mining.compass_reset"), java.util.Map.of());
                    return 1;
                })))
                .then(ClientCommands.literal("highlight")
                        .executes(ctx -> {
                            String names = mod.kernel().settings().get(HIGHLIGHT_NAMES);
                            say(ctx, names.isBlank() ? "No mobs highlighted. /sbu highlight <name>, <name>..."
                                    : "Highlighted mobs: " + names + " (/sbu highlight off to stop)");
                            return 1;
                        })
                        .then(ClientCommands.argument("names", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    String names = StringArgumentType.getString(ctx, "names").strip();
                                    boolean off = names.equalsIgnoreCase("off");
                                    mod.kernel().settings().set(HIGHLIGHT_NAMES, off ? "" : names);
                                    say(ctx, off ? "Mob highlight off" : "Highlighting " + names + " where you can see them");
                                    return 1;
                                })))
                .then(ClientCommands.literal("perf")
                        .executes(ctx -> {
                            say(ctx, "Performance preset: " + mod.kernel().settings().get(PERF_PRESET)
                                    + ". /sbu perf off|light|strong|custom");
                            return 1;
                        })
                        .then(ClientCommands.argument("preset", StringArgumentType.word())
                                .suggests((c, b) -> {
                                    PERF_PRESETS.forEach(b::suggest);
                                    return b.buildFuture();
                                })
                                .executes(ctx -> {
                                    String preset = StringArgumentType.getString(ctx, "preset").toLowerCase(java.util.Locale.ROOT);
                                    if (!PERF_PRESETS.contains(preset)) {
                                        say(ctx, "Presets: " + String.join(", ", PERF_PRESETS));
                                        return 0;
                                    }
                                    mod.kernel().settings().set(PERF_PRESET, preset);
                                    say(ctx, "Performance preset: " + preset);
                                    return 1;
                                })))
                .then(ruleCommands(mod))
                .then(ClientCommands.literal("values").executes(ctx -> listValues(ctx, mod, ""))
                        .then(ClientCommands.argument("filter", StringArgumentType.word())
                                .executes(ctx -> listValues(ctx, mod, StringArgumentType.getString(ctx, "filter")))))
                .then(ClientCommands.literal("tracker")
                        .then(ClientCommands.literal("reset")
                                .then(ClientCommands.argument("tracker", StringArgumentType.word())
                                        .executes(ctx -> resetTracker(ctx, mod)))))
                .then(playtestCommands(mod))
                .then(ClientCommands.literal("guide").executes(ctx -> toggleGuide(ctx, mod))
                        .then(ClientCommands.literal("list").executes(ctx -> listGuide(ctx, mod)))
                        .then(ClientCommands.literal("reset").executes(ctx -> {
                            mod.guide().reset();
                            say(ctx, "Recording guide: progress cleared");
                            return 1;
                        })));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> widgetCommands(SkyblockUltimateClient mod) {
        return ClientCommands.literal("widget")
                .executes(ctx -> listWidgets(ctx, mod))
                .then(ClientCommands.literal("list").executes(ctx -> listWidgets(ctx, mod)))
                .then(ClientCommands.literal("add")
                        .then(ClientCommands.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> putWidget(ctx, mod, mod.services().custom().freeWidgetId()))))
                .then(ClientCommands.literal("set")
                        .then(ClientCommands.argument("name", StringArgumentType.word())
                                .then(ClientCommands.argument("text", StringArgumentType.greedyString())
                                        .executes(ctx -> putWidget(ctx, mod, StringArgumentType.getString(ctx, "name"))))))
                .then(ClientCommands.literal("if")
                        .then(ClientCommands.argument("name", StringArgumentType.word())
                                .then(ClientCommands.argument("condition", StringArgumentType.greedyString())
                                        .executes(ctx -> widgetCondition(ctx, mod)))))
                .then(ClientCommands.literal("remove")
                        .then(ClientCommands.argument("name", StringArgumentType.word())
                                .executes(ctx -> {
                                    String name = StringArgumentType.getString(ctx, "name");
                                    say(ctx, mod.services().custom().removeWidget(name)
                                            ? "Removed widget " + name : "No widget called " + name);
                                    return 1;
                                })));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> keyCommands(SkyblockUltimateClient mod) {
        return ClientCommands.literal("key")
                .executes(ctx -> listKeys(ctx, mod))
                .then(ClientCommands.literal("list").executes(ctx -> listKeys(ctx, mod)))
                .then(ClientCommands.literal("set")
                        .then(ClientCommands.argument("n", IntegerArgumentType.integer(1, CommandKeys.COUNT))
                                .then(ClientCommands.argument("command", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            int n = IntegerArgumentType.getInteger(ctx, "n");
                                            mod.commandKeys().set(n, StringArgumentType.getString(ctx, "command"));
                                            say(ctx, "Key " + n + " (" + mod.commandKeys().binding(n) + ") sends /"
                                                    + mod.commandKeys().command(n).orElse("") + ". Bind it in Controls.");
                                            return 1;
                                        }))))
                .then(ClientCommands.literal("clear")
                        .then(ClientCommands.argument("n", IntegerArgumentType.integer(1, CommandKeys.COUNT))
                                .executes(ctx -> {
                                    int n = IntegerArgumentType.getInteger(ctx, "n");
                                    mod.commandKeys().set(n, "");
                                    say(ctx, "Key " + n + " cleared");
                                    return 1;
                                })));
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
                        .executes(ctx -> reply(ctx, mod.playtest().start("")))
                        .then(ClientCommands.argument("area", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    mod.playtest().playtest().script().areas().forEach(a -> builder.suggest(a.id()));
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> reply(ctx, mod.playtest().start(StringArgumentType.getString(ctx, "area"))))))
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
            return reply(ctx, "No playtest running. /sbu playtest start [area]");
        }
        action.run();
        return 1;
    }

    private static int reply(CommandContext<FabricClientCommandSource> ctx, String text) {
        say(ctx, text);
        return 1;
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> waypointCommands(SkyblockUltimateClient mod) {
        return ClientCommands.literal("waypoint")
                .executes(ctx -> listWaypoints(ctx, mod))
                .then(ClientCommands.literal("list").executes(ctx -> listWaypoints(ctx, mod)))
                .then(ClientCommands.literal("add")
                        .then(ClientCommands.argument("name", StringArgumentType.greedyString())
                                .executes(ctx -> addWaypoint(ctx, mod))))
                .then(ClientCommands.literal("remove")
                        .then(ClientCommands.argument("name", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    Optional<String> island = mod.session().context().island();
                                    String name = StringArgumentType.getString(ctx, "name");
                                    boolean removed = island.isPresent()
                                            && mod.services().waypoints().remove(island.get(), name);
                                    say(ctx, removed ? "Removed waypoint " + name : "No waypoint called " + name + " here");
                                    return 1;
                                })));
    }

    private static int addWaypoint(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        Optional<String> island = mod.session().context().island();
        if (island.isEmpty()) {
            say(ctx, "Waypoints are kept per SkyBlock island; join SkyBlock first");
            return 0;
        }
        String name = StringArgumentType.getString(ctx, "name").strip();
        var pos = ctx.getSource().getPlayer().blockPosition();
        try {
            mod.services().waypoints().put(island.get(),
                    new io.github.maltenn.skyblockultimate.api.world.Waypoint(name, pos.getX(), pos.getY(), pos.getZ(),
                            WAYPOINT_COLOR));
        } catch (IllegalArgumentException e) {
            say(ctx, e.getMessage());
            return 0;
        }
        say(ctx, "Waypoint " + name + " set at " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " on " + island.get());
        return 1;
    }

    private static final int WAYPOINT_COLOR = 0xFF7AA2F7;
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
            say(ctx, "No waypoints on this island. Stand somewhere and use /sbu waypoint add <name>");
            return 1;
        }
        say(ctx, "Waypoints on " + island.get() + ":");
        for (var w : list) {
            say(ctx, " " + w.name() + " at " + w.x() + " " + w.y() + " " + w.z());
        }
        return 1;
    }

    private static int listKeys(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        say(ctx, "Command keys (bind them in Options, Controls, Skyblock Ultimate):");
        for (int n = 1; n <= CommandKeys.COUNT; n++) {
            say(ctx, " " + n + " [" + mod.commandKeys().binding(n) + "]: "
                    + mod.commandKeys().command(n).map(c -> "/" + c).orElse("(none, /sbu key set " + n + " <command>)"));
        }
        return 1;
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> ruleCommands(SkyblockUltimateClient mod) {
        return ClientCommands.literal("rule")
                .executes(ctx -> listRules(ctx, mod))
                .then(ClientCommands.literal("list").executes(ctx -> listRules(ctx, mod)))
                .then(ClientCommands.literal("add")
                        .then(ClientCommands.argument("name", StringArgumentType.word())
                                .then(ClientCommands.argument("rule", StringArgumentType.greedyString())
                                        .executes(ctx -> addRule(ctx, mod)))))
                .then(ClientCommands.literal("remove")
                        .then(ClientCommands.argument("name", StringArgumentType.word())
                                .executes(ctx -> {
                                    String name = StringArgumentType.getString(ctx, "name");
                                    say(ctx, mod.services().custom().removeRule(name)
                                            ? "Removed rule " + name : "No rule called " + name);
                                    return 1;
                                })))
                .then(ClientCommands.literal("on")
                        .then(ClientCommands.argument("name", StringArgumentType.word())
                                .executes(ctx -> switchRule(ctx, mod, true))))
                .then(ClientCommands.literal("off")
                        .then(ClientCommands.argument("name", StringArgumentType.word())
                                .executes(ctx -> switchRule(ctx, mod, false))));
    }

    /** Lines are separated by " | ". */
    private static int putWidget(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, String name) {
        CustomContent custom = mod.services().custom();
        try {
            List<Template> lines = Arrays.stream(StringArgumentType.getString(ctx, "text").split(" \\| "))
                    .map(Template::parse).toList();
            Optional<Expression> showIf = custom.widgets().stream().filter(w -> w.id().equals(name)).findFirst()
                    .flatMap(CustomContent.CustomWidget::showIf);
            custom.putWidget(new CustomContent.CustomWidget(name, lines, showIf));
            say(ctx, "Widget " + name + " saved. Move it with /sbu hud; see the value names with /sbu values");
            return 1;
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendError(Component.literal("[SBU] " + e.getMessage()));
            return 0;
        }
    }

    private static int widgetCondition(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        CustomContent custom = mod.services().custom();
        String name = StringArgumentType.getString(ctx, "name");
        String condition = StringArgumentType.getString(ctx, "condition");
        var widget = custom.widgets().stream().filter(w -> w.id().equals(name)).findFirst();
        if (widget.isEmpty()) {
            ctx.getSource().sendError(Component.literal("[SBU] No widget called " + name));
            return 0;
        }
        try {
            Optional<Expression> showIf = condition.equalsIgnoreCase("always") ? Optional.empty()
                    : Optional.of(Expression.parse(condition));
            custom.putWidget(new CustomContent.CustomWidget(name, widget.get().lines(), showIf));
            say(ctx, showIf.isEmpty() ? "Widget " + name + " is always shown"
                    : "Widget " + name + " shows only while: " + condition);
            return 1;
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendError(Component.literal("[SBU] " + e.getMessage()));
            return 0;
        }
    }

    private static int listWidgets(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var widgets = mod.services().custom().widgets();
        if (widgets.isEmpty()) {
            say(ctx, "No custom widgets yet. Example: /sbu widget add Purse: {skyblock.purse:short}");
            return 1;
        }
        for (var widget : widgets) {
            say(ctx, widget.id() + ": " + String.join(" | ", widget.lines().stream().map(Template::source).toList())
                    + widget.showIf().map(e -> " §7(if " + e.source() + ")").orElse(""));
        }
        return 1;
    }

    private static int addRule(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        String name = StringArgumentType.getString(ctx, "name");
        try {
            CustomContent.Rule rule = RuleSpec.parse(name, StringArgumentType.getString(ctx, "rule"));
            mod.services().custom().putRule(rule);
            say(ctx, "Rule saved: " + rule.describe());
            return 1;
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendError(Component.literal("[SBU] " + e.getMessage()));
            return 0;
        }
    }

    private static int listRules(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var rules = mod.services().custom().rules();
        if (rules.isEmpty()) {
            say(ctx, "No rules yet. Example: /sbu rule add drop chat \"RARE DROP\" do title \"{message}\" sound bell");
            return 1;
        }
        rules.forEach(rule -> say(ctx, rule.describe()));
        return 1;
    }

    private static int switchRule(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod, boolean on) {
        String name = StringArgumentType.getString(ctx, "name");
        say(ctx, mod.services().custom().setRuleEnabled(name, on)
                ? "Rule " + name + (on ? " on" : " off") : "No rule called " + name);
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
            say(ctx, "{" + id.value() + "} = " + value);
            shown++;
        }
        if (shown == 0) {
            say(ctx, "No values" + (filter.isEmpty() ? "" : " containing '" + filter + "'") + " right now");
        }
        return 1;
    }

    private static int resetTracker(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        String name = StringArgumentType.getString(ctx, "tracker");
        try {
            mod.services().trackers().tracker(Id.of(name)).resetSession();
            say(ctx, "Tracker " + name + ": session reset");
            return 1;
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendError(Component.literal("[SBU] Tracker names are like coins or skills"));
            return 0;
        }
    }

    private static int status(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var session = mod.session();
        say(ctx, "Context: " + session.context());
        say(ctx, "Mod API location: " + session.location().map(Facts.Location::toString).orElse("none yet"));
        say(ctx, "Sidebar: " + session.scoreboard().title().plain() + " (" + session.scoreboard().lines().size()
                + " lines)");
        say(ctx, "Tab list: " + session.tabList().entries().size() + " entries");
        say(ctx, "Menu: " + session.menu().map(menu -> menu.title().plain()).orElse("none")
                + session.menuContents().map(c -> " (" + c.items().size() + " items)").orElse(""));
        say(ctx, "Action bar: " + session.actionBar().plain());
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
        mod.prices().status().forEach(line -> say(ctx, "Prices: " + line));
        say(ctx, io.github.maltenn.skyblockultimate.platform.item.ItemHooks.backgroundStatus());
        say(ctx, "Item protection hook: " + (io.github.maltenn.skyblockultimate.platform.item.ItemGuardHook.applied()
                ? "applied" : "missing, protection is off"));
        say(ctx, "Slot lock key: " + (mod.slotKeyAvailable() ? "registered" : "missing")
                + "; hotbar marks: " + io.github.maltenn.skyblockultimate.platform.item.ItemHooks.markStatus());
        say(ctx, "Item use guard: " + (io.github.maltenn.skyblockultimate.platform.item.ItemGuardHook.useHookApplied()
                ? "registered" : "missing, use guard is off"));
        say(ctx, io.github.maltenn.skyblockultimate.platform.render.NameTagTextHook.status());
        say(ctx, "Block change hook: " + (WorldSignals.blockHookApplied() ? "applied" : "missing"));
        say(ctx, "Render limits: entity hook " + (io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook
                .entityHookApplied() ? "applied" : "missing") + ", particle hook "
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
        say(ctx, "Recording: " + (mod.recorder().isRecording() ? mod.recorder().file() : "off"));
        say(ctx, "Playtest: " + (mod.playtest().running() ? mod.playtest().logFile() : "off")
                + ", microphone " + (mod.playtest().mic().isOn() ? "recording to " + mod.playtest().mic().file()
                : mod.playtest().micWanted() ? "on for the next playtest" : "off"));
        say(ctx, "Recording guide: " + mod.guide().guide().remaining().size() + " of "
                + mod.guide().guide().total() + " still to capture");
        return 1;
    }

    private static int listNotices(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var board = mod.notices().board();
        if (board.current().isEmpty()) {
            say(ctx, "No notices from the data repository");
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
            ctx.getSource().sendError(Component.literal("Could not start recording: " + e.getMessage()));
            return 0;
        }
    }

    private static int stopRecording(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        long count = mod.recorder().stop();
        say(ctx, "Recording stopped, " + count + " facts written to " + mod.recorder().file());
        return 1;
    }

    private static int toggleGuide(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        boolean on = mod.guide().toggle();
        say(ctx, "Recording guide " + (on ? "shown" : "hidden (it still shows while recording)")
                + ". Start recording with /sbu record start; items tick off as you visit them.");
        return 1;
    }

    private static int listGuide(CommandContext<FabricClientCommandSource> ctx, SkyblockUltimateClient mod) {
        var guide = mod.guide().guide();
        var remaining = guide.remaining();
        say(ctx, "Still to capture: " + remaining.size() + " of " + guide.total());
        for (var item : remaining) {
            say(ctx, " - " + item.area() + ": " + item.hint() + (item.optional() ? " (if you can)" : ""));
        }
        return 1;
    }

    private static void say(CommandContext<FabricClientCommandSource> ctx, String text) {
        ctx.getSource().sendFeedback(Component.literal("[SBU] " + text));
    }
}
