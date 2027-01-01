# Choosing sounds from real recordings

How the options on Marc's listening page of 2027-01-01 were made. Nothing here runs in the mod or the build.

1. `picks/<moment>.json`: 15 options each, with the exact cut of each recording (26 moments, 390 options).
2. `picked.tsv`: title, author, origin and licence evidence of all 561 recordings used. All are listed as CC0. **Open the origin page of every sound
   that goes into the mod once more first**: a few rest on a mirror's word only.
3. `brief.md` is what was asked for, `curate.md` the rules for choosing.
4. Scripts (Python with numpy, scipy, soundfile, librosa, pyloudnorm, sherpa-onnx, and ffmpeg). Working folder: `SND`, with `raw/` (recordings and `index.tsv`),
   `picks/`, `final/`, `page/audio/`, `models/`. `scan.py` measures a pool, `find.py` searches it, `map.py` shows where the hits are, `render.py <moment>`
   cuts, levels and checks, `similar.py` finds options that are too alike, `build.py` makes the page's data.
5. The recordings themselves (86 MB) and the page are in the project's shared folder under `sounds/`, not in the repository.
