# Playtest issues

Casey's list from playing the showcase world. Each one is checked off only after it is fixed and seen working.

- [ ] 1. The guide book must look like a stylized Minecraft book. It is the vanilla book modified to the mod's theme (cover texture and colors), per the guide book rule; mine is a drawn icon and a plain panel screen.
- [ ] 2. A formed multiblock disappears when the player turns slightly, even standing next to it. Likely culled because the renderer's bounds are tied to the controller block, not the whole machine (the render bounding box is not being used by the renderer). Same check for pylons.
- [ ] 3. The Arc Pulverizer and Resonance Refiner need real 3D models (50 to 150 boxes, plinth, frames, coils, per the `minecraft-model-style` skill and ArcDriller's `scripts/detail_models.py`), not a textured cube. Use the pack's faces and concept art as the look.
- [ ] 4. On every machine the upgrade chips go in a window to the right of the main GUI, not slots inside it. Copy how Arc Farming does it (Core's upgrade strip, as Arc Driller's generator screen uses `UpgradeStrip` and `UpgradeStripLayout`). Applies to pulverizer, refiner and pylon.
- [ ] 5. Barely Sorts draws sort buttons on slots. Use its way of turning them off and do it for the upgrade slots and the output slots (find the opt-out in BarelySorts' API or docs; optional dependency, nothing breaks without it).
- [ ] 6. A controller opens no GUI until a valid multiblock is formed.
