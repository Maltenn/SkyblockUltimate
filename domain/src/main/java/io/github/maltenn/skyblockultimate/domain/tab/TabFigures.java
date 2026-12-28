package io.github.maltenn.skyblockultimate.domain.tab;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The few numbers of the tab list worth reading from afar, for its "Three numbers" design: what waits at
 * this place first (visitors, pests), then the skill that moved last, then what the place, the profile and
 * the pet still have. A zero is no news and is left out. Pure; the lines are the ones {@link TabSheet} sorted.
 */
public final class TabFigures {
    /** A number short enough to stand large: {@code 5}, {@code 3,416}, {@code 24.6M}, {@code 82%}. */
    private static final Pattern NUMBER = Pattern.compile("\\d[\\d,.]{0,6}[kKMB%]?");
    private static final Pattern ZERO = Pattern.compile("[0.,]+[kKMB%]?");
    private static final Pattern LABELLED = Pattern.compile("\\s*([^:]{1,24}):\\s*(\\S+)\\s*");
    private static final Pattern SKILL = Pattern.compile("\\s*(\\D+?)\\s+(\\d{1,3})(?::.*)?\\s*");
    private static final int LONGEST = 7;
    private static final int LABEL = 14;

    /**
     * @param group the group it comes from, or -1 for the top line
     * @param slot the line it comes from and stands for, or -1 when that line still says more
     */
    public record Figure(String value, String label, int group, int slot) {
    }

    private TabFigures() {
    }

    /** Up to {@code most} numbers, the most useful first. */
    public static List<Figure> pick(TabSheet.Plan plan, List<String> lines, int most) {
        List<Figure> here = new ArrayList<>();
        List<Figure> rows = new ArrayList<>();
        List<Figure> skills = new ArrayList<>();
        for (int g = 0; g < plan.groups().size(); g++) {
            TabSheet.Group group = plan.groups().get(g);
            if (group.part() == TabSheet.Part.HERE) {
                if (large(group.value())) {
                    here.add(new Figure(group.value(), group.title(), g, -1));
                    continue;
                }
                boolean first = true;
                for (int slot : group.slots()) {
                    Matcher line = LABELLED.matcher(lines.get(slot));
                    if (line.matches() && large(line.group(2))) {
                        String label = line.group(1).strip();
                        String whole = group.title() + " " + label.toLowerCase(java.util.Locale.ROOT);
                        boolean named = !group.title().equals(TabSheet.HERE) && whole.length() <= LABEL;
                        // One number per section stands with the headings; the rest of a section comes after the skills.
                        (first && !group.title().equals(TabSheet.HERE) ? here : rows)
                                .add(new Figure(line.group(2), named ? whole : label, g, slot));
                        first = false;
                    }
                }
            } else if (group.title().equals("Skills")) {
                for (int slot : group.slots()) {
                    Matcher skill = SKILL.matcher(lines.get(slot));
                    if (skill.matches() && large(skill.group(2))) {
                        skills.add(new Figure(skill.group(2), skill.group(1), g, -1));
                    }
                }
            }
        }
        List<Figure> out = new ArrayList<>();
        int before = skills.isEmpty() ? most : most - 1;
        take(out, here, before);
        take(out, skills, out.size() + 1);
        take(out, here, most);
        take(out, rows, most);
        take(out, top(plan), most);
        take(out, skills, most);
        return List.copyOf(out.subList(0, Math.min(most, out.size())));
    }

    /** The profile's level and bank, and the pet's level. */
    private static List<Figure> top(TabSheet.Plan plan) {
        List<Figure> out = new ArrayList<>();
        for (int i = 1; i < plan.strip().size(); i++) {
            for (String part : plan.strip().get(i).detail().split(", ")) {
                if (part.startsWith("Level ") && large(part.substring(6))) {
                    out.add(new Figure(part.substring(6), i == 1 ? "SkyBlock level" : plan.strip().get(i).title(), -1, -1));
                } else if (part.startsWith("bank ") && large(part.substring(5))) {
                    out.add(new Figure(part.substring(5), "Bank", -1, -1));
                }
            }
        }
        return out;
    }

    private static void take(List<Figure> out, List<Figure> from, int most) {
        for (Figure figure : from) {
            if (out.size() >= most) {
                return;
            }
            if (!out.contains(figure)) {
                out.add(figure);
            }
        }
    }

    private static boolean large(String value) {
        return value.length() <= LONGEST && NUMBER.matcher(value).matches() && !ZERO.matcher(value).matches();
    }
}
