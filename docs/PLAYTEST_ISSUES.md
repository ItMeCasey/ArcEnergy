# Playtest issues

Casey's list from playing the showcase world. Each one is checked off only after it is fixed and seen working.

- [ ] 1. The guide book must look like a stylized Minecraft book. It is the vanilla book modified to the mod's theme (cover texture and colors), per the guide book rule; mine is a drawn icon and a plain panel screen.
- [ ] 2. A formed multiblock disappears when the player turns slightly, even standing next to it. Likely culled because the renderer's bounds are tied to the controller block, not the whole machine (the render bounding box is not being used by the renderer). Same check for pylons.
