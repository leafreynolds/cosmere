package leaf.cosmere.allomancy.common.mists;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.function.Predicate;

//open-sky air reaching a block
public final class Openness
{
	//spread steps, each halves
	public static final int REACH = 3;

	//height of an unloaded column
	public static final int UNLOADED = Integer.MIN_VALUE;

	private static final float SOLID = -1F;
	private static final Predicate<BlockState> SKY_BLOCKING =
			Heightmap.Types.MOTION_BLOCKING_NO_LEAVES.isOpaque();
	private static final int SIDE = REACH * 2 + 1;

	//one box per thread
	private static final ThreadLocal<float[]> AT_BOX =
			ThreadLocal.withInitial(() -> new float[SIDE * SIDE * SIDE]);

	private Openness()
	{
	}

	//first y seeing sky, or UNLOADED
	@FunctionalInterface
	public interface SkyHeight
	{
		int at(int x, int z);
	}

	//never loads chunks
	//client scans, no heightmap there
	public static int skyHeightAt(BlockGetter level, int x, int z)
	{
		if (level instanceof Level real && real.isClientSide())
		{
			return scanSkyHeightAt(level, x, z);
		}
		ChunkAccess chunk = chunkNow(level, x >> 4, z >> 4);
		if (chunk == null)
		{
			return UNLOADED;
		}
		//plus one for first free y
		return chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1;
	}

	public static SkyHeight skyHeight(BlockGetter level)
	{
		return (x, z) -> skyHeightAt(level, x, z);
	}

	//matches the heightmap path
	public static int scanSkyHeightAt(BlockGetter level, int x, int z)
	{
		ChunkAccess chunk = chunkNow(level, x >> 4, z >> 4);
		if (chunk == null)
		{
			return UNLOADED;
		}
		int lx = x & 15;
		int lz = z & 15;
		for (int i = chunk.getHighestFilledSectionIndex(); i >= 0; i--)
		{
			LevelChunkSection section = chunk.getSection(i);
			if (section.hasOnlyAir())
			{
				continue;
			}
			int base = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
			for (int ly = 15; ly >= 0; ly--)
			{
				if (SKY_BLOCKING.test(section.getBlockState(lx, ly, lz)))
				{
					return base + ly + 1;
				}
			}
		}
		return chunk.getMinBuildHeight();
	}

	public static SkyHeight scannedSkyHeight(BlockGetter level)
	{
		return (x, z) -> scanSkyHeightAt(level, x, z);
	}

	private static ChunkAccess chunkNow(BlockGetter level, int cx, int cz)
	{
		if (level instanceof Level real)
		{
			return real.getChunkSource().getChunkNow(cx, cz);
		}
		if (level instanceof LevelReader reader)
		{
			return reader.getChunk(cx, cz, ChunkStatus.FULL, false);
		}
		return null;
	}

	public static float at(BlockGetter level, BlockPos pos)
	{
		int sky = skyHeightAt(level, pos.getX(), pos.getZ());
		if (sky == UNLOADED || level.getBlockState(pos).isSolidRender(level, pos))
		{
			return 0F;
		}
		if (pos.getY() >= sky)
		{
			return 1F;
		}

		//reach box around pos
		float[] box = AT_BOX.get();
		BlockPos min = pos.offset(-REACH, -REACH, -REACH);
		fill(level, skyHeight(level), min, SIDE, SIDE, SIDE, box);
		return box[index(REACH, REACH, REACH, SIDE, SIDE)];
	}

	public static int index(int x, int y, int z, int sx, int sy)
	{
		return (z * sy + y) * sx + x;
	}

	public static void fill(BlockGetter level, BlockPos min, int sx, int sy, int sz, float[] out)
	{
		fill(level, skyHeight(level), min, sx, sy, sz, out);
	}

	//out layout matches index
	//box edge is solid for the flood
	//edge cells can read low
	public static void fill(
			BlockGetter level, SkyHeight sky,
			BlockPos min, int sx, int sy, int sz, float[] out)
	{
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int z = 0; z < sz; z++)
		{
			for (int x = 0; x < sx; x++)
			{
				int wx = min.getX() + x;
				int wz = min.getZ() + z;
				int top = sky.at(wx, wz);
				for (int y = 0; y < sy; y++)
				{
					int i = index(x, y, z, sx, sy);
					if (top == UNLOADED)
					{
						out[i] = SOLID;
						continue;
					}
					int wy = min.getY() + y;
					cursor.set(wx, wy, wz);
					BlockState state = level.getBlockState(cursor);
					if (state.isSolidRender(level, cursor))
					{
						out[i] = SOLID;
					}
					else
					{
						out[i] = wy >= top ? 1F : 0F;
					}
				}
			}
		}

		//in place, grows from step k-1
		float from = 1F;
		for (int step = 0; step < REACH; step++)
		{
			float to = from * 0.5F;
			for (int z = 0; z < sz; z++)
			{
				for (int y = 0; y < sy; y++)
				{
					for (int x = 0; x < sx; x++)
					{
						int i = index(x, y, z, sx, sy);
						if (out[i] == 0F && touches(out, x, y, z, sx, sy, sz, from))
						{
							out[i] = to;
						}
					}
				}
			}
			from = to;
		}

		int n = sx * sy * sz;
		for (int i = 0; i < n; i++)
		{
			if (out[i] == SOLID)
			{
				out[i] = 0F;
			}
		}
	}

	private static boolean touches(
			float[] out, int x, int y, int z,
			int sx, int sy, int sz, float value)
	{
		return (x > 0 && out[index(x - 1, y, z, sx, sy)] == value)
				|| (x < sx - 1 && out[index(x + 1, y, z, sx, sy)] == value)
				|| (y > 0 && out[index(x, y - 1, z, sx, sy)] == value)
				|| (y < sy - 1 && out[index(x, y + 1, z, sx, sy)] == value)
				|| (z > 0 && out[index(x, y, z - 1, sx, sy)] == value)
				|| (z < sz - 1 && out[index(x, y, z + 1, sx, sy)] == value);
	}
}
