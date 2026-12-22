package com.example.goldenredstone;

import java.util.function.Function;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

public class GoldenRedstone implements ModInitializer {
    public static final String ID = "goldenredstone";

    public static DataComponentType<GlobalPos> LINK;
    public static Block WALL_REDSTONE;
    public static Block GOLDEN_HOPPER;
    public static BlockEntityType<GoldenHopperBlockEntity> GOLDEN_HOPPER_ENTITY;

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(ID, name);
    }

    private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
        return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
    }

    private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties props) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props.setId(key)));
    }

    @Override
    public void onInitialize() {
        LINK = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("link"),
                DataComponentType.<GlobalPos>builder()
                        .persistent(GlobalPos.CODEC)
                        .networkSynchronized(GlobalPos.STREAM_CODEC)
                        .build());

        WALL_REDSTONE = block("wall_redstone", WallRedstoneBlock::new,
                BlockBehaviour.Properties.of().noCollision().instabreak());

        GOLDEN_HOPPER = block("golden_hopper", GoldenHopperBlock::new,
                BlockBehaviour.Properties.of().strength(3.0F, 4.8F).sound(SoundType.METAL).noOcclusion());
        item("golden_hopper", p -> new BlockItem(GOLDEN_HOPPER, p), new Item.Properties().useBlockDescriptionPrefix());

        item("linker", LinkerItem::new, new Item.Properties().stacksTo(1));

        GOLDEN_HOPPER_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("golden_hopper"),
                FabricBlockEntityTypeBuilder.create(GoldenHopperBlockEntity::new, GOLDEN_HOPPER).build());

        UseBlockCallback.EVENT.register(WallRedstoneBlock::tryPlace);
    }
}
