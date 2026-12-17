# Playtest issues

Casey's list from playing the showcase world. Each one is checked off only after it is fixed and seen working.

- [ ] 1. The guide book must look like a stylized Minecraft book. It is the vanilla book modified to the mod's theme (cover texture and colors), per the guide book rule; mine is a drawn icon and a plain panel screen.
- [ ] 2. A formed multiblock disappears when the player turns slightly, even standing next to it. Likely culled because the renderer's bounds are tied to the controller block, not the whole machine (the render bounding box is not being used by the renderer). Same check for pylons.
- [ ] 3. The Arc Pulverizer and Resonance Refiner need real 3D models (50 to 150 boxes, plinth, frames, coils, per the `minecraft-model-style` skill and ArcDriller's `scripts/detail_models.py`), not a textured cube. Use the pack's faces and concept art as the look.
- [ ] 4. On every machine the upgrade chips go in a window to the right of the main GUI, not slots inside it. Copy how Arc Farming does it (Core's upgrade strip, as Arc Driller's generator screen uses `UpgradeStrip` and `UpgradeStripLayout`). Applies to pulverizer, refiner and pylon.
- [ ] 5. Barely Sorts draws sort buttons on slots. Use its way of turning them off and do it for the upgrade slots and the output slots (find the opt-out in BarelySorts' API or docs; optional dependency, nothing breaks without it).
- [ ] 6. A controller opens no GUI until a valid multiblock is formed.
- [ ] 7. Texture problems, see-through edges mainly: Reactor Casing, Coil Core (also needs its own top and bottom texture), Matrix Bus (also needs top and bottom). Cause: the pack crops include the sheet's transparent or noisy border, so the edge pixels are not solid. Crop tighter and make every block face fully opaque.
- [ ] 8. Pylon Mast needs a complete rework, and so does the Pylon Base. I reused pack tiles for them without ever looking at the result; look at them in game, design real pylon parts (see the pack's pylon sheet), and check them.
- [ ] 9. The formed multiblock must have its OWN texture set, connected across blocks (like the concept's Outer Wall Panels, Connected Interior Core and Frame, and External Connection and IO tile sets): every block position of the machine gets the right piece for where it is (corner, edge, wall face, window, band, interior core and frame, port), so the pattern flows from block to block. What I did instead was repeat and stretch single block tiles. Redo from the concept art in `01_concepts/arc_energy_cohesive_multiblock_concept.png`. Casey has asked for this three times.
- [ ] 10. The capacitor multiblock needs different coloring from the reactor (its own accent colors and core color, both as the formed machine and as loose blocks).
