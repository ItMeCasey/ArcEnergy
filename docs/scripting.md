# Arc Energy Scripting (ModJS & KubeJS)

Both **ModJS** and **KubeJS** are optional dependencies. Arc Energy runs identically without either installed.

- **ModJS** (`startup_scripts` and `server_scripts`): injects the `ArcEnergy` global directly via reflection (no compile dependency). Client scripts do not receive it because all logic runs server-side.
- **KubeJS**: writes `kubejs/startup_scripts/arc_energy.js` on first launch (never overwrites an existing file), exposing `global.ArcEnergy` and calling `clearListeners()` on load so reloads do not stack duplicate listeners.

## API Reference

| Method | Returns | Description |
|---|---|---|
| `ArcEnergy.events()` | `List<String>` | All valid event names: `["form", "link", "process"]`. |
| `ArcEnergy.on(name, fn)` | `boolean` | Registers a listener for `"form"`, `"link"`, or `"process"`. Unknown names log a warning and return `false`. |
| `ArcEnergy.clearListeners()` | `void` | Removes listeners registered by the current script scope. |
| `ArcEnergy.read(dim, x, y, z)` | `Map` or `null` | Reads `kind`, `energy`, `capacity`, `rate` for any Arc Energy block entity, plus `range`/`links` (pylon), `infusion`/`infusionAmount`/`infusionCapacity` (infuser), or `formed`/`running`/`status`/`buses`/`size` (multiblock controller). |
| `ArcEnergy.config(key)` | `Object` or `null` | Reads `"min_size"`, `"max_size"`, `"max_width"`, `"max_height"`, `"max_depth"`, `"validation_blocks_per_tick"`, `"overheat"`, or `"reduced_effects"`. |
| `ArcEnergy.infusions()` | `List<Map>` | Lists internal Arc Infuser buffer types (`id`, `item`, `yieldMb`). |
| `ArcEnergy.recipes(type)` | `List<Map>` | Summarizes loaded `"pulverizing"`, `"refining"`, or `"infusing"` recipes (`id`, `output`, `count`, `energy`, `time`, plus `infuse`/`amount` for `"infusing"`). |

### Event Payload

Listeners receive a `Map` with:
- `event`: `"form"`, `"link"`, or `"process"`
- `pos`: `[x, y, z]`
- `what`: block id (for `form`), `"pylon"` (for `link`), or output item id (for `process`)
- `amount`: coil count (`form`), link count (`link`), or output item count (`process`)

```js
// ModJS (startup_scripts/arc_energy_hooks.js or server_scripts/arc_energy_hooks.js)
ArcEnergy.on('process', (e) => {
  console.log(`Processed ${e.amount}x ${e.what} at ${e.pos}`)
})

const info = ArcEnergy.read('minecraft:overworld', 0, 64, 0)
if (info && info.kind === 'arc_infuser') {
  console.log(`Infuser buffer: ${info.infusionAmount}/${info.infusionCapacity} mB ${info.infusion}`)
}
```

## Custom Recipes (Datapacks, ModJS, KubeJS)

All machine recipes are standard datapack recipe types. Changes made via datapacks or script recipe events automatically sync to **BEI**, **JEI**, and **REI** on player join and `/reload`.

### `arc_energy:pulverizing` (1 input)

```json
{
  "type": "arc_energy:pulverizing",
  "ingredients": ["#c:ores/astrite"],
  "result": { "id": "arc_energy:astrite_dust", "count": 2 },
  "energy": 16000,
  "time": 80
}
```

### `arc_energy:refining` (2 inputs, either order)

```json
{
  "type": "arc_energy:refining",
  "ingredients": ["arc_energy:astrite_dust", "arc_energy:resonite_dust"],
  "result": { "id": "arc_energy:charged_arc_fuel_rod", "count": 1 },
  "energy": 40000,
  "time": 120
}
```

### `arc_energy:infusing` (base item + internal infusion buffer)

Valid `infuse` IDs: `"astrite"`, `"resonite"`, `"voltite"`, `"heliox"`, `"slag"` (each dust/crystal/prism/slag adds `400 mB`, buffer capacity `1,000 mB`).

```json
{
  "type": "arc_energy:infusing",
  "base": "minecraft:iron_ingot",
  "infuse": "astrite",
  "amount": 100,
  "result": { "id": "arc_energy:astrite_steel_ingot", "count": 1 },
  "energy": 20000,
  "time": 80
}
```

### ModJS / KubeJS `ServerEvents.recipes` Example

```js
ServerEvents.recipes((event) => {
  event.custom({
    type: 'arc_energy:infusing',
    base: 'minecraft:copper_ingot',
    infuse: 'resonite',
    amount: 100,
    result: { id: 'arc_energy:resonite_alloy_ingot', count: 1 },
    energy: 20000,
    time: 80,
  })
})
```
