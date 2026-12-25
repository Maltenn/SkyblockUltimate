package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.NucleusPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.TreeGiftPatterns;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import java.math.BigDecimal;
import java.math.MathContext;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import static io.github.maltenn.skyblockultimate.api.skyblock.PayoutPatterns.*;

/** Only the current contiguous candidate. Until compact succeeds all rows are ordinary chat. */
final class PayoutFold {
    private final Settings settings;
    private final InstantSource clock;
    private final Consumer<String> count;
    private final BooleanSupplier levels;
    private RewardMessages messages;
    private Chest chest;
    private Experiment experiment;
    private RabbitFold rabbits;
    private long deadline;
    private long generation;

    PayoutFold(Settings settings, InstantSource clock, Consumer<String> count, BooleanSupplier levels) {
        this.settings = settings;
        this.clock = clock;
        this.count = count;
        this.levels = levels;
    }

    void clear() {
        messages = null;
        chest = null;
        experiment = null;
        rabbits = null;
        generation++;
    }

    Decision accept(String line) {
        generation++;
        if (messages == null && chest == null && experiment == null && rabbits == null && line.indexOf('▬') < 0
                && !line.contains("FARMING CONTEST") && !line.contains("You placed the ")
                && !line.startsWith("[NPC] Professor Robot:")
                && !line.startsWith("HOPPITY'S HUNT ") && !line.startsWith("You bought ")
                && !line.contains("You claimed the ")) return Decision.KEEP;
        long now = clock.millis();
        if (now > deadline) clear();
        if (messages != null) {
            var candidate = messages;
            if (candidate.rows.size() < Decision.MAX_HOVER_LINES) {
                boolean edge = border(line);
                if (edge || candidate.read(line)) {
                    String summary = candidate.summary(edge);
                    if (summary != null) {
                        clear();
                        if (edge) candidate.rows.add(line);
                        return Decision.compact(candidate.rows, summary, () -> count.accept(candidate.kind));
                    }
                    if (!edge) return Decision.KEEP;
                }
            }
            clear();
        }
        if (chest != null) {
            if (chest.title == null && !line.isBlank() && chest.lines.size() < Decision.MAX_HOVER_LINES
                    && startMessage(line, chest.lines)) {
                chest = null;
                return Decision.KEEP;
            }
            if (chest.lines.size() < Decision.MAX_HOVER_LINES && chest.read(line)) return Decision.KEEP;
            var previous = chest;
            clear();
            if (previous.lines.size() < Decision.MAX_HOVER_LINES && border(line) && previous.hasLoot()) {
                previous.lines.add(line);
                return Decision.compact(previous.lines, previous.summary(), () -> count.accept("chest"));
            }
        }
        if (experiment != null) {
            var previous = experiment;
            clear();
            if (previous.add(line)) {
                String summary = previous.summary();
                long token = generation;
                return Decision.compact(List.of(previous.row, line), summary, () -> {
                    if (token != generation) return;
                    count.accept("experiment");
                    previous.row = summary;
                    if (previous.size < Decision.MAX_HOVER_LINES) experiment = previous;
                });
            }
        }
        if (rabbits != null) {
            var previous = rabbits;
            clear();
            if (previous.read(line)) {
                if (!previous.complete()) {
                    rabbits = previous;
                    return Decision.KEEP;
                }
                String summary = previous.summary();
                long token = generation;
                return Decision.compact(previous.lines(), summary, () -> {
                    if (token != generation) return;
                    count.accept("rabbit");
                    rabbits = previous.next(summary);
                    deadline = now + 2000;
                });
            }
        }
        if (line.startsWith("[NPC] Professor Robot:") && settings.get(ChatCompact.NUCLEUS)) {
            var robot = NucleusPatterns.PROFESSOR.compiled().matcher(line);
            if (!robot.matches()) return Decision.KEEP;
            String summary;
            if (robot.end("task") == line.length()) {
                String left = robot.group("left");
                summary = robot.group("part") + " handed in · " + (left.equals("one") ? "1" : left) + " left";
            } else if (robot.end("wait") == line.length() || robot.end("ending") == line.length()) {
                summary = "All components handed in";
            } else return Decision.KEEP;
            count.accept("nucleus");
            return Decision.styled(List.of(new Span(summary, 0xFFFFFF, false)), line);
        }
        if (startMessage(line, List.of())) {
            deadline = now + 3000;
        } else if (border(line) && (settings.get(ChatCompact.CHESTS) || settings.get(ChatCompact.CONTEST)
                || settings.get(ChatCompact.NUCLEUS) || levels.getAsBoolean())) {
            chest = new Chest(line);
            deadline = now + 3000;
        } else if (line.contains("You claimed the ") && settings.get(ChatCompact.EXPERIMENTS)) {
            var claim = CLAIMED.compiled().matcher(line);
            if (claim.matches()) {
                experiment = new Experiment(line, claim.group("task"));
                deadline = now + 3000;
            }
        } else if ((line.startsWith("HOPPITY'S HUNT ") || line.startsWith("You bought "))
                && settings.get(ChatCompact.RABBITS)) {
            var start = new RabbitFold();
            if (start.read(line)) {
                rabbits = start;
                deadline = now + 2000;
            }
        }
        return Decision.KEEP;
    }

    private boolean startMessage(String line, List<String> prefix) {
        if (line.contains("FARMING CONTEST") && settings.get(ChatCompact.CONTEST)
                && CLAIM_OPEN.compiled().matcher(line).matches()) {
            messages = new RewardMessages.Contest(prefix, line);
        } else if (line.contains(" LEVEL UP ")) {
            if (!prefix.isEmpty() && levels.getAsBoolean()) messages = LevelUp.start(prefix, line);
        } else if (settings.get(ChatCompact.NUCLEUS)) {
            messages = RewardMessages.nucleus(prefix, line);
        }
        return messages != null;
    }

    private static boolean border(String line) {
        return line.indexOf('▬') >= 0 && TreeGiftPatterns.BORDER.compiled().matcher(line).matches();
    }

    static String amount(BigDecimal value) {
        // Round first: 999,999 is 1M, not 1000k.
        var rounded = value.round(new MathContext(3));
        int unit = Math.clamp((rounded.precision() - rounded.scale() - 1) / 3, 0, 3);
        return rounded.movePointLeft(3 * unit).stripTrailingZeros().toPlainString()
                + List.of("", "k", "M", "B").get(unit);
    }

    private final class Chest {
        final List<String> lines = new ArrayList<>();
        final List<String> named = new ArrayList<>();
        String title;
        boolean heading;
        int common;

        Chest(String border) {
            lines.add(border);
        }

        boolean hasLoot() {
            return common > 0 || !named.isEmpty();
        }

        boolean read(String line) {
            if (!line.isBlank()) {
                if (title == null) {
                    if (!settings.get(ChatCompact.CHESTS)) return false;
                    if (OPENED.compiled().matcher(line).matches()) title = "Chest";
                    else if (LOOT.compiled().matcher(line).matches()) title = "Loot chest";
                    else return false;
                } else if (CLAIM_REWARDS.compiled().matcher(line).matches()) {
                    if (heading || hasLoot()) return false;
                    heading = true;
                } else {
                    if (!line.startsWith("    ")) return false;
                    var reward = REWARD.compiled().matcher(line);
                    if (!reward.matches()) return false;
                    String item = reward.group("item");
                    String quantity = reward.group("amount");
                    if (common(item)) common++;
                    else {
                        if ((item.startsWith("Fine ") || item.startsWith("Flawless ")) && item.endsWith(" Gemstone")) {
                            item = item.substring(0, item.length() - " Gemstone".length());
                        }
                        named.add((quantity == null || quantity.equals("1") ? "" : quantity + " ") + item);
                    }
                }
            }
            lines.add(line);
            return true;
        }

        private boolean common(String item) {
            return switch (item) {
                case "Goblin Egg", "Ascension Rope", "Wishing Compass", "Oil Barrel", "Sludge Juice", "Yoggie" -> true;
                default -> item.endsWith(" Essence") || item.endsWith(" Gemstone")
                        && (item.startsWith("Rough ") || item.startsWith("Flawed "));
            };
        }

        String summary() {
            if (named.isEmpty()) return title + " · " + common + (common == 1 ? " item" : " items");
            if (common > 0) named.add(common + " more");
            return title + " · " + String.join(" · ", named);
        }
    }

    private static final class Experiment {
        String row;
        final String task;
        int size = 1;
        BigDecimal xp = BigDecimal.ZERO;
        final List<String> priority = new ArrayList<>();
        final List<String> items = new ArrayList<>();

        Experiment(String row, String task) {
            this.row = row;
            this.task = task;
        }

        boolean add(String line) {
            var drop = DROP.compiled().matcher(line);
            // Rewards are indented, only a pet is not. "+70 Event EXP" right after a claim is other news.
            if (!drop.matches() || !line.startsWith(" ") && !line.contains("[Lvl ")) return false;
            String item = drop.group("reward");
            var exp = ENCHANTING_XP.compiled().matcher(item);
            if (exp.matches()) {
                int power = switch (exp.group("unit")) {
                    case "k" -> 3;
                    case "M" -> 6;
                    case "B" -> 9;
                    default -> 0;
                };
                xp = xp.add(new BigDecimal(exp.group("amount").replace(",", "")).movePointRight(power));
            } else {
                String suffix = item.substring(item.lastIndexOf(' ') + 1);
                if (line.contains("[Lvl ") || suffix.chars().allMatch(c -> "IVXLCDM".indexOf(c) >= 0)) priority.add(item);
                else items.add(item);
            }
            size++;
            return true;
        }

        String summary() {
            var parts = new ArrayList<>(priority);
            parts.addAll(items);
            if (parts.size() > 4) {
                int more = parts.size() - 4;
                parts.subList(4, parts.size()).clear();
                parts.add(more + " more");
            }
            if (xp.signum() > 0) parts.add(amount(xp) + " XP");
            parts.addFirst(task);
            return String.join(" · ", parts);
        }
    }
}
