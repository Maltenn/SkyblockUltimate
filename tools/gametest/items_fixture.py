#!/usr/bin/env python3
"""Rebuilds platform/src/gametest/resources/downloads/items.json.gz, the item list the client game test reads instead of
Hypixel's live one (docs/testing.md). Give it a download of https://api.hypixel.net/v2/resources/skyblock/items:

    python3 tools/gametest/items_fixture.py items.json

Skins keep only their picture's address: names of players, times and signatures are left out."""
import base64
import gzip
import json
import pathlib
import re
import sys

OUT = pathlib.Path(__file__).resolve().parents[2] / 'platform/src/gametest/resources/downloads/items.json.gz'
# Nothing in the mod reads these.
UNREAD = ('item_specific', 'description', 'components', 'experience', 'generator', 'generator_tier')


def skin(value):
    url = re.search(r'"url"\s*:\s*"([^"]+)"', base64.b64decode(value + '===').decode('utf-8', 'replace'))
    if not url:
        return None
    small = json.dumps({'textures': {'SKIN': {'url': url[1]}}}, separators=(',', ':'))
    return {'value': base64.b64encode(small.encode()).decode()}


def main():
    source = json.loads(pathlib.Path(sys.argv[1]).read_text('utf-8'))
    items = []
    for item in source['items']:
        kept = {key: value for key, value in item.items() if key not in UNREAD}
        if isinstance(kept.get('skin'), dict) and kept['skin'].get('value'):
            kept['skin'] = skin(kept['skin']['value'])
            if kept['skin'] is None:
                del kept['skin']
        items.append(kept)
    text = json.dumps({'success': True, 'lastUpdated': source['lastUpdated'], 'items': items}, separators=(',', ':'))
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_bytes(gzip.compress(text.encode(), 9, mtime=0))
    print(f'{len(items)} items, {OUT.stat().st_size // 1024} KB')


if __name__ == '__main__':
    main()
