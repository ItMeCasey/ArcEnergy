package com.itmecasey.arc_energy;

import com.itmecasey.arc_energy.item.GuideBookItem;
import com.itmecasey.arc_energy.item.LinkerItem;
import com.itmecasey.arc_energy.machine.ArcBlock;
import com.itmecasey.arc_energy.machine.MachineBlockEntity;
import com.itmecasey.arc_energy.multiblock.BusBlock;
import com.itmecasey.arc_energy.multiblock.BusBlockEntity;
import com.itmecasey.arc_energy.multiblock.ControllerBlock;
import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.itmecasey.arc_energy.multiblock.Part;
import com.itmecasey.arc_energy.multiblock.PartBlock;
import com.itmecasey.arc_energy.pylon.PylonBaseBlock;
import com.itmecasey.arc_energy.pylon.PylonBlock;
import com.itmecasey.arc_energy.pylon.PylonBlockEntity;
import com.itmecasey.arc_energy.recipe.MachineRecipe;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Every block and item. Only touch once the game has opened its registries. */
public final class ModContent {
    public static final String MODID = ModInfo.ID;

    public static final DataComponentType<GlobalPos> FROM = DataComponentType.<GlobalPos>builder()
            .persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC).build();

    public static final RecipeType<MachineRecipe> PULVERIZING = type("pulverizing");
    public static final RecipeType<MachineRecipe> REFINING = type("refining");
    public static final RecipeSerializer<MachineRecipe> PULVERIZING_SERIALIZER = MachineRecipe.serializer(false);
    public static final RecipeSerializer<MachineRecipe> REFINING_SERIALIZER = MachineRecipe.serializer(true);

    private static final Map<String, Block> BLOCKS = new LinkedHashMap<>();
    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();
    private static final Map<String, BlockEntityType<?>> TYPES = new HashMap<>();

    static {
        for (String ore : Names.ORES) {
            block(ore, new Block(props(ore).strength(4.5F, 3.0F).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE)));
        }
        block("arc_pulverizer", new ArcBlock(Kind.PULVERIZER, (p, s) -> new MachineBlockEntity(Kind.PULVERIZER, p, s),
                metal("arc_pulverizer").noOcclusion()));
        block("resonance_refiner", new ArcBlock(Kind.REFINER, (p, s) -> new MachineBlockEntity(Kind.REFINER, p, s),
                metal("resonance_refiner").noOcclusion()));
        for (Part part : Part.values()) {
            BlockBehaviour.Properties props = metal(part.id).noOcclusion();
            block(part.id, switch (part) {
                case BUS -> new BusBlock(props);
                case REACTOR, CAPACITOR -> new ControllerBlock(part, props);
                default -> new PartBlock(part, props);
            });
        }
        block("pylon_base", new PylonBaseBlock(metal("pylon_base").noOcclusion()));
        block("pylon_mast", new PylonBlock(metal("pylon_mast").noOcclusion()));
        block("pylon_crown", new PylonBlock(metal("pylon_crown").noOcclusion().lightLevel(s -> 10)));
        for (String name : Names.PLAIN_ITEMS) {
            ITEMS.put(name, new Item(itemProps(name)));
        }
        ITEMS.put("pylon_linker", new LinkerItem(itemProps("pylon_linker").stacksTo(1)));
        ITEMS.put("guide_book", new GuideBookItem(itemProps("guide_book").stacksTo(1)));
    }

    private ModContent() {
    }

    private static <T extends net.minecraft.world.item.crafting.Recipe<?>> RecipeType<T> type(String name) {
        return new RecipeType<>() {
            @Override
            public String toString() {
                return MODID + ":" + name;
            }
        };
    }

    private static void block(String name, Block block) {
        BLOCKS.put(name, block);
        ITEMS.put(name, new BlockItem(block, itemProps(name).useBlockDescriptionPrefix()));
    }

    private static BlockBehaviour.Properties props(String name) {
        return BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id(name)));
    }

    private static BlockBehaviour.Properties metal(String name) {
        return props(name).strength(3.5F, 6.0F).sound(SoundType.COPPER).requiresCorrectToolForDrops();
    }

    private static Item.Properties itemProps(String name) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(name)));
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    public static Map<String, Block> blocks() {
        return BLOCKS;
    }

    public static Map<String, Item> items() {
        return ITEMS;
    }

    @SuppressWarnings("unchecked")
    private static synchronized <T extends BlockEntity> BlockEntityType<T> entity(String name, java.util.function.BiFunction<net.minecraft.core.BlockPos, net.minecraft.world.level.block.state.BlockState, ? extends T> factory) {
        return (BlockEntityType<T>) TYPES.computeIfAbsent(name, n -> BarelyCoreRegistrations.blockEntityType(factory, BLOCKS.get(n)));
    }

    public static BlockEntityType<MachineBlockEntity> pulverizerType() {
        return entity("arc_pulverizer", (p, s) -> new MachineBlockEntity(Kind.PULVERIZER, p, s));
    }

    public static BlockEntityType<MachineBlockEntity> refinerType() {
        return entity("resonance_refiner", (p, s) -> new MachineBlockEntity(Kind.REFINER, p, s));
    }

    public static BlockEntityType<ControllerBlockEntity> reactorType() {
        return entity("reactor_controller", (p, s) -> new ControllerBlockEntity(Kind.REACTOR, p, s));
    }

    public static BlockEntityType<ControllerBlockEntity> capacitorType() {
        return entity("capacitor_controller", (p, s) -> new ControllerBlockEntity(Kind.CAPACITOR, p, s));
    }

    public static BlockEntityType<BusBlockEntity> busType() {
        return entity("matrix_bus", BusBlockEntity::new);
    }

    public static BlockEntityType<PylonBlockEntity> pylonType() {
        return entity("pylon_base", PylonBlockEntity::new);
    }

    public static Map<String, Supplier<BlockEntityType<?>>> types() {
        Map<String, Supplier<BlockEntityType<?>>> out = new LinkedHashMap<>();
        out.put("arc_pulverizer", ModContent::pulverizerType);
        out.put("resonance_refiner", ModContent::refinerType);
        out.put("reactor_controller", ModContent::reactorType);
        out.put("capacitor_controller", ModContent::capacitorType);
        out.put("matrix_bus", ModContent::busType);
        out.put("pylon_base", ModContent::pylonType);
        return out;
    }
}
