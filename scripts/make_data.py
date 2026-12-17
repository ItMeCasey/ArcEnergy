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
    # crafting
    shaped("arc_pulverizer", ["IPI", "CFC", "III"], {"I": "minecraft:iron_ingot", "P": "minecraft:piston", "C": "minecraft:copper_ingot", "F": "minecraft:furnace"}, "arc_pulverizer")
    shaped("resonance_refiner", ["IGI", "RFA", "III"], {"I": "minecraft:iron_ingot", "G": "minecraft:glass", "R": "minecraft:redstone", "F": "minecraft:blast_furnace", "A": "astrite_dust"}, "resonance_refiner")
    shaped("reactor_casing", ["III", "ICI", "III"], {"I": "minecraft:iron_ingot", "C": "minecraft:copper_ingot"}, "reactor_casing", 4)
    shaped("arc_glass", ["IGI", "GGG", "IGI"], {"I": "minecraft:iron_ingot", "G": "minecraft:glass"}, "arc_glass", 4)
    shaped("coil_core", ["CRC", "RDR", "CRC"], {"C": "minecraft:copper_ingot", "R": "minecraft:redstone", "D": "astrite_dust"}, "coil_core", 2)
    shaped("stabilizer_frame", ["IRI", "RGR", "IRI"], {"I": "minecraft:iron_ingot", "R": "resonite_dust", "G": "minecraft:glass"}, "stabilizer_frame", 2)
    shaped("matrix_bus", ["ICI", "CRC", "ICI"], {"I": "minecraft:iron_ingot", "C": "minecraft:copper_ingot", "R": "minecraft:redstone_block"}, "matrix_bus")
    shaped("reactor_controller", ["CDC", "DOD", "CBC"], {"C": "reactor_casing", "D": "minecraft:diamond", "O": "coil_core", "B": "matrix_bus"}, "reactor_controller")
    shaped("capacitor_controller", ["CDC", "DOD", "CBC"], {"C": "reactor_casing", "D": "minecraft:gold_ingot", "O": "coil_core", "B": "matrix_bus"}, "capacitor_controller")
    shaped("pylon_base", ["ICI", "CMC", "III"], {"I": "minecraft:iron_ingot", "C": "minecraft:copper_ingot", "M": "matrix_bus"}, "pylon_base")
    shaped("pylon_mast", ["ICI", "ICI", "ICI"], {"I": "minecraft:iron_ingot", "C": "minecraft:copper_ingot"}, "pylon_mast", 2)
    shaped("pylon_crown", ["ICI", "DOD", "III"], {"I": "minecraft:iron_ingot", "C": "minecraft:amethyst_shard", "D": "minecraft:diamond", "O": "coil_core"}, "pylon_crown")
    shaped("pylon_linker", ["  D", " C ", "I  "], {"D": "resonite_dust", "C": "minecraft:copper_ingot", "I": "minecraft:iron_ingot"}, "pylon_linker")
    shapeless("guide_book", ["minecraft:book", "astrite_dust"], "guide_book")

    # machines
    machine("pulverizing", "astrite_dust_from_ore", ["astrite_ore"], "astrite_dust", 2, 20000, 100)
    machine("pulverizing", "resonite_dust_from_ore", ["resonite_ore"], "resonite_dust", 2, 20000, 100)
    machine("pulverizing", "astrite_dust_from_slag", ["depleted_resonance_slag"], "astrite_dust", 1, 10000, 60)
    machine("refining", "charged_arc_fuel_rod", ["astrite_dust", "resonite_dust"], "charged_arc_fuel_rod", 1, 100000, 200)
    machine("refining", "resonite_dust_from_slag", ["depleted_resonance_slag", "astrite_dust"], "resonite_dust", 1, 60000, 120)

    # drops
    for name in ("astrite_ore", "resonite_ore", "arc_pulverizer", "resonance_refiner", "reactor_casing", "arc_glass", "coil_core",
                 "stabilizer_frame", "matrix_bus", "reactor_controller", "capacitor_controller", "pylon_base", "pylon_mast", "pylon_crown"):
        block_loot(name)
    block_loot("voltite_ore", "voltite_crystal", fortune=True, count=(1, 2))
    block_loot("heliox_ore", "heliox_prism", fortune=True, count=(1, 2))

    # mining
    blocks = ["astrite_ore", "resonite_ore", "voltite_ore", "heliox_ore", "arc_pulverizer", "resonance_refiner", "reactor_casing", "arc_glass",
              "coil_core", "stabilizer_frame", "matrix_bus", "reactor_controller", "capacitor_controller", "pylon_base", "pylon_mast", "pylon_crown"]
    write({"values": [f"{MOD}:{b}" for b in blocks]}, "minecraft", "tags", "block", "mineable", "pickaxe.json")
    write({"values": [f"{MOD}:{b}" for b in blocks]}, "minecraft", "tags", "block", "needs_iron_tool.json")

    # ore generation: deep, rare, all in the overworld
    ores = {"astrite_ore": (6, 8, -64, 16), "resonite_ore": (5, 7, -64, 0), "voltite_ore": (3, 4, -64, -16), "heliox_ore": (3, 4, -64, -24)}
    features = []
    for name, (size, count, low, high) in ores.items():
        write({"type": "minecraft:ore", "size": size, "discard_chance_on_air_exposure": 0.0, "targets": [
                  {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:stone_ore_replaceables"}, "state": {"id": f"{MOD}:{name}"}},
                  {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:deepslate_ore_replaceables"}, "state": {"id": f"{MOD}:{name}"}}]},
              MOD, "worldgen", "feature", name + ".json")
        write({"feature": f"{MOD}:{name}", "placement": [
            {"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
            {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": {"absolute": low}, "max_inclusive": {"absolute": high}}},
            {"type": "minecraft:biome"}]}, MOD, "worldgen", "placed_feature", name + ".json")
        features.append(f"{MOD}:{name}")
    write({"type": "neoforge:add_features", "biomes": "#minecraft:is_overworld", "features": features, "step": "underground_ores"},
          MOD, "neoforge", "biome_modifier", "ores.json")

    lang()


def lang():
    names = {
        "astrite_ore": "Astrite Ore", "resonite_ore": "Resonite Ore", "voltite_ore": "Voltite Ore", "heliox_ore": "Heliox Ore",
        "arc_pulverizer": "Arc Pulverizer", "resonance_refiner": "Resonance Refiner", "reactor_casing": "Reactor Casing",
        "arc_glass": "Arc Glass", "coil_core": "Coil Core", "stabilizer_frame": "Stabilizer Frame", "matrix_bus": "Matrix Bus",
        "reactor_controller": "Reactor Controller", "capacitor_controller": "Capacitor Controller", "pylon_base": "Pylon Base",
        "pylon_mast": "Pylon Mast", "pylon_crown": "Pylon Crown", "astrite_dust": "Astrite Dust", "resonite_dust": "Resonite Dust",
        "charged_arc_fuel_rod": "Charged Arc Fuel Rod", "voltite_crystal": "Voltite Crystal", "heliox_prism": "Heliox Prism",
        "depleted_resonance_slag": "Depleted Resonance Slag", "pylon_linker": "Pylon Linker", "guide_book": "Arc Energy Guide",
    }
    out = {}
    for k, v in names.items():
        out[f"block.{MOD}.{k}" if k in blocks_set() else f"item.{MOD}.{k}"] = v
    out["itemGroup.arc_energy"] = "Arc Energy"
    for key, text in {
        "gui.arc_energy.energy": "Energy", "gui.arc_energy.capacity": "Capacity", "gui.arc_energy.rate": "%s FE/t",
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
        "jei.arc_energy.pulverizing": "Pulverizing", "jei.arc_energy.refining": "Refining",
        "config.arc_energy.overheat": "Overheat", "gui.arc_energy.guide": "Arc Energy Guide", "gui.arc_energy.previous": "Previous",
        "gui.arc_energy.next": "Next",
    }.items():
        out[key] = text
    book(out)
    path = os.path.join(RES, "assets", MOD, "lang", "en_us.json")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", newline="\n") as f:
        json.dump(out, f, indent=2, ensure_ascii=False)
        f.write("\n")


def blocks_set():
    return {"astrite_ore", "resonite_ore", "voltite_ore", "heliox_ore", "arc_pulverizer", "resonance_refiner", "reactor_casing", "arc_glass",
            "coil_core", "stabilizer_frame", "matrix_bus", "reactor_controller", "capacitor_controller", "pylon_base", "pylon_mast", "pylon_crown"}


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
        ("Building one", "A reactor is a box of casing, glass and buses, 3 blocks to 64 on a side, with one Reactor Controller in the shell."),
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
        ("Linking", "Sneak and use a Pylon Linker on a pylon to pick it, then sneak and use it on another pylon or any FE block."),
        ("Numbers", "Bare: 12 blocks, 50,000 FE/t, 3,000,000 FE, 1 link. Tier V: 64 blocks, 250,000 FE/t, 100,000,000 FE, 6 links."),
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
