package leaf.cosmere.surgebinding.common.highstorm;

import leaf.cosmere.surgebinding.common.blocks.CremLayerBlock;
import leaf.cosmere.surgebinding.common.capabilities.world.IRoshar;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingTags;
import leaf.cosmere.surgebinding.common.worldgen.RosharMap;
import leaf.cosmere.surgebinding.common.worldgen.RosharRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

//storms leave one layer of crem that sets
public final class CremSettling
{
	public static final int MAX_LAYERS = CremLayerBlock.MAX_LAYERS;
	public static final double HARDEN_DAYS = 4;
	private static final double BASE_CHANCE = 0.35;
	//vanilla's average gap between random ticks
	private static final double RANDOM_TICK_GAP = 4096.0 / 3;
	private static final int HIGH_GROUND = 140;
	private static final int PEAK_RISE = 100;
	private static final double PEAK_SHARE = 0.3;

	private CremSettling()
	{
	}

	public static double chance(int x, int y, int z, double amount)
	{
		if (amount <= 0)
		{
			return 0;
		}
		final RosharRegion region = RosharMap.get().regionAt(x, z);
		if (region == RosharRegion.SHINOVAR)
		{
			return 0;
		}
		final double strength = HighstormSchedule.strength(region, x, z);
		return Math.min(1, BASE_CHANCE * strength * heightShare(y) * amount);
	}

	//horneater peaks stay grey
	public static double heightShare(int y)
	{
		if (y <= HIGH_GROUND)
		{
			return 1;
		}
		return Math.max(PEAK_SHARE, 1 - (1 - PEAK_SHARE) * (y - HIGH_GROUND) / (double) PEAK_RISE);
	}

	public static BlockPos cell(Level level, int x, int z)
	{
		return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
	}

	public static boolean isCrem(BlockState state)
	{
		return state.is(SurgebindingBlocks.CREM.getBlock());
	}

	public static boolean isHardened(BlockState state)
	{
		return state.is(SurgebindingBlocks.HARDENED_CREM.getBlock());
	}

	public static boolean canSettle(Level level, BlockPos cell)
	{
		final BlockState state = level.getBlockState(cell);
		if (isCrem(state))
		{
			return true;
		}
		final BlockState ground = level.getBlockState(cell.below());
		final boolean open = state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty();
		return open
				&& ground.is(SurgebindingTags.Blocks.CREM_SETTLES_ON)
				&& SurgebindingBlocks.CREM.getBlock().defaultBlockState().canSurvive(level, cell);
	}

	public static boolean addLayer(Level level, BlockPos cell)
	{
		if (!canSettle(level, cell))
		{
			return false;
		}
		final BlockState state = level.getBlockState(cell);
		final int layers = isCrem(state) ? state.getValue(CremLayerBlock.LAYERS) : 0;
		if (layers >= MAX_LAYERS)
		{
			return false;
		}
		level.setBlock(cell, SurgebindingBlocks.CREM.getBlock().defaultBlockState()
				.setValue(CremLayerBlock.LAYERS, layers + 1), Block.UPDATE_CLIENTS);
		return true;
	}

	public static boolean stormLayer(Level level, BlockPos cell)
	{
		return !isCrem(level.getBlockState(cell)) && addLayer(level, cell);
	}

	public static void onColumn(Level level, IRoshar roshar, int x, int z, RandomSource random)
	{
		if (!SurgebindingConfigs.SERVER.CREM_ENABLED.get())
		{
			return;
		}
		final BlockPos cell = cell(level, x, z);
		final StormSample sample = roshar.stormAt(cell);
		if (!sample.inStorm() || sample.phase() == StormPhase.RIDDENS || roshar.inCalmTop(cell))
		{
			return;
		}
		if (random.nextDouble() >= chance(x, cell.getY(), z, SurgebindingConfigs.SERVER.CREM_AMOUNT.get()))
		{
			return;
		}
		if (HighstormExposure.isExposed(level, Vec3.atCenterOf(cell)))
		{
			stormLayer(level, cell);
		}
	}

	public static void hardenIfDue(Level level, IRoshar roshar, BlockPos pos, RandomSource random)
	{
		final BlockState state = level.getBlockState(pos);
		if (!isCrem(state)
				|| roshar.stormAt(pos).inStorm()
				|| !SurgebindingConfigs.SERVER.CREM_ENABLED.get()
				|| chance(pos.getX(), pos.getY(), pos.getZ(),
						SurgebindingConfigs.SERVER.CREM_AMOUNT.get()) <= 0)
		{
			return;
		}
		//all stages together still average HARDEN_DAYS
		if (random.nextDouble() >= CremLayerBlock.DRY_STAGES * RANDOM_TICK_GAP / (HARDEN_DAYS * RosharTime.TICKS_PER_DAY))
		{
			return;
		}
		final int dry = state.getValue(CremLayerBlock.DRY);
		if (dry + 1 < CremLayerBlock.DRY_STAGES)
		{
			//client never sees the stage
			level.setBlock(pos, state.setValue(CremLayerBlock.DRY, dry + 1), Block.UPDATE_INVISIBLE);
			return;
		}
		level.setBlock(pos, hardened(state.getValue(CremLayerBlock.LAYERS)), Block.UPDATE_CLIENTS);
	}

	public static BlockState hardened(int layers)
	{
		return layers >= MAX_LAYERS
		       ? SurgebindingBlocks.PACKED_CREM.getBlock().defaultBlockState()
		       : SurgebindingBlocks.HARDENED_CREM.getBlock().defaultBlockState()
				       .setValue(CremLayerBlock.LAYERS, layers);
	}
}
