package leaf.cosmere.allomancy.client.mists;

import leaf.cosmere.allomancy.common.mists.Openness;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.LevelLightEngine;

import java.util.Arrays;
import java.util.function.Predicate;

//cpu fills for the mist volumes
public final class MistVolumeFills
{
	//mean of 9 x 9 columns 4 apart
	public static final int REGION_HALF = 4;
	public static final int REGION_STEP = 4;
	//open-sky margin per side
	public static final int REGION_MARGIN = REGION_HALF * REGION_STEP;

	//r8 texel is light level x 17
	public static final int LIGHT_SCALE = 17;

	public static final int NOISE_SIZE = 64;

	private static final Predicate<BlockState> GROUND =
			Heightmap.Types.MOTION_BLOCKING_NO_LEAVES.isOpaque();

	private static final ThreadLocal<float[]> OPEN_BOX = ThreadLocal.withInitial(() -> new float[0]);

	private MistVolumeFills()
	{
	}

	//scanned from chunk blocks
	public static int columnSky(BlockGetter level, int x, int z)
	{
		return Openness.scanSkyHeightAt(level, x, z);
	}

	public static Openness.SkyHeight skyHeight(BlockGetter level)
	{
		return Openness.scannedSkyHeight(level);
	}

	//x fastest then z, UNLOADED if missing
	public static void fillOpenSky(BlockGetter level, int minX, int minZ, int sx, int sz, int[] out)
	{
		for (int z = 0; z < sz; z++)
		{
			for (int x = 0; x < sx; x++)
			{
				out[z * sx + x] = columnSky(level, minX + x, minZ + z);
			}
		}
	}

	//out is sky minus margin each side
	//skips unloaded columns, fallback if none
	public static void fillRegionalGround(int[] sky, int sx, int sz, int fallback, float[] out)
	{
		int n = (sx - REGION_MARGIN * 2) * sz;
		fillRegionalGround(sky, sx, sz, fallback, out, new long[n], new int[n]);
	}

	//rowSum and rowCount are caller scratch
	public static void fillRegionalGround(
			int[] sky, int sx, int sz, int fallback, float[] out,
			long[] rowSum, int[] rowCount)
	{
		int ox = sx - REGION_MARGIN * 2;
		int oz = sz - REGION_MARGIN * 2;
		//separable 9 x 9 sum
		for (int z = 0; z < sz; z++)
		{
			for (int x = 0; x < ox; x++)
			{
				long sum = 0L;
				int count = 0;
				for (int d = -REGION_HALF; d <= REGION_HALF; d++)
				{
					int h = sky[z * sx + x + REGION_MARGIN + d * REGION_STEP];
					if (h != Openness.UNLOADED)
					{
						sum += h;
						count++;
					}
				}
				rowSum[z * ox + x] = sum;
				rowCount[z * ox + x] = count;
			}
		}
		for (int z = 0; z < oz; z++)
		{
			for (int x = 0; x < ox; x++)
			{
				long sum = 0L;
				int count = 0;
				for (int d = -REGION_HALF; d <= REGION_HALF; d++)
				{
					int i = (z + REGION_MARGIN + d * REGION_STEP) * ox + x;
					sum += rowSum[i];
					count += rowCount[i];
				}
				out[z * ox + x] = count == 0 ? fallback : (float) (sum / (double) count);
			}
		}
	}

	//first free y ignoring leaves, or UNLOADED
	//matches the near map scan
	public static int farColumn(LevelReader level, int x, int z)
	{
		ChunkAccess chunk = level.getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false);
		if (chunk == null)
		{
			return Openness.UNLOADED;
		}
		//client heightmap counts leaves, walk down through them
		int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, top, z);
		for (int y = top; y >= chunk.getMinBuildHeight(); y--)
		{
			cursor.setY(y);
			if (GROUND.test(chunk.getBlockState(cursor)))
			{
				return y + 1;
			}
		}
		return chunk.getMinBuildHeight();
	}

	//one column per cell, cell is size x size blocks
	public static void fillFar(LevelReader level, int minX, int minZ, int cell, int size, int[] out)
	{
		for (int z = 0; z < size; z++)
		{
			for (int x = 0; x < size; x++)
			{
				out[z * size + x] = farCell(level, minX, minZ, cell, size, z * size + x);
			}
		}
	}

	//samples the cell centre
	public static int farCell(LevelReader level, int minX, int minZ, int cell, int size, int i)
	{
		int wx = minX + (i % size) * cell + cell / 2;
		int wz = minZ + (i / size) * cell + cell / 2;
		return farColumn(level, wx, wz);
	}

	//out is rgb, r ground, g regional ground, b loaded share
	//box blur of radius cells, unloaded cells take the blur
	public static void fillFarGround(
			int[] raw, int size, int radius, float fallback,
			float[] out, float[] rowSum, int[] rowCount)
	{
		for (int z = 0; z < size; z++)
		{
			for (int x = 0; x < size; x++)
			{
				float sum = 0F;
				int count = 0;
				for (int d = -radius; d <= radius; d++)
				{
					int xx = x + d;
					if (xx < 0 || xx >= size)
					{
						continue;
					}
					int h = raw[z * size + xx];
					if (h != Openness.UNLOADED)
					{
						sum += h;
						count++;
					}
				}
				rowSum[z * size + x] = sum;
				rowCount[z * size + x] = count;
			}
		}
		for (int z = 0; z < size; z++)
		{
			for (int x = 0; x < size; x++)
			{
				float sum = 0F;
				int count = 0;
				for (int d = -radius; d <= radius; d++)
				{
					int zz = z + d;
					if (zz < 0 || zz >= size)
					{
						continue;
					}
					sum += rowSum[zz * size + x];
					count += rowCount[zz * size + x];
				}
				int i = z * size + x;
				float regional = count == 0 ? fallback : sum / count;
				int h = raw[i];
				int span = (Math.min(x + radius, size - 1) - Math.max(x - radius, 0) + 1)
						* (Math.min(z + radius, size - 1) - Math.max(z - radius, 0) + 1);
				out[i * 3] = h == Openness.UNLOADED ? regional : h;
				out[i * 3 + 1] = regional;
				out[i * 3 + 2] = count / (float) span;
			}
		}
	}

	//unloaded cells with loaded land both sides within reach
	//take the blend of both sides and full share
	public static void fillFarHoles(int[] raw, int size, int reach, float[] out)
	{
		for (int z = 0; z < size; z++)
		{
			for (int x = 0; x < size; x++)
			{
				if (raw[z * size + x] != Openness.UNLOADED)
				{
					continue;
				}
				float r = 0F;
				float g = 0F;
				float w = 0F;
				for (int axis = 0; axis < 2; axis++)
				{
					int a = axis == 0 ? x : z;
					int lo = loadedStep(raw, size, x, z, axis, -1, reach);
					int hi = loadedStep(raw, size, x, z, axis, 1, reach);
					if (lo == 0 || hi == 0)
					{
						continue;
					}
					int il = axis == 0 ? z * size + a - lo : (a - lo) * size + x;
					int ih = axis == 0 ? z * size + a + hi : (a + hi) * size + x;
					float t = lo / (float) (lo + hi);
					//shorter span weighs more
					float aw = 1F / (lo + hi);
					r += aw * Mth.lerp(t, out[il * 3], out[ih * 3]);
					g += aw * Mth.lerp(t, out[il * 3 + 1], out[ih * 3 + 1]);
					w += aw;
				}
				if (w > 0F)
				{
					int i = z * size + x;
					out[i * 3] = r / w;
					out[i * 3 + 1] = g / w;
					out[i * 3 + 2] = 1F;
				}
			}
		}
	}

	//cells to the nearest loaded one, 0 if none within reach
	private static int loadedStep(int[] raw, int size, int x, int z, int axis, int dir, int reach)
	{
		for (int d = 1; d <= reach; d++)
		{
			int xx = axis == 0 ? x + d * dir : x;
			int zz = axis == 0 ? z : z + d * dir;
			if (xx < 0 || zz < 0 || xx >= size || zz >= size)
			{
				return 0;
			}
			if (raw[zz * size + xx] != Openness.UNLOADED)
			{
				return d;
			}
		}
		return 0;
	}

	//out matches Openness.index
	//flood box padded by REACH
	public static void fillOpenness(
			BlockGetter level, Openness.SkyHeight sky,
			BlockPos min, int sx, int sy, int sz, byte[] out)
	{
		int pad = Openness.REACH;
		int px = sx + pad * 2;
		int py = sy + pad * 2;
		int pz = sz + pad * 2;
		float[] box = OPEN_BOX.get();
		if (box.length < px * py * pz)
		{
			box = new float[px * py * pz];
			OPEN_BOX.set(box);
		}
		Openness.fill(level, sky, min.offset(-pad, -pad, -pad), px, py, pz, box);
		for (int z = 0; z < sz; z++)
		{
			for (int y = 0; y < sy; y++)
			{
				for (int x = 0; x < sx; x++)
				{
					float v = box[Openness.index(x + pad, y + pad, z + pad, px, py)];
					out[Openness.index(x, y, z, sx, sy)] = (byte) Math.round(v * 255F);
				}
			}
		}
	}

	//open above the sky line, matches the shader fallback
	public static void fillOpenSeed(
			Openness.SkyHeight sky, BlockPos min, int sx, int sy, int sz,
			int x0, int y0, int z0, int x1, int y1, int z1, byte[] out)
	{
		for (int z = z0; z < z1; z++)
		{
			for (int x = x0; x < x1; x++)
			{
				int h = sky.at(min.getX() + x, min.getZ() + z);
				for (int y = y0; y < y1; y++)
				{
					boolean open = h != Openness.UNLOADED && min.getY() + y >= h;
					out[Openness.index(x, y, z, sx, sy)] = open ? (byte) 255 : 0;
				}
			}
		}
	}

	public static float opennessValue(byte b)
	{
		return (b & 0xFF) / 255F;
	}

	//world box into the ring, max exclusive
	public static void fillBlockLight(
			LevelLightEngine light, RingVolume ring, int x0, int y0, int z0, int x1, int y1, int z1)
	{
		LayerLightEventListener block = light.getLayerListener(LightLayer.BLOCK);
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		ring.fill(x0, y0, z0, x1, y1, z1, (x, y, z) ->
				(byte) (block.getLightValue(cursor.set(x, y, z)) * LIGHT_SCALE));
	}

	public static int lightLevel(byte b)
	{
		return (b & 0xFF) / LIGHT_SCALE;
	}

	//tiling lattice noise
	public static void fillNoise(long seed, byte[] out)
	{
		int n = NOISE_SIZE * NOISE_SIZE * NOISE_SIZE;
		long state = seed;
		for (int i = 0; i < n; i++)
		{
			//splitmix64 hash
			state += 0x9E3779B97F4A7C15L;
			long v = state;
			v = (v ^ (v >>> 30)) * 0xBF58476D1CE4E5B9L;
			v = (v ^ (v >>> 27)) * 0x94D049BB133111EBL;
			v ^= v >>> 31;
			out[i] = (byte) (v >>> 56);
		}
	}

	//2d int shift, new cells get fill
	public static void shift(int[] data, int[] scratch, int sx, int sz, int dx, int dz, int fill)
	{
		Arrays.fill(scratch, 0, sx * sz, fill);
		int x0 = Math.max(0, -dx);
		int x1 = Math.min(sx, sx - dx);
		if (x0 < x1)
		{
			for (int z = 0; z < sz; z++)
			{
				int fromZ = z + dz;
				if (fromZ < 0 || fromZ >= sz)
				{
					continue;
				}
				System.arraycopy(data, fromZ * sx + x0 + dx, scratch, z * sx + x0, x1 - x0);
			}
		}
		System.arraycopy(scratch, 0, data, 0, sx * sz);
	}
}
