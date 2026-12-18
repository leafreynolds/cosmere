package leaf.cosmere.common.registration.impl;

import leaf.cosmere.common.registration.WrappedDeferredRegister;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.function.Supplier;

public class BlockEntityTypeDeferredRegister extends WrappedDeferredRegister<BlockEntityType<?>>
{
	public BlockEntityTypeDeferredRegister(String modid)
	{
		super(modid, Registries.BLOCK_ENTITY_TYPE);
	}

	public <BE extends BlockEntity> BlockEntityTypeRegistryObject<BE> register(String name,
			Supplier<? extends BlockEntityType<BE>> sup)
	{
		return register(name, sup, BlockEntityTypeRegistryObject::new);
	}

	public <BE extends BlockEntity> BlockEntityTypeRegistryObject<BE> register(String name,
			BlockEntityType.BlockEntitySupplier<BE> factory, Supplier<? extends Block> block)
	{
		return register(name, () -> BlockEntityType.Builder.of(factory, block.get()).build(null));
	}
}
