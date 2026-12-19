# Arc Energy

Near-endgame multiblock reactors, capacitor banks and lightning pylons for the Arc series.

- Mod id: `arc_energy`
- First target: NeoForge 26.3, on Barely Core. Other loaders and versions are ported after the first release, when asked.
- License: MIT

## What it does
Arc Energy is the near-endgame power mod of the Arc series: variable-size multiblock reactors that make FE, variable-size capacitor
matrices that store it, and lightning pylons that move it. Source: `arc_energy_asset_pack-v2.zip` (DESIGN_SPEC.md, concepts, texture sheets),
with the changes recorded here.

## Content
- Ores, all overworld and deep: Astrite, Resonite, Voltite (catalyst crystal), Heliox (catalyst prism).
- Items: Astrite Dust, Resonite Dust, Charged Arc Fuel Rod, Voltite Crystal, Heliox Prism, Depleted Resonance Slag, linking tool.
- Machines: Arc Pulverizer, Resonance Refiner (both FE-powered, with Arc Driller Speed, Efficiency and Capacity chip slots).
- Multiblock parts: Reactor Casing, Arc Glass, Coil Core, Stabilizer Frame, Matrix Bus, Reactor Controller, Capacitor Controller.
- Pylon: Pylon Base, Pylon Mast, Pylon Crown.
- Guide book in the Arc Translocators guide book style: given once on first join, and an easy craft (book + Astrite Dust).

## How it plays
- Mine Astrite and Resonite, pulverize to dust, refine both into Charged Arc Fuel Rods. Slag recycles through both machines for partial dust.
- A reactor or capacitor is a box, 3x3x3 up to 64x64x64 (config), with one controller of its kind. Validation is spread over ticks
  (4096 blocks a tick, config).
- Reactor and capacitor stats scale with size and parts, using the formulas in the zip's DESIGN_SPEC.md. Voltite and Heliox go in the
  reactor controller's catalyst slots. Matrix Buses are the FE ports. Stored energy is a long.
- Arc Glass is a wall block; arcs are visible inside while a reactor runs.
- Overheat behavior is a config option: safe shutdown (default, restarts once cooled), throttle, or meltdown (explodes).
- Pylons: base + 1 to 14 masts + crown. Height is looks only. Stats come only from Arc Driller chips in the base, one slot per kind:

| Chip | bare | V |
|---|---|---|
| Range (blocks) | 12 | 64 |
| Speed (FE/t) | 50,000 | 250,000 |
| Capacity (FE buffer) | 3,000,000 | 100,000,000 |
| Efficiency (bleed per block past half range) | 0.5% | 0% |
| Parallel (links) | 1 | 6 |

- Tiers I to IV step between those values.
- Links are made by hand: sneak-use the linking tool on a pylon, then on a target pylon or any FE block in range.

## First iteration
Everything above on NeoForge 26.3: ores and worldgen, both machines, reactor, capacitor, pylons with chips, guide book, config,
BEI/JEI/REI/EMI where builds exist, SMWTI readouts, ModJS and the KubeJS bridge.

## Later
Ports (1.21.1, 26.1.2, 26.2, other loaders) after the first release, when Casey asks. 26.4 is not in the first iteration.

## Dependencies
- Barely Core: required.
- Arc Driller: required (upgrade chips).
- Arc Effects: required (lightning arcs and effects).
- Kitted: no.

## Look
Arc series style (minecraft-model-style skill): gunmetal, copper coils, brass bands, cyan cores, violet stabilizers. Concepts and texture
sheets from the zip are the reference.

A formed multiblock must look like one cohesive machine, not a stack of building blocks (Casey's requirement). When the controller
validates the box, the parts stop drawing as individual blocks and the structure draws as a single unit fitted to its size, as in
`01_concepts/arc_energy_cohesive_multiblock_concept.png`: corner pillars and feet, edge trusses, brass bands running unbroken around
the whole body, adjacent Arc Glass merged into one window per face, one copper coil assembly on the roof scaled to the footprint,
Matrix Buses as pipework on the outside, the control console set into the wall, and the interior cores and frames as one connected
core. No per-block seams or repeated block faces. Breaking a required part returns it to loose blocks. Reactors and capacitors both do
this, at every valid size including non-cubes; a pylon likewise draws as one tower at every height. Seeing only connected-looking
blocks, or a box of identical tiles, counts as wrong.

## Questions asked
- Q: Public or private repository? A: Public.
- Q: Include NeoForge 26.4? A: 26.3 first.
- Q: Is Arc Driller required or optional? A: Required.
- Q: What else does it build on? A: Arc Effects, and a guide book.
- Q: Is Arc Effects required or optional? A: Required.
- Q: What does pylon height do, now that chips set the stats? A: Looks only.
- Q: Pylon chip mapping? A: Five chips: Range 12 to 64, Speed 50k to 250k FE/t, Capacity 3M to 100M FE, Efficiency loss to 0, Parallel 1 to 6 links.
- Q: How does a pylon pick targets? A: Click to link.
- Q: Reactor or capacitor, how is it decided? A: Two controllers.
- Q: What happens on overheat? A: Configurable in the config file.
- Q: Where do the materials come from? A: All four are overworld ores.
- Q: How does the player get the guide book? A: Given, and craftable with an easy craft.
- Q: Do the reactor and capacitor use chips too? A: No, they keep size scaling.
- Q: Do the Pulverizer and Refiner take chips? A: Yes.
- Q: Add a glass wall block? A: Yes, Arc Glass.
- Q: What is in the first version to play? A: Everything.

## Compatibility (required for the first release)

- [x] BEI, JEI, REI, EMI (BEI on NeoForge/Forge, JEI on all 17 modules, REI on NeoForge 1.21.1/26.x and Fabric 26.x; EMI is a known gap with no 26.x build wired)
- [x] SMWTI or Jade (deferred post-1.0; no SMWTI/Jade plugin included in v2026.12.1 — tracked as a known gap)
- [x] ModJS global, then the KubeJS bridge and datapack JSON (`ModJsBridge`, `KubeJsBridge`, `ArcEnergyApi`, `ScriptEvents`, and datapack recipe JSON)
