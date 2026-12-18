package leaf.cosmere.surgebinding.common.fluids;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;

//water on top doesn't disturb cultivation's pool
public final class EmeraldPoolFluid
{
	private EmeraldPoolFluid()
	{
	}

	public static class Source extends BaseFlowingFluid.Source
	{
		public Source(Properties properties)
		{
			super(properties);
		}

		//fill whole block so that water above it doesn't leave a weird 2px gap
		@Override
		public float getOwnHeight(FluidState state)
		{
			return 1f;
		}

		@Override
		public boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid fluid, Direction direction)
		{
			return false;
		}
	}

	public static class Flowing extends BaseFlowingFluid.Flowing
	{
		public Flowing(Properties properties)
		{
			super(properties);
		}

		@Override
		public boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid fluid, Direction direction)
		{
			return false;
		}
	}
}
