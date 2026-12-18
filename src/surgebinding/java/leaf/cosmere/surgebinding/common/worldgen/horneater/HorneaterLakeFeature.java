package leaf.cosmere.surgebinding.common.worldgen.horneater;

import leaf.cosmere.surgebinding.common.registries.SurgebindingFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

//aquifers only fill basins at sea level
public class HorneaterLakeFeature extends Feature<NoneFeatureConfiguration>
{
	//cultivation's investiture pools only in hers
	private static final int EMERALD_DEPTH = 3;
	//emerald only shows through deeper water
	private static final int EMERALD_MIN_WATER = 4;
	//a cave this far under the bed gets plugged
	private static final int BELOW_BED = 3;

	public HorneaterLakeFeature()
	{
		super(NoneFeatureConfiguration.CODEC);
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context)
	{
		WorldGenLevel level = context.level();
		BlockPos origin = context.origin();
		int minX = origin.getX() & ~15;
		int minZ = origin.getZ() & ~15;
		boolean placed = false;
		for (HorneaterCalderas.Caldera c : HorneaterCalderas.all())
		{
			if (c.lakeTouchesChunk(minX, minZ))
			{
				placed |= fill(level, level.getChunk(origin), c, minX, minZ);
			}
		}
		return placed;
	}

	private static boolean fill(WorldGenLevel level, ChunkAccess chunk, HorneaterCalderas.Caldera c,
	                            int minX, int minZ)
	{
		BlockState water = Blocks.WATER.defaultBlockState();
		BlockState emerald = SurgebindingFluids.EMERALD_POOL.getBlock().defaultBlockState();
		int lakeY = (int) Math.floor(c.lakeY());
		int lowest = (int) Math.floor(c.bedY()) - BELOW_BED;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		BlockPos.MutableBlockPos side = new BlockPos.MutableBlockPos();
		boolean placed = false;
		for (int dx = 0; dx < 16; dx++)
		{
			for (int dz = 0; dz < 16; dz++)
			{
				int x = minX + dx;
				int z = minZ + dz;
				if (!c.inLake(x, z))
				{
					continue;
				}
				int y = lakeY;
				for (; y >= lowest; y--)
				{
					pos.set(x, y, z);
					if (!chunk.getBlockState(pos).isAir())
					{
						break;
					}
					//stone holds water back from open air
					chunk.setBlockState(pos, opensOut(level, c, side, x, y, z) ? Blocks.STONE.defaultBlockState()
					                                                            : water, false);
					placed = true;
				}
				if (y < lowest)
				{
					chunk.setBlockState(pos.set(x, y, z), Blocks.STONE.defaultBlockState(), false);
					continue;
				}
				int depth = lakeY - y;
				if (depth <= 0)
				{
					continue;
				}
				if (c.pool() && depth >= EMERALD_MIN_WATER)
				{
					for (int e = 0; e < EMERALD_DEPTH; e++)
					{
						chunk.setBlockState(pos.set(x, y - e, z), emerald, false);
					}
				}
				else if (chunk.getBlockState(pos.set(x, y, z)).is(Blocks.GRASS_BLOCK))
				{
					chunk.setBlockState(pos, Blocks.DIRT.defaultBlockState(), false);
				}
			}
		}
		return placed;
	}

	private static boolean opensOut(WorldGenLevel level, HorneaterCalderas.Caldera c, BlockPos.MutableBlockPos side,
	                                int x, int y, int z)
	{
		for (Direction d : Direction.Plane.HORIZONTAL)
		{
			int sx = x + d.getStepX();
			int sz = z + d.getStepZ();
			if (!c.inLake(sx, sz) && level.getBlockState(side.set(sx, y, sz)).isAir())
			{
				return true;
			}
		}
		return false;
	}
}
