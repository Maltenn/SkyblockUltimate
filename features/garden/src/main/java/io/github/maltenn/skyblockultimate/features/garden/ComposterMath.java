package io.github.maltenn.skyblockultimate.features.garden;

/** Resource consumption is per cycle. Multi Drop increases yield, never consumption. */
record ComposterMath(int speed, int multiDrop, int fuelCap, int matterCap, int costReduction) {
    double seconds() {
        return 600 / (1 + 0.2 * speed);
    }

    int matter() {
        return 4000 - 40 * costReduction;
    }

    int fuel() {
        return 2000 - 20 * costReduction;
    }

    int maxMatter() {
        return 40000 + 30000 * matterCap;
    }

    int maxFuel() {
        return 100000 + 30000 * fuelCap;
    }

    double yieldPerCycle() {
        return 1 + 0.03 * multiDrop;
    }

    double perHour() {
        return 3600 / seconds() * yieldPerCycle();
    }

    record Run(long seconds, String limit) {}

    Run remaining(long organic, long energy, long currentSeconds) {
        long byMatter = organic / matter();
        long byFuel = energy / fuel();
        long cycles = Math.min(byMatter, byFuel);
        // The current cycle is included in the stock. Ignore timers longer than one cycle.
        double first = currentSeconds < 0 ? seconds() : Math.min(seconds(), currentSeconds);
        return new Run(cycles == 0 ? 0 : Math.round((cycles - 1) * seconds() + first),
                byMatter <= byFuel ? "matter" : "fuel");
    }
}
