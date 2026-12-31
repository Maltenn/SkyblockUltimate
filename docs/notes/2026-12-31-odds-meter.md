- **Slayer drop chances (2026-12-31):** the [recipe book and collection log](../drop-chances.md) ask
  `DropOdds.meter` for a confirmed selection from Tier III on. `RngMeter` in api reads the tracker for
  Slayer and Dyes. `combat.slayer` publishes each confirmed meter until a selection or profile change
  or deactivation. A saved target alone may be stale. Only the last measured boss sets the
  estimate of bosses to full. A full meter pays on the next eligible boss. Never add the meter bonus to Magic Find.
