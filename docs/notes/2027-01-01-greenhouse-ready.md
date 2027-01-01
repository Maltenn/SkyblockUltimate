# A ready Greenhouse layout for every mutation (#1780, 2027-01-01)

- `/sbu greenhouse show <mutation>` ([how](../garden.md#greenhouse-layouts-gardengreenhouse_layout)). The layouts are ours, built by
  `tools/garden/build_layouts.py` from `mutations.csv`: when a recipe changes there, build that mutation again
  (`build_layouts.py 40 SOGGYBUD`) and replace its line. `GreenhouseReadyTest` fails until it fits.
- Never copy a layout from SkyMutations, SkyLayouts or a video: they state no licence.
- Whether a crop is right is `GreenhousePlan.same`, not `GreenhouseCrop.same`: Veilshroom needs a red and a brown mushroom.
- Not tried live: a Greenhouse with crops was never recorded.
