"""Makes the datapack side of Arc Energy: recipes, loot tables, tags, ore generation and the language file.

Run: python scripts/make_data.py
Every recipe, drop table and ore is plain datapack JSON, so datapacks and KubeJS can change or remove any of it.
"""
import json
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
RES = os.path.join(ROOT, "version-26.3", "src", "main", "resources")
DATA = os.path.join(RES, "data")
MOD = "arc_energy"


def write(obj, *path):
    full = os.path.join(DATA, *path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def item(name):
    return name if ":" in name else f"{MOD}:{name}"


def shaped(name, pattern, key, result, count=1):
    write({"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
           "key": {k: item(v) for k, v in key.items()}, "result": {"id": item(result), "count": count}}, MOD, "recipe", name + ".json")


def shapeless(name, ingredients, result):
    write({"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [item(i) for i in ingredients],
           "result": {"id": item(result)}}, MOD, "recipe", name + ".json")


def machine(kind, name, ingredients, result, count, energy, time):
    write({"type": f"{MOD}:{kind}", "ingredients": [item(i) for i in ingredients], "result": {"id": item(result), "count": count},
           "energy": energy, "time": time}, MOD, "recipe", name + ".json")


def infusing(name, base, infuse, amount, result, count, energy, time):
    write({"type": f"{MOD}:infusing", "base": item(base), "infuse": infuse, "amount": amount,
           "result": {"id": item(result), "count": count}, "energy": energy, "time": time}, MOD, "recipe", name + ".json")


def block_loot(name, drop=None, fortune=False, count=None):
    """26.x loot format: an entry has `condition` and `modifier`, and conditions say `type`."""
    entry = {"type": "minecraft:item", "name": item(drop or name)}
    funcs = []
    if count:
        funcs.append({"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": count[0], "max": count[1]}})
    if fortune:
        funcs.append({"type": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"})
    funcs.append({"type": "minecraft:explosion_decay"})
    if funcs:
        entry["modifier"] = {"type": "minecraft:sequence", "functions": funcs}
    pool = {"rolls": 1, "bonus_rolls": 0, "entries": [entry], "condition": {"type": "minecraft:survives_explosion"}}
    if fortune:
        silk = {"type": "minecraft:item", "name": item(name), "condition": {"type": "minecraft:match_tool", "predicate": {
            "predicates": {"minecraft:enchantments": [{"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}}
        pool["entries"] = [{"type": "minecraft:alternatives", "children": [silk, entry]}]
    else:
        entry.pop("modifier")
    write({"type": "minecraft:block", "pools": [pool], "random_sequence": f"{MOD}:blocks/{name}"}, MOD, "loot_table", "blocks", name + ".json")


def main():
    # crafting (near-endgame progression: Obsidian/Diamond -> Infuser -> Tiered Alloys -> Reactor -> Slag -> Netherite Arcsteel -> Capacitor/Substation/Pylons)
    shaped("arc_pulverizer", ["ODO", "PFP", "ORO"], {"O": "minecraft:obsidian", "D": "minecraft:diamond", "P": "minecraft:piston", "F": "minecraft:blast_furnace", "R": "minecraft:redstone_block"}, "arc_pulverizer")
    shaped("arc_infuser", ["OCO", "BFA", "ODO"], {"O": "minecraft:obsidian", "C": "minecraft:copper_block", "B": "minecraft:blaze_rod", "F": "minecraft:blast_furnace", "A": "astrite_dust", "D": "minecraft:diamond"}, "arc_infuser")
    shaped("resonance_refiner", ["AGA", "EFR", "ODO"], {"A": "astrite_steel_ingot", "G": "arc_glass", "E": "minecraft:ender_eye", "F": "minecraft:blast_furnace", "R": "resonite_alloy_ingot", "O": "minecraft:obsidian", "D": "minecraft:diamond"}, "resonance_refiner")
    shaped("empty_arc_fuel_rod", [" A ", "AGA", " A "], {"A": "astrite_steel_ingot", "G": "arc_glass"}, "empty_arc_fuel_rod")
    shaped("reactor_casing", ["OAO", "AIA", "OAO"], {"O": "minecraft:obsidian", "A": "astrite_steel_ingot", "I": "minecraft:iron_block"}, "reactor_casing", 2)
    shaped("arc_glass", ["AGA", "GDG", "AGA"], {"A": "astrite_steel_ingot", "G": "minecraft:glass", "D": "minecraft:diamond"}, "arc_glass", 2)
    shaped("coil_core", ["CRC", "RBR", "CRC"], {"C": "resonite_alloy_ingot", "R": "minecraft:redstone_block", "B": "minecraft:copper_block"}, "coil_core", 1)
    shaped("stabilizer_frame", ["OVO", "VGV", "OVO"], {"O": "minecraft:obsidian", "V": "voltite_alloy_ingot", "G": "arc_glass"}, "stabilizer_frame", 1)
    shaped("matrix_bus", ["AVA", "CRC", "AVA"], {"A": "astrite_steel_ingot", "V": "voltite_alloy_ingot", "C": "resonite_alloy_ingot", "R": "minecraft:redstone_block"}, "matrix_bus", 1)
    shaped("reactor_controller", ["CHC", "HNH", "CBC"], {"C": "reactor_casing", "H": "heliox_alloy_ingot", "N": "minecraft:nether_star", "B": "matrix_bus"}, "reactor_controller")
    shaped("capacitor_controller", ["CSC", "SOS", "CBC"], {"C": "reactor_casing", "S": "arcsteel_ingot", "O": "coil_core", "B": "matrix_bus"}, "capacitor_controller")
    shaped("substation_controller", ["CLC", "SOS", "HBH"], {"C": "reactor_casing", "L": "minecraft:lightning_rod", "S": "arcsteel_ingot", "O": "coil_core", "H": "heliox_alloy_ingot", "B": "matrix_bus"}, "substation_controller")
    shaped("pylon_base", ["SCS", "CMC", "SSS"], {"S": "arcsteel_ingot", "C": "resonite_alloy_ingot", "M": "matrix_bus"}, "pylon_base")
    shaped("pylon_mast", ["ACA", "ACA", "ACA"], {"A": "astrite_steel_ingot", "C": "resonite_alloy_ingot"}, "pylon_mast", 2)
    shaped("pylon_crown", ["SHS", "HEH", "CSC"], {"S": "arcsteel_ingot", "H": "heliox_alloy_ingot", "E": "minecraft:end_rod", "C": "coil_core"}, "pylon_crown")
    shaped("pylon_linker", ["  H", " C ", "A  "], {"H": "heliox_alloy_ingot", "C": "resonite_alloy_ingot", "A": "astrite_steel_ingot"}, "pylon_linker")
    shapeless("guide_book", ["minecraft:book", "astrite_dust"], "guide_book")

    # machines
    machine("pulverizing", "astrite_dust_from_ore", ["#c:ores/astrite"], "astrite_dust", 2, 20000, 100)
    machine("pulverizing", "resonite_dust_from_ore", ["#c:ores/resonite"], "resonite_dust", 2, 20000, 100)
    machine("pulverizing", "astrite_dust_from_slag", ["depleted_resonance_slag"], "astrite_dust", 1, 10000, 60)
    machine("refining", "charged_arc_fuel_rod", ["empty_arc_fuel_rod", "resonite_dust"], "charged_arc_fuel_rod", 1, 250000, 240)
    machine("refining", "resonite_dust_from_slag", ["depleted_resonance_slag", "astrite_dust"], "resonite_dust", 1, 60000, 120)

    # infusing (tiered alloy ladder; internal buffer: 400 mB per dust/crystal/prism/slag)
    infusing("astrite_steel_ingot", "minecraft:iron_ingot", "astrite", 200, "astrite_steel_ingot", 1, 50000, 100)
    infusing("resonite_alloy_ingot", "minecraft:copper_ingot", "resonite", 200, "resonite_alloy_ingot", 1, 50000, 100)
    infusing("voltite_alloy_ingot", "astrite_steel_ingot", "voltite", 400, "voltite_alloy_ingot", 1, 100000, 140)
    infusing("heliox_alloy_ingot", "resonite_alloy_ingot", "heliox", 400, "heliox_alloy_ingot", 1, 100000, 140)
    infusing("arcsteel_ingot", "minecraft:netherite_ingot", "slag", 400, "arcsteel_ingot", 1, 250000, 200)
    infusing("arc_glass_infused", "minecraft:glass", "astrite", 200, "arc_glass", 2, 40000, 80)

    # drops (stone & deepslate astrite/resonite self-drops are generated by Barely Core MaterialData)
    for name in ("arc_pulverizer", "resonance_refiner", "arc_infuser", "reactor_casing", "arc_glass", "coil_core",
                 "stabilizer_frame", "matrix_bus", "reactor_controller", "capacitor_controller", "substation_controller", "pylon_base", "pylon_mast", "pylon_crown"):
        block_loot(name)
    block_loot("voltite_ore", "voltite_crystal", fortune=True, count=(1, 2))
    block_loot("deepslate_voltite_ore", "voltite_crystal", fortune=True, count=(1, 2))
    block_loot("heliox_ore", "heliox_prism", fortune=True, count=(1, 2))
    block_loot("deepslate_heliox_ore", "heliox_prism", fortune=True, count=(1, 2))

    # mining
    blocks = ["astrite_ore", "resonite_ore", "voltite_ore", "heliox_ore",
              "deepslate_astrite_ore", "deepslate_resonite_ore", "deepslate_voltite_ore", "deepslate_heliox_ore",
              "arc_pulverizer", "resonance_refiner", "arc_infuser", "reactor_casing", "arc_glass",
              "coil_core", "stabilizer_frame", "matrix_bus", "reactor_controller", "capacitor_controller", "substation_controller", "pylon_base", "pylon_mast", "pylon_crown"]
    write({"values": [f"{MOD}:{b}" for b in blocks]}, "minecraft", "tags", "block", "mineable", "pickaxe.json")
    write({"values": [f"{MOD}:{b}" for b in blocks]}, "minecraft", "tags", "block", "needs_diamond_tool.json")

    # Ore worldgen is owned by Barely Core OreWorldgen via ./gradlew generateMaterials.

    lang()


def lang():
    names = {
        "astrite_ore": "Astrite Ore", "resonite_ore": "Resonite Ore", "voltite_ore": "Voltite Ore", "heliox_ore": "Heliox Ore",
        "deepslate_astrite_ore": "Deepslate Astrite Ore", "deepslate_resonite_ore": "Deepslate Resonite Ore",
        "deepslate_voltite_ore": "Deepslate Voltite Ore", "deepslate_heliox_ore": "Deepslate Heliox Ore",
        "arc_pulverizer": "Arc Pulverizer", "resonance_refiner": "Resonance Refiner", "arc_infuser": "Arc Infuser", "reactor_casing": "Reactor Casing",
        "arc_glass": "Arc Glass", "coil_core": "Coil Core", "stabilizer_frame": "Stabilizer Frame", "matrix_bus": "Matrix Bus",
        "reactor_controller": "Reactor Controller", "capacitor_controller": "Capacitor Controller", "substation_controller": "Substation Controller", "pylon_base": "Pylon Base",
        "pylon_mast": "Pylon Mast", "pylon_crown": "Pylon Crown", "astrite_dust": "Astrite Dust", "resonite_dust": "Resonite Dust",
        "empty_arc_fuel_rod": "Empty Arc Fuel Rod", "charged_arc_fuel_rod": "Charged Arc Fuel Rod", "voltite_crystal": "Voltite Crystal", "heliox_prism": "Heliox Prism",
        "depleted_resonance_slag": "Depleted Resonance Slag", "pylon_linker": "Pylon Linker", "guide_book": "Arc Energy Guide",
        "astrite_steel_ingot": "Astrite Steel Ingot", "resonite_alloy_ingot": "Resonant Copper Ingot",
        "voltite_alloy_ingot": "Voltite Alloy Ingot", "heliox_alloy_ingot": "Heliox Alloy Ingot", "arcsteel_ingot": "Arcsteel Ingot",
    }
    out = {}
    for k, v in names.items():
        out[f"block.{MOD}.{k}" if k in blocks_set() else f"item.{MOD}.{k}"] = v
    out["itemGroup.arc_energy"] = "Arc Energy"
    for key, text in {
        "gui.arc_energy.energy": "Energy", "gui.arc_energy.capacity": "Capacity", "gui.arc_energy.rate": "%s FE/t",
        "gui.arc_energy.rate_label": "Rate", "gui.arc_energy.size_label": "Size",
        "gui.arc_energy.range_label": "Range", "gui.arc_energy.links_label": "Links",
        "gui.arc_energy.charge_label": "Charge", "gui.arc_energy.buffer_label": "Buffer",
        "gui.arc_energy.inputs": "Inputs", "gui.arc_energy.blocks": "%s blocks",
        "gui.arc_energy.links_value": "%s / %s",
        "gui.arc_energy.input": "Input", "gui.arc_energy.output": "Output", "gui.arc_energy.heat": "Heat",
        "gui.arc_energy.fuel": "Fuel", "gui.arc_energy.progress": "Progress", "gui.arc_energy.size": "%s x %s x %s",
        "gui.arc_energy.range": "Range %s", "gui.arc_energy.links": "Links %s of %s", "gui.arc_energy.catalyst": "Catalysts",
        "status.arc_energy.0": "Formed", "status.arc_energy.1": "Checking", "status.arc_energy.2": "Wrong size",
        "status.arc_energy.3": "Gap in the shell", "status.arc_energy.4": "Wrong block inside", "status.arc_energy.5": "One controller only",
        "status.arc_energy.6": "No coil core", "status.arc_energy.7": "No matrix bus", "status.arc_energy.8": "Overheated",
        "status.arc_energy.9": "Incomplete",
        "message.arc_energy.selected": "Pylon selected", "message.arc_energy.linked": "Linked", "message.arc_energy.unlinked": "Unlinked",
        "message.arc_energy.too_far": "Out of range", "message.arc_energy.no_free_link": "No free link", "message.arc_energy.cleared": "Selection cleared",
        "chip.arc_energy.range": "Range", "chip.arc_energy.speed": "Speed", "chip.arc_energy.capacity": "Capacity",
        "chip.arc_energy.efficiency": "Efficiency", "chip.arc_energy.parallel": "Parallel",
        "info.arc_energy.formed": "Formed", "info.arc_energy.loose": "Not formed",
        "jei.arc_energy.pulverizing": "Pulverizing", "jei.arc_energy.refining": "Refining", "jei.arc_energy.infusing": "Infusing",
        "jei.arc_energy.reactor_fuel": "Arc Reactor",
        "jei.arc_energy.energy_time": "%s FE  •  %ss",
        "jei.arc_energy.infuse_info": "%s mB %s  •  %s FE",
        "jei.arc_energy.infuse_yield": "1 item = %s mB  •  %ss",
        "jei.arc_energy.reactor.rod.1": "6k units • 2.5k FE/t per coil",
        "jei.arc_energy.reactor.rod.2": "Makes 1 Depleted Resonance Slag",
        "jei.arc_energy.reactor.voltite.1": "Voltite: -30% burn, -20% heat",
        "jei.arc_energy.reactor.voltite.2": "Lasts 30 min (36,000 ticks)",
        "jei.arc_energy.reactor.heliox.1": "Heliox: +75% FE/t, +45% heat",
        "jei.arc_energy.reactor.heliox.2": "Lasts 30 min (36,000 ticks)",
        "gui.arc_energy.infuse": "Infuse", "gui.arc_energy.dump": "Dump",
        "gui.arc_energy.infusion.astrite": "Astrite", "gui.arc_energy.infusion.resonite": "Resonite",
        "gui.arc_energy.infusion.voltite": "Voltite", "gui.arc_energy.infusion.heliox": "Heliox",
        "gui.arc_energy.infusion.slag": "Slag",
        "gui.arc_energy.chip.speed": "Increases processing and transfer speed",
        "gui.arc_energy.chip.efficiency": "Reduces FE cost and pylon distance loss",
        "gui.arc_energy.chip.capacity": "Increases internal FE buffer capacity",
        "gui.arc_energy.chip.range": "Extends pylon crown-to-crown link range",
        "gui.arc_energy.chip.parallel": "Adds extra simultaneous pylon links",
        "gui.arc_energy.chip.max": "Stack up to 5 (Tier I-V)",
        "gui.arc_energy.slot.fuel": "Charged Arc Fuel Rod",
        "gui.arc_energy.slot.voltite": "Voltite Crystal (lower heat & fuel burn)",
        "gui.arc_energy.slot.heliox": "Heliox Prism (1.75x output, higher heat)",
        "gui.arc_energy.slot.slag": "Depleted Resonance Slag output",
        "gui.arc_energy.slot.infuse": "Infusion Input",
        "gui.arc_energy.slot.infuse_items": "Astrite Dust, Resonite Dust, Voltite Crystal, Heliox Prism, or Slag",
        "gui.arc_energy.slot.infuse_base": "Base Ingot or Glass",
        "gui.arc_energy.slot.pulverize_in": "Ore or Slag input",
        "gui.arc_energy.slot.refine_in": "Refining ingredient",
        "gui.arc_energy.slot.output": "Output",
        "config.arc_energy.overheat": "Overheat", "config.arc_energy.reduced_effects": "Reduced Effects", "gui.arc_energy.guide": "Arc Energy Guide", "gui.arc_energy.previous": "Previous",
        "gui.arc_energy.next": "Next",
        "gui.arc_energy.blueprint.title": "Builder Helper",
        "gui.arc_energy.blueprint.show": "Show Guide",
        "gui.arc_energy.blueprint.all_layers": "All Layers",
        "gui.arc_energy.blueprint.dimensions": "Dimensions",
        "gui.arc_energy.blueprint.presets": "Presets",
        "gui.arc_energy.blueprint.materials": "Materials",
        "gui.arc_energy.blueprint.width": "Width",
        "gui.arc_energy.blueprint.height": "Height",
        "gui.arc_energy.blueprint.depth": "Depth",
        "gui.arc_energy.blueprint.new": "Switch to Blueprint",
        "gui.arc_energy.blueprint.layer": "Layer %s / %s",
        "gui.arc_energy.blueprint.full_view": "All Layers (%s×%s×%s)",
        "gui.arc_energy.blueprint.repair_missing": "Repair Mode — %s missing",
        "gui.arc_energy.blueprint.repair_wrong": "Repair Mode — %s missing, %s wrong",
        "gui.arc_energy.blueprint.hint": "Ghosts update live as you build.",
        "gui.arc_energy.blueprint.mat.casing": "Casing",
        "gui.arc_energy.blueprint.mat.glass": "Glass",
        "gui.arc_energy.blueprint.mat.bus": "Bus",
        "gui.arc_energy.blueprint.mat.coil": "Coil",
        "gui.arc_energy.blueprint.mat.frame": "Frame",
    }.items():
        out[key] = text
    book(out)
    path = os.path.join(RES, "assets", MOD, "lang", "en_us.json")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", newline="\n") as f:
        json.dump(out, f, indent=2, ensure_ascii=False)
        f.write("\n")


def blocks_set():
    return {"astrite_ore", "resonite_ore", "voltite_ore", "heliox_ore",
            "deepslate_astrite_ore", "deepslate_resonite_ore", "deepslate_voltite_ore", "deepslate_heliox_ore",
            "arc_pulverizer", "resonance_refiner", "arc_infuser", "reactor_casing", "arc_glass",
            "coil_core", "stabilizer_frame", "matrix_bus", "reactor_controller", "capacitor_controller", "substation_controller", "pylon_base", "pylon_mast", "pylon_crown"}


CHAPTERS = [
    ("start", "Start", "astrite_ore", [
        ("What it is", "Arc Energy is near-endgame power. Reactors make FE, capacitors store it and pylons carry it across the world."),
        ("Where to begin", "Mine the four ores deep underground. Grind and refine them into Charged Arc Fuel Rods."),
    ]),
    ("fuel", "Fuel", "charged_arc_fuel_rod", [
        ("Ores", "Astrite and Resonite ores are ground to dust in the Arc Pulverizer. Voltite and Heliox drop crystals."),
        ("Fuel rods", "The Resonance Refiner turns one Astrite Dust and one Resonite Dust into a Charged Arc Fuel Rod."),
        ("Slag", "A burnt rod leaves Depleted Resonance Slag. Both machines turn it back into dust."),
        ("Machine chips", "Both machines take Arc Driller Speed, Efficiency and Capacity chips. The number of chips in a slot is its tier."),
    ]),
    ("reactor", "Reactor", "reactor_controller", [
        ("Building one", "A reactor is a box of casing, glass and buses with odd width and depth, from 5 x 5 x 5 up to 64 on a side, with one Reactor Controller in the shell."),
        ("Inside", "The inside holds only Coil Cores and Stabilizer Frames. Coils make power and heat. Frames cool and save fuel."),
        ("Catalysts", "Voltite burns less fuel and runs cooler. Heliox gives 1.75 times the power and runs hotter. Each lasts 30 minutes."),
        ("Output", "Matrix Buses are the FE ports. Power leaves through any bus into the blocks next to it."),
        ("Overheating", "At full heat the reactor shuts down until it cools. The config can make it throttle or melt down instead."),
    ]),
    ("capacitor", "Capacitor", "capacitor_controller", [
        ("Building one", "A capacitor is built like a reactor around a Capacitor Controller. Every Coil Core holds 50 million FE, more in a big box."),
        ("Buses", "Using a Matrix Bus switches it between input and output."),
    ]),
    ("pylon", "Pylons", "pylon_crown", [
        ("Building one", "Stack a Pylon Base, 1 to 14 Pylon Masts and a Pylon Crown. The height is only looks."),
        ("Chips", "Arc Driller chips in the base set everything: Range, Speed, Capacity, Efficiency and Parallel."),
        ("Linking", "Sneak and use a Pylon Linker on a pylon to pick it, then sneak and use it on another pylon or any FE block. Power flows whichever way it is needed."),
        ("Numbers", "Bare: 12 blocks, 50,000 FE/t, 3,000,000 FE, 1 link. Tier V: 64 blocks, 250,000 FE/t, 100,000,000 FE, 6 links."),
    ]),
    ("substation", "Substation", "substation_controller", [
        ("Building one", "A substation is a compact transformer box from 2 x 2 x 2 up to 4 x 4 x 4 around a Substation Controller with at least one Matrix Bus. Coil Cores inside raise its buffer and bus output rate."),
        ("Power flow", "Link any Pylon to any block of a formed substation. Power lands on its roof arrester, fills its transfer buffer and pushes out through every Matrix Bus into pipes, cables and machines."),
    ]),
    ("recipes", "Recipes", "guide_book", []),
]


def book(out):
    for key, label, icon, pages in CHAPTERS:
        out[f"book.{MOD}.chapter.{key}"] = label
        for i, (title, text) in enumerate(pages):
            out[f"book.{MOD}.{key}.{i}.title"] = title
            out[f"book.{MOD}.{key}.{i}"] = text


if __name__ == "__main__":
    main()
