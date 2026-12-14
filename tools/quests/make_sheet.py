"""Builds docs/progression/quest-template.xlsx: the quest sheet with drop-down lists, for Lucas.

    python tools/quests/make_sheet.py      (from the repository root)

It reads the example rows from docs/progression/quest-template.csv and the goal list from
tools/quests/goals.mjs (through node), so the spreadsheet always matches the converter.
Needs openpyxl (pip install openpyxl). Upload the .xlsx to Google Drive to get a shared Google
Sheet; the drop-downs survive the upload.
"""
import csv
import json
import subprocess
from pathlib import Path

from openpyxl import Workbook
from openpyxl.comments import Comment
from openpyxl.styles import Alignment, Font, PatternFill
from openpyxl.worksheet.datavalidation import DataValidation

ROOT = Path(__file__).resolve().parents[2]
GOALS = json.loads(subprocess.check_output(
    ['node', '--input-type=module', '-e',
     'const {GOALS}=await import("./tools/quests/goals.mjs");'
     'console.log(JSON.stringify(Object.entries(GOALS).map(([id,g])=>[id,'
     'g.target?g.target.kind+(g.target.optional?" (optional)":""):"",'
     'g.amount?g.amount.what+(g.amount.default!==undefined?" (default "+g.amount.default+")":""):"",'
     'g.proof,g.source])))'], cwd=ROOT, text=True))

HELP = {
    'id': 'Short name, unique in the chain, never change it once players have it (progress is stored by id). Empty: made from the title.',
    'kind': 'quest (default) or achievement',
    'chain': 'Name of the quest chain. Achievements may leave it empty.',
    'step': 'Order inside the chain: 1, 2, 3... Each step needs the one before it.',
    'title': 'Short title shown in the menu (up to 80 characters).',
    'text': 'One or two sentences: what to do.',
    'goal': 'What finishes the quest: pick from the list (see the Goals tab).',
    'target': 'What the goal is about: a skill, an item id, a slayer, a floor, an island... (Goals tab).',
    'amount': 'How many / which level or tier. 100k, 1,000,000 and III work.',
    'requires': 'Extra quests needed first, by id, comma separated. Another chain: chain_id.quest_id',
    'where': 'Island, optionally / area. Example: Hub / Farm',
    'hint': 'Optional tip shown under the quest.',
    'guide': 'Optional link: community wiki or YouTube only.',
    'skin_type': 'Picture in the quest menu: npc, boss, mob, item, player or none.',
    'skin': 'Who or what: NPC or boss name as in game, a mob (zombie), or an item id.',
    'skip_on': 'Hide on these profile modes: ironman, stranded, bingo (comma separated).',
    'notes': 'For us; not shown in game.',
}

wb = Workbook()
ws = wb.active
ws.title = 'Quests'
with open(ROOT / 'docs/progression/quest-template.csv', newline='', encoding='utf-8') as f:
    rows = list(csv.reader(f))
header = rows[0]
bold = Font(bold=True, color='FFFFFF')
fill = PatternFill('solid', fgColor='2F5597')
for r in rows:
    ws.append([int(c) if c.isdigit() else c for c in r])
for i, name in enumerate(header, start=1):
    cell = ws.cell(row=1, column=i)
    cell.font, cell.fill = bold, fill
    cell.comment = Comment(HELP[name], 'Skyblock Ultimate')
    width = {'text': 50, 'title': 26, 'hint': 36, 'notes': 40, 'chain': 22, 'skin': 26, 'requires': 30}.get(name, 14)
    ws.column_dimensions[cell.column_letter].width = width
ws.freeze_panes = 'A2'


def col(name):
    return ws.cell(row=1, column=header.index(name) + 1).column_letter


def dropdown(name, values):
    dv = DataValidation(type='list', formula1='"' + ','.join(values) + '"', allow_blank=True)
    dv.error = 'Pick a value from the list'
    ws.add_data_validation(dv)
    dv.add(f'{col(name)}2:{col(name)}2000')


dropdown('kind', ['quest', 'achievement'])
dropdown('skin_type', ['npc', 'boss', 'mob', 'item', 'player', 'none'])
goals_dv = DataValidation(type='list', formula1=f"=Goals!$A$2:$A${len(GOALS) + 1}", allow_blank=True)
goals_dv.error = 'Pick a goal type from the Goals tab'
ws.add_data_validation(goals_dv)
goals_dv.add(f'{col("goal")}2:{col("goal")}2000')

g = wb.create_sheet('Goals')
g.append(['goal', 'target is', 'amount is', 'proof', 'how the mod knows'])
for row in GOALS:
    g.append(row)
for cell in g[1]:
    cell.font, cell.fill = bold, fill
for letter, width in zip('ABCDE', (20, 22, 28, 8, 90)):
    g.column_dimensions[letter].width = width

h = wb.create_sheet('Help')
h.column_dimensions['A'].width = 14
h.column_dimensions['B'].width = 110
h.append(['Skyblock Ultimate quest sheet', 'Full guide: docs/progression/quest-sheet.md in the repository.'])
h.append(['proof', 'state = the game shows it, past progress counts; live = counted from install on; self = the player ticks it, never counts for cosmetics.'])
h.append(['examples', 'The example rows only show the format. Replace them with your own quests.'])
h.append([])
for name in header:
    h.append([name, HELP[name]])
for row in h.iter_rows():
    for cell in row:
        cell.alignment = Alignment(wrap_text=True, vertical='top')
h['A1'].font = Font(bold=True, size=14)

out = ROOT / 'docs/progression/quest-template.xlsx'
wb.save(out)
print(f'wrote {out}')
