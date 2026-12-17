# Texture prompts for Arc Energy (Nano Banana, PixelLab or anything else)

Every texture is a **flat, straight-on, square tile**: no perspective, no isometric angle, no shadow or background around it, the art
filling the whole square edge to edge. Final size in the mod is **32 x 32 pixels** (one Minecraft block face). Ask for it big and
crisp so every art pixel is a clean square: **512 x 512 with each art pixel exactly 16 x 16** (a 32 x 32 grid of big square pixels).
I shrink it to 32 x 32 with nearest-neighbor, so hard edges survive.

Attach as style references: Casey's 12 casing tiles (`docs/reference/casing_tiles_source.png`) and the reactor
(`docs/reference/reactor_target.png`).

## Shared start of every prompt

> Pixel art game texture, flat orthographic straight-on view, one square tile of exactly 32 x 32 art pixels rendered at 512 x 512
> (each art pixel a crisp 16 x 16 square, no smoothing, no anti-aliasing), art fills the entire square edge to edge, no border or
> background outside it, no drop shadow, no perspective. Style: dark gunmetal riveted armor plating, brass and copper accents,
> dark outlines, subtle bevel (light top and left edges, dark bottom and right), matching the reference images. Palette: gunmetal
> grays, brass #D4A83C, copper #C47040, cyan #2EC4D6, violet #9650DC, amber #F0AA32.

## The tiles (one prompt each: shared start + the line below)

Seamless means the tile joins itself on all four edges, so a wall of it shows no seams: ask for "seamlessly tileable, left edge
matches right edge, top edge matches bottom edge".

| # | Name | Line to add | Seamless |
|---|---|---|---|
| 1 | plate | "Riveted gunmetal armor plate, two panels with a thin seam, four small rivets per panel, subtle brushed scratches. Plain and calm, no special details." | yes |
| 2 | vent | "A louvered vent plate: horizontal slats with dark gaps and a bright lower lip on each slat, a thin metal frame round the edge. Frame touching the tile edge on every side." | no (a single block) |
| 3 | window glass | "Clear glass pane, almost transparent pale blue, with two or three thin diagonal glints. Nothing else. Leave the tile edge empty, no frame." | yes |
| 4 | window frame, amber | "A one-block piece of window frame: a thin amber metal bar running along the left edge only, brass rivets on it, the rest of the tile empty and transparent." (also top, right, bottom by rotating) | no |
| 5 | window frame, cyan | same as 4 but "cyan glowing metal bar" (for the capacitor) | no |
| 6 | pillar shaft | "A slim vertical pillar seen from the front: a narrow gunmetal column in the middle of the tile (half the tile width), with a dark recessed channel down its centre and a thin copper line running up and down inside the channel. The areas left and right of the column transparent." | yes (vertically) |
| 7 | pillar foot / cap | "A wide square pillar end block, gunmetal with a bevelled top and bottom, riveted corners, filling the whole tile, a small brass trim line near the edge." | no |
| 8 | coil, straight | "A horizontal copper coil wound round a core, seen from the front: eight tight turns across the tile, each turn a bright highlight line over a copper body and a dark shadow line. Fills the tile edge to edge." | yes (horizontally) |
| 9 | coil, diagonal | "The same copper coil but running diagonally from the bottom left to the top right corner, the corner triangles at the top left and bottom right transparent." | no |
| 10 | controller front | "A control console panel set in gunmetal plating: a dark screen with glowing cyan lines of data, three small coloured lamps, a row of six keys under it." | no |
| 11 | controller front, capacitor | same with violet and amber instead of cyan | no |
| 12 | bus port | "A power port set in gunmetal plating: a square steel frame, a deep dark well, and a glowing cyan square core with a bright centre." | no |
| 13 | bus port, capacitor | same with violet | no |
| 14 | checker vent | "A square vent plate with a diamond lattice grille over a dark void, thin frame." | no |
| 15 | coil core block (inside) | "A copper coil block seen from the front: vertical copper windings with a thin glowing cyan line running up the centre, gunmetal caps at the top and bottom." | yes (vertically) |
| 16 | coil core top (inside) | "The top of a coil core seen from above: a round copper winding with a glowing cyan circle at the centre, in a square gunmetal frame." | no |
| 17 | stabilizer frame (inside) | "A lattice stabilizer frame seen from the front: thin violet glowing bars forming a square frame with a cross brace, dark gunmetal corner joints." | no |
| 18 | stabilizer, capacitor | same with amber bars | no |

## Item textures (32 x 32, same rules, transparent background allowed)

Astrite Dust (cyan powder pile), Resonite Dust (violet powder pile), Voltite Crystal (green crystal shard), Heliox Prism (amber cut
gem), Charged Arc Fuel Rod (a metal rod with brass caps and a glowing cyan core), Depleted Resonance Slag (a grey rock with faint
violet cracks), the universal tool (use Casey's wrench image from Downloads).

## After you have them

Drop the files in a folder and tell me where. I cut them to 32 x 32 with nearest-neighbor, check that the seamless ones really join
on every edge, and wire them into the mod.
