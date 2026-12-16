# Active pet in the Everyday HUD

Enable the Pet widget in SkyBlock's tab settings for regular XP updates. Open `/pets` on the
page containing your active pet to fill in the held item. The card shows name, level, rarity,
progress, XP/h and time to the next level. Hold Left Alt for the item. Pin the card in
`/sbu hud` to keep it visible between changes.

## Widgets and rules

```
/sbu widget add {pet.name} {pet.level} | {pet.xp_percent}% | {pet.xp_per_hour:short} XP/h
/sbu rule add cap trigger pet.max_level do sound ping
```

The other values are `pet.item` (display name, empty for no item), `pet.rarity`, `pet.max` and
`pet.next_level_seconds`. Unknown fields stay absent. Percent runs from 0 to 100.
The first sighting, switches and dismissals fire `pet.changed` with the previous and current
names in `previous` and `name`. Dismissal gives an empty name. A level increase on the same
pet fires `pet.level_up` with `name`, `previous` and `level`. Reaching the cap also fires
`pet.max_level` and prints one local warning. Restoring or equipping a maxed pet stays quiet.

## Where the numbers come from

The newest changed Pet widget, summon, Autopet or despawn message, or active Pets menu slot
wins. Partial readings keep details for the same name. A different name clears the old
fields. Missing widgets and pages without the active slot provide no update. The captured
text cannot reliably tell two pets with the same name apart.

`config/skyblockultimate/pets.json` stores the last snapshot per profile UUID, using the
profile name when the UUID is unavailable. Names can coincide across accounts. No reading
is saved without a profile. Rates start fresh after restoring, switching, losing XP or a
gap over three minutes. Two live XP samples are needed. The rate uses elapsed real time
and gains across level boundaries. ETA divides the remaining XP by that rate.

The server fraction takes precedence. For percent-only readings and skipped levels,
`features/everyday/src/main/resources/skyblockultimate/pet-xp.txt` holds the XP costs
from the [community pet data](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/blob/master/constants/pets.json).
The first entry is common level 1 to 2. Rarity offsets are 0, 6, 11, 16 and 20 for
legendary and above. Bingo uses 0. Golden, Jade and Rose Dragons repeat the final
cost up to 200. Other pets cap at 100. Rounded tab numbers can affect estimates.

The December 14 menu replay covers a maxed Ghoul on tab and in the Pets menu. Keep the
[reader keys](game-state.md) unverified pending a recording with XP gains, a level crossing,
an equipped item, Autopet, summon and despawn.
