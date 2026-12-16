import csv, re, sys
src = sys.argv[2]  # floss_adrianj.csv from github.com/sharlagelfand/dmc (data-raw)
fix = {"221":"883E43","910":"187E56","699":"056517","869":"835E39","310":"000000","434":"985E33",
       "309":"BA4A4A","3609":"F4AED5","225":"FFDFD5","210":"C39FC3","3755":"93B4CE","3849":"52B3AE",
       "3848":"419392","890":"174923","3830":"B95544"}
rows = []
bad = []
for r in csv.DictReader(open(src, encoding='utf-8-sig')):
    code = r['Floss#'].strip(); name = re.sub(r'[^\x20-\x7E]|[?]', '-', r['Description'].strip())
    hexc = r['RGB code'].strip().upper()
    rgb = '%02X%02X%02X' % (int(r['Red']), int(r['Green']), int(r['Blue']))
    if code in fix: hexc = fix[code]
    elif not re.fullmatch('[0-9A-F]{6}', hexc) or hexc != rgb:
        bad.append((code, hexc, rgb)); hexc = rgb
    rows.append((code, name, hexc))
print('rows', len(rows), 'bad', bad, file=sys.stderr)
print('nonnumeric', [r[0] for r in rows if not r[0].isdigit()], file=sys.stderr)
with open(sys.argv[1], 'w', encoding='utf-8', newline='\n') as f:
    f.write('# DMC stranded cotton colours: code,name,hex\n# Source: github.com/sharlagelfand/dmc (MIT), compiled from github.com/adrianj/CrossStitchCreator. Screen colours are approximate.\n')
    for c, n, h in rows:
        assert ',' not in n and ',' not in c
        f.write(f'{c},{n},{h}\n')
