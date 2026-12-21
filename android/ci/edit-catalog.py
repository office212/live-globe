"""Acceptance helper: makes the one edit the both-sides test looks for, in a copy of the shared catalog.
Usage: python3 edit-catalog.py <repo-root> <out-dir>   (writes <out-dir>/data/catalog.json)"""
import json, os, sys
root, out = sys.argv[1], sys.argv[2]
src = open(os.path.join(root, 'data/catalog.json'), encoding='utf-8').read()
cat = json.loads(src)
old = next(a for a in cat['aliases'] if a.get('id') == 'kol-barama')['he']
edited = src.replace('"he":"%s"' % old, '"he":"%s בדיקת עריכה"' % old, 1)
assert edited != src
# and one station that is dead on purpose, for the "station is not broadcasting" message
dead = '{"id":"test-dead","kind":"radio","he":"תחנת בדיקה מתה","aka":[],"stream":"https://10.0.2.2:9/dead.mp3"},\n    '
edited = edited.replace('{"id":"glglz"', dead + '{"id":"glglz"', 1)
json.loads(edited)
os.makedirs(os.path.join(out, 'data'), exist_ok=True)
open(os.path.join(out, 'data/catalog.json'), 'w', encoding='utf-8').write(edited)
print('edited', old, '->', old + ' בדיקת עריכה')
