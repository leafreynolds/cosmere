/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.aviar.common.registries;

import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.blocks.AviarPerchBlock;
import leaf.cosmere.common.registration.impl.BlockDeferredRegister;
import leaf.cosmere.common.registration.impl.BlockRegistryObject;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.state.properties.WoodType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class AviarBlocks
{
	public static final BlockDeferredRegister BLOCKS = new BlockDeferredRegister(Aviar.MODID);

	//the vanilla woods only for now
	public static final List<WoodType> PERCH_WOODS = List.of(
			WoodType.OAK,
			WoodType.SPRUCE,
			WoodType.BIRCH,
			WoodType.JUNGLE,
			WoodType.ACACIA,
			WoodType.DARK_OAK,
			WoodType.MANGROVE,
			WoodType.CHERRY,
			WoodType.BAMBOO,
			WoodType.CRIMSON,
			WoodType.WARPED);

	public static final Map<WoodType, BlockRegistryObject<AviarPerchBlock, BlockItem>> PERCHES =
			PERCH_WOODS.stream().collect(Collectors.toMap(
					Function.identity(),
					AviarBlocks::registerPerch,
					(a, b) -> a,
					LinkedHashMap::new));

	private static BlockRegistryObject<AviarPerchBlock, BlockItem> registerPerch(WoodType wood)
	{
		return BLOCKS.register(wood.name() + "_aviar_perch",
				() -> new AviarPerchBlock(AviarPerchBlock.properties(wood)));
	}
}
