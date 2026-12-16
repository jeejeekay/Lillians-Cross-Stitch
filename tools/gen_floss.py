"""Builds the thread colour lists in neoforge/src/main/resources/assets/lillianscrossstitch/floss/.

    python3 tools/gen_floss.py <floss_adrianj.csv>

floss_adrianj.csv is data-raw/floss_adrianj.csv from github.com/sharlagelfand/dmc (MIT): the solid colours.
The variegated and metallic tables below were collected by hand from public charts:
  - which solid colours make up each DMC variegated / Color Variations thread:
    thread-bare.com/blog/dmc-color-variations-and-their-corresponding-solid-colors
  - Color Variations names and the Light Effects (metallic) names and screen colours: stitchmate.app colour charts
Screen colours of real thread are approximate.
"""
import csv, re, sys

OUT = 'neoforge/src/main/resources/assets/lillianscrossstitch/floss/'
fix = {"221":"883E43","910":"187E56","699":"056517","869":"835E39","310":"000000","434":"985E33",
       "309":"BA4A4A","3609":"F4AED5","225":"FFDFD5","210":"C39FC3","3755":"93B4CE","3849":"52B3AE",
       "3848":"419392","890":"174923","3830":"B95544"}

VARIEGATED = """
48: 600, 602, 605
51: 970, 3825, 3854
52: 153, 208, 550, 3837
53: 168, 413, 3799
57: 666, 3801, 3706
69: 754, 3777, 3830
90: 741, 742, 307
92: 471, 772, 904
94: 730, 3012, 3013
99: 3687, 818, 3685
103: 803, 312, 798
105: 434, 436, 739
106: 606, 967, 3341
107: 321, 326, 602, 603
111: 780, 782, 783
115: 321, 815, 902
121: 157, 796, 798
125: 909, 912, 913, 955
4000: 3021, 3031, 3371, 3799
4010: 162, 762, 415, 159
4015: 168, 415, 762, 3072
4017: 648, 3866, 827, 775
4020: 3840, 3766, 747, 3761
4022: 3843, 3844, 996, 3846
4025: 3809, 3810, 597
4030: 931, 597, 3810, 992
4040: 747, 958, 964, 955
4042: 321, B5200, 699, 164
4045: 319, 367, 320
4047: 904, 909, 895, 890
4050: 992, 703, 907, 581
4060: 964, 164, 772, 165
4065: 926, 3053, 647, 3782
4066: 937, 936, 469, 166
4068: 3371, 801, 730, 734
4069: 906, 907, 307, 445
4070: 3821, 166, 3819, 733
4072: 3046, 3047, 3045, 3078
4073: 3821, 726, 3852, 677
4075: 3820, 3821, 3822, 834
4077: 973, 445, 3823
4080: 3823, 744, 745, 165
4090: 3856, 3855, 745, 3823
4095: 3823, 676, 225, 963
4100: 3855, 3824, 3825, 743
4110: 3708, 3341, 3824, 967
4120: 722, 351, 352, 3856
4122: 975, 740, 742, 666
4124: 720, 721, 722
4126: 3045, 922, 977, 3820
4128: 973, 977, 3827
4129: 833, 782, 729, 3829
4130: 3721, 400, 301, 920
4135: 918, 838, 632, 898
4140: 3859, 632, 3863, 3864
4145: 3782, 3032, 3790
4150: 3033, Ecru, 739, 543
4160: 818, 3770, 746, 3865
4170: 967, 605, 963, 819
4180: 603, 604, 605
4190: 608, 956, 3706, 957
4200: 321, 666, 891, 606
4205: 3801, 321, 817, 814
4210: 915, 814, 777, 498
4211: 326, 718, 327, 210
4212: 550, 791, 816, 814
4214: 151, 322, 819, 162
4215: 322, 156, 155, 209
4220: 155, 156, 341, 157
4230: 322, 809, 3840
4235: 161, 160, 159
4237: 798, 747, 803, 806
4240: 336, 311, 312, 158
4245: 550, 791, 796, 939
4250: 208, 211, 797, 340
4255: Blanc, 554, 3837, 550
4260: 3609, 3608, 208, 3836
4265: 208, 211, 550, 307
"""
VARIEGATED_NAMES = """4000|Espresso 4010|Winter Sky 4015|Stormy Skies 4017|Polar Ice 4020|Tropical Waters 4022|Mediterranean Sea
4025|Caribbean Bay 4030|Monets Garden 4040|Water Lilies 4042|Very Merry 4045|Evergreen Forest 4047|Peacock Feathers
4050|Roaming Pastures 4060|Weeping Willow 4065|Morning Meadow 4066|Fresh Cut Grass 4068|Camouflage 4069|Margarita
4070|Autumn Leaves 4072|Toasted Almond 4073|Buttercup 4075|Wheat Fields 4077|Morning Sunshine 4080|Daffodil Fields
4090|Golden Oasis 4095|Cupcake 4100|Summer Breeze 4110|Sunrise 4120|Tropical Sunset 4122|Fall Harvest 4124|Bonfire
4126|Desert Canyon 4128|Gold Coast 4129|Peanut Brittle 4130|Chilean Sunset 4135|Terra Cotta 4140|Driftwood
4145|Sand Dune 4150|Desert Sand 4160|Glistening Pearl 4170|Whispering Wind 4180|Rose Petals 4190|Ocean Coral
4200|Wild Fire 4205|Caliente 4210|Radiant Ruby 4211|Amour 4212|Mixed Berries 4214|Cotton Candy 4215|Northern Lights
4220|Lavender Fields 4230|Crystal Water 4235|Arctic Sea 4237|Laguna Blue 4240|Mid Summer Night 4245|Twilight
4250|Amethyst Ripple 4255|Royal Plum 4260|Enchanted 4265|Purple Pansy"""
METALLIC = """E5200|Snow White|fafaff E940|Glow White|fcfcfc E155|Blue Violet Md Dk|af90c1 E168|Pewter Vy Lt|e6e4d5
E130|Gemstone|815160 E135|Golden Dawn|59913d E211|Lavender Lt|bdb3d6 E301|Mahogany Md|be6b5d E310|Black|0c0c0c
E316|Mauve Antique Md|c1657d E317|Pewter Grey|4b5868 E321|Red|9f0a20 E334|Blue Baby Md|2883ad E415|Pearl Grey|a2a5aa
E436|Tan|c1986b E677|Old Gold Vy Lt|bda77d E699|Green|056e46 E990|Fluorescent Green|39e83c E703|Chartreuse|729d3d
E718|Plum|a7206f E746|White Off|f7e6b9 E747|Blue Sky Vy Lt|aed5df E815|Garnet Md|7c122e E818|Pink Baby|fad8dd
E825|Blue Dk|023d8e E898|Brown Coffee Vy Dk|4d2f28 E966|Green Baby Md|c9d4cc E967|Apricot Vy Lt|f9b3ab
E3685|Mauve Vy Dk|5a1b34 E3747|Violet Blue Vy Lt|adbadf E3821|Straw|cfc26a E3837|Lavender Ultra Dk|8149a4
E3843|Blue Electric|0081c7 E3849|Teal Green Lt|28a8a7 E3852|Straw Vy Dk|d6bc40 E980|Neon Yellow|e9fc04"""

rows = []
for r in csv.DictReader(open(sys.argv[1], encoding='utf-8-sig')):
    code = r['Floss#'].strip(); name = re.sub(r'[^\x20-\x7E]|[?]', '-', r['Description'].strip())
    hexc = r['RGB code'].strip().upper()
    rgb = '%02X%02X%02X' % (int(r['Red']), int(r['Green']), int(r['Blue']))
    if code in fix: hexc = fix[code]
    elif not re.fullmatch('[0-9A-F]{6}', hexc) or hexc != rgb: hexc = rgb
    assert ',' not in name and ',' not in code
    rows.append((code, name, hexc))
solid = {c.upper(): h for c, n, h in rows}
solid['BLANC'] = solid['WHITE']
with open(OUT + 'dmc.csv', 'w', encoding='utf-8', newline='\n') as f:
    f.write('# DMC stranded cotton colours: code,name,hex\n# Source: github.com/sharlagelfand/dmc (MIT), compiled from github.com/adrianj/CrossStitchCreator. Screen colours are approximate.\n')
    for c, n, h in rows: f.write(f'{c},{n},{h}\n')

names = dict(x.split('|') for x in re.split(r'\s+(?=\d{4}\|)', VARIEGATED_NAMES.strip()))
missing = set(); count = 0
with open(OUT + 'dmc_variegated.csv', 'w', encoding='utf-8', newline='\n') as f:
    f.write('# DMC variegated threads (Variegated 48-125 and Color Variations 4000-4265): code,name,solid colours it runs through,their hex\n')
    f.write('# Which solids make up each thread: thread-bare.com. Names: stitchmate.app. Hex values come from dmc.csv.\n')
    for line in VARIEGATED.strip().splitlines():
        code, stops = line.split(':'); stops = [s.strip() for s in stops.split(',')]
        good = [s for s in stops if s.upper() in solid]
        missing |= {s for s in stops if s.upper() not in solid}
        if len(good) < 2: print('skipped', code, stops, file=sys.stderr); continue
        name = 'Variegated ' + names[code] if code in names else 'Variegated'
        f.write(f"{code},{name},{';'.join(good)},{';'.join(solid[s.upper()] for s in good)}\n"); count += 1
print('solid', len(rows), 'variegated', count, 'stops not in the solid list:', sorted(missing), file=sys.stderr)
with open(OUT + 'dmc_metallic.csv', 'w', encoding='utf-8', newline='\n') as f:
    f.write('# DMC Light Effects (metallic, pearlescent, neon, glow) threads: code,name,hex\n# Names and screen colours: stitchmate.app specialty floss chart.\n')
    m = re.split(r'\s+(?=E\d+\|)', METALLIC.strip())
    for x in m:
        c, n, h = x.split('|'); f.write(f'{c},Metallic {n},{h.upper()}\n')
    print('metallic', len(m), file=sys.stderr)
