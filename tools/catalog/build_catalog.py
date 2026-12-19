#!/usr/bin/env python3
"""Builds app/src/main/assets/catalog/exercises.json from catalog_v1.txt + names_v1.csv.
Run from the repo root: python3 tools/catalog/build_catalog.py. Fails loudly on any bad row."""
import csv, json, os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
IMG = os.path.join(ROOT, 'app/src/main/assets/exercises')
OUT = os.path.join(ROOT, 'app/src/main/assets/catalog/exercises.json')
VERSION = 1
TRACK = dict(W='WEIGHT_REPS', B='BODYWEIGHT_REPS', A='ASSISTED_REPS', D='DURATION', C='DISTANCE_DURATION', X='DISTANCE', R='REPS_ONLY')
LOAD = dict(T='TOTAL', P='PER_IMPLEMENT', BP='BODYWEIGHT_PLUS', AS='ASSISTED', N='NONE')
MUS = dict(CH='CHEST', SH='SHOULDERS', BI='BICEPS', TR='TRICEPS', FA='FOREARMS', LA='BACK_LATS', TN='TRAPS_NECK', LB='LOWER_BACK',
           AB='ABS', OB='OBLIQUES', GL='GLUTES', QU='QUADRICEPS', HA='HAMSTRINGS', CA='CALVES', AD='HIPS_ADDUCTORS')
GROUP = dict(BB='barbell', DB='dumbbell', KB='kettlebell', MC='machine', CB='cable', BW='bodyweight', CO='core', HB='home',
             CA='cardio', MO='mobility', YS='surya', YO='yoga', IN='indian', SP='sports')
EQUIP_DEFAULT = dict(barbell='barbell', dumbbell='dumbbell', kettlebell='kettlebell', machine='machine', cable='cable',
                     bodyweight='none', core='none', home='band', cardio='cardio_machine', mobility='none', surya='none',
                     yoga='none', indian='traditional', sports='none')
EQUIP = {'barbell', 'dumbbell', 'kettlebell', 'machine', 'cable', 'band', 'none', 'pull_up_bar', 'cardio_machine', 'traditional', 'other'}
NO_COUNT_GROUPS = {'cardio', 'mobility', 'surya', 'yoga', 'sports'}
REUSE = dict(BB17='bb16', BB30='db32', DB28='db27', DB31='bw35', DB35='bb20', DB36='bb18', MC28='mc02', CO11='yo09',
             HB06='cb08', YO08='bw17', SP01='ca01', SP16='sp02', BW45='bw14', CA19=None)
DEFAULT_REST = dict(W=90, B=60, A=90, D=60, R=45, C=0, X=0)

def die(msg): sys.exit('catalog: ' + msg)

names = {r['id']: r for r in csv.DictReader(open(os.path.join(HERE, 'names_v1.csv')))}
rows, seen = [], set()
for ln, line in enumerate(open(os.path.join(HERE, 'catalog_v1.txt')), 1):
    line = line.rstrip('\n')
    if not line or line.startswith('#'): continue
    f = line.split('|')
    if len(f) != 8: die(f'line {ln}: expected 8 fields, got {len(f)}')
    eid, tl, eq, pri, sec, rest, aliases, caution = f
    if eid in seen: die(f'duplicate {eid}')
    seen.add(eid)
    if eid not in names: die(f'{eid} has no name')
    t, rest_load = tl[0], tl[1:]
    impl = 1
    if rest_load and rest_load[-1].isdigit(): impl, rest_load = int(rest_load[-1]), rest_load[:-1]
    if t not in TRACK or rest_load not in LOAD: die(f'{eid}: bad tracking/load {tl}')
    group = GROUP[eid[:2]]
    equipment = EQUIP_DEFAULT[group] if eq == '-' else eq
    if equipment not in EQUIP: die(f'{eid}: bad equipment {equipment}')
    p = [MUS[m] for m in pri.split()]
    s = [MUS[m] for m in sec.split()]
    if set(p) & set(s): die(f'{eid}: muscle both primary and secondary')
    counts = caution.strip() != 'nc' and group not in NO_COUNT_GROUPS and t not in 'CX' and bool(p)
    if caution.strip() == 'nc': caution = ''
    key = REUSE[eid] if eid in REUSE else eid.lower()
    img_a = img_b = None
    if key:
        if os.path.exists(f'{IMG}/{key}.webp'): img_a = key
        elif os.path.exists(f'{IMG}/{key}_a.webp'): img_a, img_b = key + '_a', key + '_b'
        else: die(f'{eid}: no picture {key}')
    rows.append(dict(
        id=eid, name=names[eid]['name'], group=group, equipment=equipment, tracking=TRACK[t], load=LOAD[rest_load],
        implements=impl, counts=counts, primary=p, secondary=s,
        rest=int(rest) if rest else DEFAULT_REST[t],
        aliases=[a.strip() for a in aliases.split(';') if a.strip()],
        caution=caution.strip() or None, image=img_a, imageB=img_b))
missing = set(names) - seen
if missing: die(f'no catalog row for {sorted(missing)}')
os.makedirs(os.path.dirname(OUT), exist_ok=True)
json.dump(dict(version=VERSION, exercises=rows), open(OUT, 'w'), ensure_ascii=False, separators=(',', ':'))
print(f'{len(rows)} exercises, {sum(r["image"] is not None for r in rows)} with pictures -> {os.path.relpath(OUT, ROOT)}')
