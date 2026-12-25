package leaf.cosmere.surgebinding.common.fluids;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import org.jetbrains.annotations.Nullable;

public class ShadesmarBeadsBlock extends LiquidBlock
{
	public ShadesmarBeadsBlock(FlowingFluid fluid, Properties properties)
	{
		super(fluid, properties);
	}

	//no picking up beads in a bucket
	@Override
	public ItemStack pickupBlock(@Nullable Player player, LevelAccessor level, BlockPos pos, BlockState state)
	{
		return ItemStack.EMPTY;
	}
}
