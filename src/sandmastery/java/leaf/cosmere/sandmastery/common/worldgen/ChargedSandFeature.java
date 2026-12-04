/*
 * File updated ~ 2 - 12 - 2026 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.worldgen;

import leaf.cosmere.sandmastery.common.registries.SandmasteryBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Charges Taldain sand touching sky-visible air from above or the four sides; diagonals don't count. */
public class ChargedSandFeature extends Feature<NoneFeatureConfiguration>
{
	public ChargedSandFeature()
	{
		super(NoneFeatureConfiguration.CODEC);
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx)
	{
		final BlockPos origin = ctx.origin();
		boolean changed = false;
		for (int dx = 0; dx < 16; dx++)
		{
			for (int dz = 0; dz < 16; dz++)
			{
				changed |= chargeExposedSand(ctx.level(), origin.getX() + dx, origin.getZ() + dz);
			}
		}
		return changed;
	}

	/**
	 * Air at or above a column's surface height sees the sky, so this column's sand is exposed
	 * from its own top block down to the lowest neighbouring surface.
	 */
	public static boolean chargeExposedSand(LevelAccessor level, int x, int z)
	{
		final int top = surface(level, x, z) - 1;
		final int bottom = Math.min(top, Math.min(
				Math.min(surface(level, x + 1, z), surface(level, x - 1, z)),
				Math.min(surface(level, x, z + 1), surface(level, x, z - 1))));

		final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		boolean changed = false;
		for (int y = top; y >= bottom; y--)
		{
			if (level.getBlockState(pos.set(x, y, z)).is(SandmasteryBlocks.TALDAIN_BLACK_SAND.getBlock()))
			{
				level.setBlock(pos, SandmasteryBlocks.TALDAIN_WHITE_SAND.getBlock().defaultBlockState(), 2);
				changed = true;
			}
		}
		return changed;
	}

	/** First y with only air above it. */
	private static int surface(LevelAccessor level, int x, int z)
	{
		return level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
	}
}
