# Lillian's Cross Stitch (Minecraft 26.3, NeoForge)

Make cross stitch and embroidery in Minecraft, then frame it and hang it on a wall.
Mod id `lillianscrossstitch`. This branch is the NeoForge 26.3 version; the project is in `neoforge/`.

## How it plays

1. Craft a hoop: the square **Minecraft Hoop** or the round **Classic Hoop**.
2. Use it with paper in your inventory. One paper becomes the cloth and the stitching screen opens.
3. Stitch on the 64x64 cloth:
   - type a thread colour in the colour box: a DMC number (`310`), part of a name (`salmon`), or
     `#RRGGBB` for the closest thread. Enter takes the first match. Colours you used are kept under it.
   - left click or drag stitches, right click unpicks, middle click picks up the colour under the cursor.
   - **Lines** mode sews embroidery lines from one cell corner to another (right click removes one).
   - Undo is Ctrl+Z.
4. The **pattern viewer** shows a picture or PDF of a pattern next to your work: press *Pattern...* (files in
   `config/lillianscrossstitch/reference`) or drop a file on the game window. Wheel zooms, drag moves.
5. **Save** writes the pattern to `config/lillianscrossstitch/patterns` as an Open Cross Stitch (`.oxs`)
   file, the format other cross stitch programs read and write. **Load** (or dropping an `.oxs` file on
   the window) brings one back.
6. **Take Off Hoop** gives you the finished **Cross Stitch**. Craft it with paper to make copies (like
   copying a map), or with a square or round frame to get a framed piece you can place on a wall.

The work in progress stays on the hoop when you close the screen.

## Building

GitHub Actions builds every push (repo -> Actions); the jar is attached to each run. On a PC with
Java 25: `cd neoforge` then `gradlew build`; the jar lands in `neoforge/build/libs`.

## Where things are

| | |
|---|---|
| `pattern/` | The pattern itself, with no game code: thread colours, drawing stitches into pixels, `.oxs` files |
| `item/`, `block/`, `network/` | Hoops, the cross stitch item, the framed wall block, the "save my hoop" packet |
| `client/` | The stitching screen, the pattern viewer, and drawing hung pieces |
| `resources/assets/.../floss/dmc.csv` | The thread colour list (`code,name,hex`); `tools/gen_floss.py` makes it |
| `tools/gen_item_textures.py` | Draws the placeholder item pictures |

## Credits and licences

- Mod: MIT.
- Thread colours: the DMC colour table from [sharlagelfand/dmc](https://github.com/sharlagelfand/dmc) (MIT),
  compiled from [adrianj/CrossStitchCreator](https://github.com/adrianj/CrossStitchCreator). Screen colours
  of real thread are approximate. DMC is a trademark of its owner; this mod is not affiliated with it.
- PDF pages are drawn with [Apache PDFBox](https://pdfbox.apache.org/) (Apache License 2.0), packed inside the jar.
- Pattern files follow the [Open Cross Stitch format](https://www.ursasoftware.com/OXSFormat/) by Ursa Software.
