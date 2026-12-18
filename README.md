# Lillian's Cross Stitch (Minecraft 26.3, NeoForge)

Make cross stitch and embroidery in Minecraft, then frame it and hang it on a wall.
Mod id `lillianscrossstitch`. This branch is the NeoForge 26.3 version; the project is in `neoforge/`.

## How it plays

1. Craft an **Embroidery Hoop**.
2. Use it with paper in your inventory. One paper becomes the cloth and the stitching screen opens.
3. Stitch. The cloth is 256x256 squares and the hoop shows part of it (64x64 to start with). Move the hoop
   a grid square (10 stitches) at a time with the arrows on its four sides, the arrow keys or the mouse
   wheel, or click the little map in the corner; the cloth slides over.
   **Hold Shift** with an arrow to move all the stitches a grid square instead, leaving the hoop where it is.
   - **-** and **+** beside the top arrow zoom out and in.
   - scroll all the way up to see the grid numbers along the top of the cloth.
   - the **Square / Round** button under the hoop changes its shape (a round hoop only stitches inside its circle).
   - type a thread colour in the colour box: a DMC number (`310`), part of a name (`salmon`), or
     `#RRGGBB` for the closest thread. Enter takes the first match. Colours you used are kept under it.
   - **metallic** threads (DMC Light Effects, `E3821`, or type `metallic`) are shinier and twinkle.
   - **variegated** threads (`4010`, or type `variegated`) change colour as you stitch: each stitch takes the
     next shade along the thread. The button under the colour box sets how many stitches a colour change takes.
   - left click or drag stitches, right click unpicks, middle click picks up the colour under the cursor.
   - **Lines** mode sews embroidery lines from one corner to another (right click removes one).
   - Undo is Ctrl+Z. **Reset** wipes the cloth (it asks first, and Undo brings it back).
4. The **pattern viewer** shows a picture or PDF of a pattern next to your work: press *Pattern...* (files in
   `config/lillianscrossstitch/reference`) or drop a file on the game window. Wheel zooms, drag moves.
5. **Save** writes the whole cloth to `config/lillianscrossstitch/patterns` as an Open Cross Stitch (`.oxs`)
   file, the format other cross stitch programs read and write. **Load** (or dropping an `.oxs` file on
   the window) brings one back.
6. **Take Off Hoop** gives you the finished **Cross Stitch**. Craft it with paper to make copies (like
   copying a map), or with a **Cross Stitch Frame** to get a framed piece.
7. Use a finished or framed piece **in the air** to choose its framing: square or round, the stitch size (from 256 to 32 stitches
   to a block; 128 is normal), how much bare cloth shows around the stitching, and where
   the frame sits (moved a square at a time).
8. Put a framed piece on the **side of any block** and it hangs there like a painting, half a pixel thick. Put it
   on **top of a block** and it stands leaning back on a prop, like a photo frame, turned to face you.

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
| `resources/assets/.../floss/*.csv` | The thread colour lists (solid, metallic, variegated); `tools/gen_floss.py` makes them |
| `tools/gen_item_textures.py` | Draws the placeholder item pictures |

## Credits and licences

- Mod: MIT.
- Thread colours: the DMC colour table from [sharlagelfand/dmc](https://github.com/sharlagelfand/dmc) (MIT),
  compiled from [adrianj/CrossStitchCreator](https://github.com/adrianj/CrossStitchCreator). Screen colours
  of real thread are approximate. DMC is a trademark of its owner; this mod is not affiliated with it.
- Which solid colours each variegated thread runs through: [thread-bare.com](https://www.thread-bare.com/blog/dmc-color-variations-and-their-corresponding-solid-colors).
  Color Variations names and the Light Effects (metallic) names and screen colours: [stitchmate.app](https://stitchmate.app/tools/dmc-specialty-floss-color-chart).
- PDF pages are drawn with [Apache PDFBox](https://pdfbox.apache.org/) (Apache License 2.0), packed inside the jar.
- Pattern files follow the [Open Cross Stitch format](https://www.ursasoftware.com/OXSFormat/) by Ursa Software.
