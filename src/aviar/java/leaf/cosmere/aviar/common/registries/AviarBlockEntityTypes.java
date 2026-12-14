/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.aviar.common.registries;

import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.blocks.entities.AviarPerchBlockEntity;
import leaf.cosmere.common.registration.impl.BlockRegistryObject;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class AviarBlockEntityTypes
{
	public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
			DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Aviar.MODID);

	//every wood's perch
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AviarPerchBlockEntity>> PERCH =
			BLOCK_ENTITIES.register("aviar_perch", () -> BlockEntityType.Builder
					.of(AviarPerchBlockEntity::new, perchBlocks())
					.build(null));

	private static Block[] perchBlocks()
	{
		return AviarBlocks.PERCHES.values().stream()
				.map(BlockRegistryObject::getBlock)
				.toArray(Block[]::new);
	}
}
