package leaf.cosmere.surgebinding.common.highstorm;

import leaf.cosmere.surgebinding.common.capabilities.world.IRoshar;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

//what the storm tears off one column
public final class HighstormWorldDamage
{
	private static final double PLANT_CHANCE = 0.5;
	private static final double LOOSE_CHANCE = 0.1;
	private static final float LOOSE_HARDNESS = 1.0f;

	private HighstormWorldDamage()
	{
	}

	public static void onColumn(Level level, IRoshar roshar, int x, int z)
	{
		final WorldDamage mode = SurgebindingConfigs.SERVER.HIGHSTORM_WORLD_DAMAGE.get();
		if (mode == WorldDamage.OFF)
		{
			return;
		}
		final BlockPos top = CremSettling.cell(level, x, z);
		final double intensity = roshar.intensity(top);
		if (intensity > 0)
		{
			apply(level, top, intensity, mode, level.getRandom().nextDouble());
		}
	}

	public static boolean apply(Level level, BlockPos top, double intensity, WorldDamage mode, double roll)
	{
		if (mode == WorldDamage.OFF)
		{
			return false;
		}
		final BlockState above = level.getBlockState(top);
		final BlockPos groundPos = top.below();
		final BlockState ground = level.getBlockState(groundPos);
		final boolean plantRoll = roll < PLANT_CHANCE * intensity;
		final boolean looseRoll = roll < LOOSE_CHANCE * intensity;

		if (above.is(BlockTags.FIRE) && exposed(level, top))
		{
			return level.removeBlock(top, false);
		}
		if (plantRoll && isPlant(above) && exposed(level, top))
		{
			return level.destroyBlock(top, true);
		}

		if (plantRoll && isNaturalLeaves(ground) && exposed(level, top))
		{
			return level.destroyBlock(groundPos, true);
		}
		if (mode != WorldDamage.FULL || !looseRoll)
		{
			return false;
		}
		if (above.getBlock() instanceof BaseTorchBlock && exposed(level, top))
		{
			return level.destroyBlock(top, true);
		}
		if (isLoose(level, groundPos, ground) && exposed(level, top))
		{
			return level.destroyBlock(groundPos, true);
		}
		return false;
	}

	private static boolean exposed(Level level, BlockPos pos)
	{
		return HighstormExposure.isExposed(level, Vec3.atCenterOf(pos));
	}

	public static boolean isPlant(BlockState state)
	{
		if (state.is(BlockTags.LEAVES) || !state.getFluidState().isEmpty())
		{
			return false;
		}
		return state.is(BlockTags.REPLACEABLE_BY_TREES)
				|| state.is(BlockTags.FLOWERS)
				|| state.is(BlockTags.SAPLINGS);
	}

	//player placed leaves are persistent
	public static boolean isNaturalLeaves(BlockState state)
	{
		return state.is(BlockTags.LEAVES)
				&& state.hasProperty(LeavesBlock.PERSISTENT)
				&& !state.getValue(LeavesBlock.PERSISTENT);
	}

	//soft blocks sticking out into the wind
	public static boolean isLoose(Level level, BlockPos pos, BlockState state)
	{
		if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty())
		{
			return false;
		}
		if (CremSettling.isCrem(state) || CremSettling.isHardened(state))
		{
			return false;
		}
		final float hardness = state.getDestroySpeed(level, pos);
		return hardness >= 0
				&& hardness < LOOSE_HARDNESS
				&& level.getBlockState(pos.east()).isAir()
				&& level.getBlockState(pos.west()).isAir();
	}
}
