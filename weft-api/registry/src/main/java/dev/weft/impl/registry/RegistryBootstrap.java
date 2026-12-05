package dev.weft.impl.registry;

import dev.weft.api.registry.RegistryHelper.BlockEntityFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.lang.invoke.LambdaMetafactory;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Objects;
import java.util.Set;

public final class RegistryBootstrap {
    private static final ThreadLocal<ResourceKey<EntityType<?>>> BUILDING_ENTITY = new ThreadLocal<>();

    private RegistryBootstrap() {}

    public static boolean frozen(Registry<?> registry) {
        return ((RegistryState) (MappedRegistry<?>) registry).weft$isFrozen();
    }

    public static Identifier check(Registry<?> registry, String modId, String path) {
        var id = Identifier.fromNamespaceAndPath(modId, path);
        if (frozen(registry)) {
            throw new IllegalStateException("Mod '" + modId + "' cannot register " + id + " in " + registry.key().identifier()
                    + ": registry is frozen; register in onInitialize");
        }
        if (registry.containsKey(id)) {
            throw new IllegalArgumentException("Mod '" + modId + "' tried to register duplicate " + id + " in " + registry.key().identifier());
        }
        return id;
    }

    public static <T extends Entity> EntityType<T> buildEntity(EntityType.Builder<T> builder, ResourceKey<EntityType<?>> key) {
        var previous = BUILDING_ENTITY.get();
        BUILDING_ENTITY.set(key);
        try {
            return builder.build(key);
        } finally {
            if (previous == null) BUILDING_ENTITY.remove();
            else BUILDING_ENTITY.set(previous);
        }
    }

    public static boolean isWeftEntity(ResourceKey<EntityType<?>> key) {
        return key == BUILDING_ENTITY.get();
    }

    @SuppressWarnings("unchecked")
    public static <T extends BlockEntity> BlockEntityType<T> blockEntityType(BlockEntityFactory<T> factory, Set<Block> blocks) {
        try {
            return (BlockEntityType<T>) (BlockEntityType<?>) BlockEntityBridge.CONSTRUCT.invokeExact(Objects.requireNonNull(factory), blocks);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException("Cannot construct a Minecraft 26.1.2 block entity type", e);
        }
    }

    private static final class BlockEntityBridge {
        private static final MethodHandle CONSTRUCT = createConstructor();

        private static MethodHandle createConstructor() {
            // VERIFY: javap -classpath "$server" -p -c -s net.minecraft.world.level.block.entity.BlockEntityType 'net.minecraft.world.level.block.entity.BlockEntityType$BlockEntitySupplier'
            // Use the private vanilla SAM from its own package. Only setup uses lookup; entity creation uses a generated lambda.
            try {
                var owner = BlockEntityType.class;
                var lookup = MethodHandles.privateLookupIn(owner, MethodHandles.lookup());
                var supplier = lookup.findClass(owner.getName() + "$BlockEntitySupplier");
                var signature = MethodType.methodType(BlockEntity.class, BlockPos.class, BlockState.class);
                var factoryMethod = lookup.findVirtual(BlockEntityFactory.class, "create", signature);
                var makeSupplier = LambdaMetafactory.metafactory(lookup, "create", MethodType.methodType(supplier, BlockEntityFactory.class),
                        signature, factoryMethod, signature).getTarget();
                var constructor = lookup.findConstructor(owner, MethodType.methodType(void.class, supplier, Set.class));
                return MethodHandles.filterArguments(constructor, 0, makeSupplier);
            } catch (ReflectiveOperationException | java.lang.invoke.LambdaConversionException e) {
                throw new IllegalStateException("Minecraft 26.1.2 BlockEntityType constructor or supplier did not match", e);
            }
        }
    }
}
