package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.common.registration.impl.BlockEntityTypeDeferredRegister;
import leaf.cosmere.common.registration.impl.BlockEntityTypeRegistryObject;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.entities.HighstormBasketBlockEntity;
import leaf.cosmere.surgebinding.common.blocks.entities.OathgateLampBlockEntity;

public class SurgebindingBlockEntities
{
	public static final BlockEntityTypeDeferredRegister BLOCK_ENTITIES =
			new BlockEntityTypeDeferredRegister(Surgebinding.MODID);

	public static final BlockEntityTypeRegistryObject<OathgateLampBlockEntity> OATHGATE_LAMP =
			BLOCK_ENTITIES.register("oathgate_lamp", OathgateLampBlockEntity::new,
					SurgebindingBlocks.OATHGATE_LAMP::getBlock);

	public static final BlockEntityTypeRegistryObject<HighstormBasketBlockEntity> HIGHSTORM_BASKET =
			BLOCK_ENTITIES.register("highstorm_basket", HighstormBasketBlockEntity::new,
					SurgebindingBlocks.HIGHSTORM_BASKET::getBlock);
}
