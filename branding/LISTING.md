# Arc Energy listing kit: CurseForge

| Field | CurseForge |
|---|---|
| Project ID | TBD (set in `.github/mod.json` after creation) |
| Name | Arc Energy |
| Slug / URL | `arc-energy` |
| Mod id | `arc_energy` |
| Icon / logo | `icon/icon_512.png` |
| Class | Mods |
| Main category | Technology (also: Energy) |
| Loaders | NeoForge, Forge, Fabric |
| Game versions | Minecraft 26.4, 26.3, 26.2, 26.1.2, 1.21.1, 1.20.1 |
| Environment | Client and Server |
| Required dependencies | Barely Core (`barely-core`), Arc Effects (`arceffects`), Arc Driller (`arcdriller`) |
| License | MIT |
| Source / Issues | https://github.com/ItMeCasey/ArcEnergy and `/issues` |
| Wiki | https://itmecasey.com/wiki/arc_energy/ |

### One-line description

> Near-endgame multiblock power: Arc Reactors, Capacitor Banks, Substations, wireless Pylons, and Resonance processing machines.

### Gallery

| File | Use |
|---|---|
| `gallery/*.png` | Gallery pictures from Diorama, with titles and descriptions in `gallery/gallery.json` |
| `branding/banners/banner.png` | Top of the description |
| `branding/banners/h_*.png` | Section headers |

Rebuild: `python branding/source/make_icon.py` (renders the logo from `pylon_crown.json` and the banner hero from `arc_infuser_lit.json`), then `python branding/source/render_banners.py`.

The description is in [`curseforge/DESCRIPTION.md`](../curseforge/DESCRIPTION.md); paste it with the type set to **Markdown**.
Its images load from GitHub, so `branding/` has to be pushed first.
