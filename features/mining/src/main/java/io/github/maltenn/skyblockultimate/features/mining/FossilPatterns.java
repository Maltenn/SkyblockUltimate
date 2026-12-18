package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class FossilPatterns {
    /** Source: SkyHanni FossilExcavatorApi.kt (mining.fossil.excavator.chat.start); OBSERVED */
    static final TextPattern DONE = TextPattern.anchored("chat.mining.fossil_done", "EXCAVATION COMPLETE",
            "\\s*EXCAVATION COMPLETE\\s*", "  EXCAVATION COMPLETE", "  EXCAVATION COMPLETE ");

    /** Source: SkyHanni FossilExcavatorApi.kt (chat.empty); OBSERVED. Curly apostrophe added here. */
    static final TextPattern EMPTY = TextPattern.anchored("chat.mining.fossil_empty", "Maybe next time!",
            "You didn['’]t find anything\\. Maybe next time!", "You didn't find anything. Maybe next time!");

    /** Source: SkyHanni FossilExcavatorApi.kt (inventory); OBSERVED */
    static final TextPattern MENU = TextPattern.anchored("menu.mining.fossil_excavator", "Fossil Excavator",
            "Fossil Excavator", "Fossil Excavator");

    /** Source: SkyHanni FossilExcavatorApi.kt (clean name); OBSERVED */
    static final TextPattern START = TextPattern.anchored("menu.mining.fossil_start", "Start Excavator",
            "Start Excavator", "Start Excavator");

    /** Source: SkyHanni FossilSolverDisplay.kt and Skyblocker FossilSolver.java (CHARGES_PATTERN); OBSERVED */
    static final TextPattern CHARGES = TextPattern.anchored("menu.mining.fossil_charges", "Chisel Charges Remaining",
            "Chisel Charges Remaining: (?<charges>\\d{1,3})", "Chisel Charges Remaining: 3",
            "Chisel Charges Remaining: 18", "Chisel Charges Remaining: 5");

    /** Source: SkyHanni FossilSolverDisplay.kt and Skyblocker FossilSolver.java (PERCENTAGE_PATTERN); OBSERVED.
     * The 100.0% boundary example is ours. */
    static final TextPattern PROGRESS = TextPattern.anchored("menu.mining.fossil_progress", "Fossil Excavation Progress",
            "Fossil Excavation Progress: (?<percent>\\d{1,3}(?:\\.\\d+)?)%",
            "Fossil Excavation Progress: 8.3%", "Fossil Excavation Progress: 100.0%");

    static final List<TextPattern> ALL = List.of(DONE, EMPTY, MENU, START, CHARGES, PROGRESS);
}
