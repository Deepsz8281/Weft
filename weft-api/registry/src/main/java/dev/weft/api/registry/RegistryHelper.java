package dev.weft.api.registry;

import dev.weft.impl.registry.RegistryBootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;
import java.util.function.Function;

/** Registers built-in content during {@code ModInitializer.onInitialize}. These helpers do not synchronize registries over the network. */
public final class RegistryHelper {
    private RegistryHelper() {}

    /** Registers a plain block as {@code modId:path} and installs its block-state IDs. Supply fresh properties. */
    public static Block registerBlock(String modId, String path, BlockBehaviour.Properties properties) {
        return registerBlock(modId, path, Block::new, properties);
    }

    /** Registers a custom block, giving its factory properties with the correct registry key already set. */
    public static <B extends Block> B registerBlock(String modId, String path,
                                                     Function<BlockBehaviour.Properties, B> factory, BlockBehaviour.Properties properties) {
        var id = RegistryBootstrap.check(BuiltInRegistries.BLOCK, modId, path);
        B block = Registry.register(BuiltInRegistries.BLOCK, id, factory.apply(properties.setId(ResourceKey.create(Registries.BLOCK, id))));
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            Block.BLOCK_STATE_REGISTRY.add(state);
            state.initCache();
        }
        return block;
    }

    /** Registers a plain item as {@code modId:path}. Supply fresh properties. */
    public static Item registerItem(String modId, String path, Item.Properties properties) {
        return registerItem(modId, path, Item::new, properties);
    }

    /** Registers a custom item, giving its factory properties with the correct registry key already set. */
    public static <I extends Item> I registerItem(String modId, String path, Function<Item.Properties, I> factory, Item.Properties properties) {
        var id = RegistryBootstrap.check(BuiltInRegistries.ITEM, modId, path);
        return Registry.register(BuiltInRegistries.ITEM, id, factory.apply(properties.setId(ResourceKey.create(Registries.ITEM, id))));
    }

    /** Registers a block entity type for one or more already registered, distinct blocks. */
    public static <T extends BlockEntity> BlockEntityType<T> registerBlockEntityType(String modId, String path,
                                                                                    BlockEntityFactory<T> factory, Block... blocks) {
        var id = RegistryBootstrap.check(BuiltInRegistries.BLOCK_ENTITY_TYPE, modId, path);
        if (blocks.length == 0) throw new IllegalArgumentException(id + " needs at least one valid block");
        return Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, RegistryBootstrap.blockEntityType(factory, Set.of(blocks)));
    }

    /** Registers an entity type with the correct registry key. Attributes, renderers, and data migration are the mod's responsibility. */
    public static <T extends Entity> EntityType<T> registerEntityType(String modId, String path, EntityType.Builder<T> builder) {
        var id = RegistryBootstrap.check(BuiltInRegistries.ENTITY_TYPE, modId, path);
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, id, RegistryBootstrap.buildEntity(builder, ResourceKey.create(Registries.ENTITY_TYPE, id)));
    }

    /** Registers a variable-range sound event named {@code modId:path}. Audio and {@code sounds.json} belong in the mod's assets. */
    public static SoundEvent registerSoundEvent(String modId, String path) {
        var id = RegistryBootstrap.check(BuiltInRegistries.SOUND_EVENT, modId, path);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    /** Creates a block entity when vanilla places or loads its block. */
    @FunctionalInterface
    public interface BlockEntityFactory<T extends BlockEntity> {
        /** Returns a block entity for the supplied position and block state. */
        T create(BlockPos position, BlockState state);
    }
}
