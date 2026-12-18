package leaf.cosmere.surgebinding.common.worldgen;

import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import net.minecraft.world.level.block.state.BlockState;

public final class CremBands
{
	//0 packed, 1 pale, 2 dark, bottom up
	private static final int[] PATTERN = {0, 0, 0, 1, 1, 0, 0, 2, 2, 0, 0, 0, 0, 1, 2};

	private CremBands()
	{
	}

	//pure so chunk edges meet
	public static BlockState at(int x, int y, int z)
	{
		return shade(y, wobble(x, z));
	}

	public static BlockState shade(int y, int wobble)
	{
		final int band = Math.floorMod(y + wobble, PATTERN.length);
		return switch (PATTERN[band])
		{
			case 1 -> SurgebindingBlocks.PALE_PACKED_CREM.getBlock().defaultBlockState();
			case 2 -> SurgebindingBlocks.DARK_PACKED_CREM.getBlock().defaultBlockState();
			default -> SurgebindingBlocks.PACKED_CREM.getBlock().defaultBlockState();
		};
	}

	//bands shouldn't read as ruled lines
	public static int wobble(int x, int z)
	{
		return (int) Math.round(1.1 * Math.sin(x * 0.09 + z * 0.07)
				+ 0.4 * Math.sin(x * 0.23 - z * 0.19));
	}
}
