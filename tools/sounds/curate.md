# How to choose (curators)

Read BRIEF.md, research/critic.md (all of it: the checklist, the 18 characters, rewards without a tune), and the "Ideas per moment" parts for your
moments in research/games.md and research/outside.md. Then search the pool, cut, render, judge by measurement, and replace what fails.

Tools (run with python3 from /home/user/snd):
- `tools/find.py 'regex' [--not ..] [--len a b] [--hits a b] [--maxpitch .4] [--maxnoise -30] [--per 2] [--n 40]` searches titles/tags (12,265 files)
- `tools/map.py "<path>" [t0 t1]` shows level over time and the hits, to choose where to cut
- `tools/render.py <moment> [n]` cuts all options (or option n), prints measurements, what a listening model hears, and problems
- `tools/used.py` prints files used by more than one moment

Write picks/<moment>.json: a list of EXACTLY 15 options, your recommended 3 first, each:
{"title":"2 to 4 plain words, what it is, e.g. Buckle closes","what":"one short plain sentence: which object does what","character":"one of the 18 names from
critic.md (or a reserve)","bold":false,"why":"short: why it suits the moment, from measurement or meaning","clips":{"main":[PART,...]}}
PART = {"path":"<path under raw/, as in find.py>","t0":0.12,"t1":0.30,"at":0.0,"gain_db":0,"rate":1.0,"fade_in":0.001,"fade_out":0.03,"highpass":45,"lowpass":16000}
Only path is required. Roles in clips: normally "main". switch: "on","off". menu: "open","close". item: "up","down". typing: "k1".."k5","space","delete","enter".
trail: "k1".."k5". level_up: "low" (early level) and "high" (level 50, same object, more of it).

Rules
- 15 truly different options: different object AND different gesture; at least 10 different characters; never two options from one origin_url.
  Mark 3 rule-breakers with "bold": true: surprising ideas we would normally not dare, still pleasant.
- Found sounds stay found: cut, fade, small speed change (rate 0.8 to 1.25), filter, or place real cuts one after another. At most 3 parts, all plausibly one
  event. No layering of a note or sparkle on top of a hit. No pitch shifting to make a tune.
- Cut tight: start at the hit (start 2 to 5 ms before), no dead air before it, no leftover second take, no voice, no background hiss. Prefer files with noise
  below -35 and real recordings; avoid sources that look synthetic or game-made (80-cc0-rpg-sfx, 100-cc0-sfx*, retro, sci-fi, magic, ui).
- Fix or replace every option with a problem flag, or where the listening model hears something that contradicts the title (music, speech, bell, gunshot, toilet...)
  with real weight. The model is poor on very short clips: below 0.15 only take it as a hint. PITCHED is acceptable only if it is a by-product and short.
- Typing and trail need 5 different takes of the same object, equal in character and loudness. Pairs must be the two halves of one real action and measurably different.
- Do not use a file another moment already uses (check tools/used.py at the end). Title and "what" must be true according to the source's own title; no guesses.
- Nobody hears anything here, so never write that it sounds nice. Keep wording plain: Marc reads the titles.
Finish with a self-check over all options (flags, duplicates, 15 each). Reply with at most 12 lines: what is done, which options you are least sure of, what the pool lacked.
