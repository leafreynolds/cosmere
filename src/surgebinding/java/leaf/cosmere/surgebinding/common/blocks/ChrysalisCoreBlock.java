package leaf.cosmere.surgebinding.common.blocks;

import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;

import java.util.List;

//harvest gemheart for uncut gem
public class ChrysalisCoreBlock extends Block
{
	public ChrysalisCoreBlock(Properties properties)
	{
		super(properties);
	}

	//one large gemheart of any kind
	public static ItemStack gemheart(RandomSource random)
	{
		final Roshar.Gemstone type = EnumUtils.GEMSTONE_TYPES[random.nextInt(EnumUtils.GEMSTONE_TYPES.length)];
		return new ItemStack(SurgebindingItems.uncut(Roshar.GemSize.LARGE, type).get());
	}

	//no fortune doubling
	@Override
	protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params)
	{
		return List.of(gemheart(params.getLevel().getRandom()));
	}
}
