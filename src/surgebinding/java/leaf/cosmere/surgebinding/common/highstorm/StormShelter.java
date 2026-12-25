package leaf.cosmere.surgebinding.common.highstorm;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import leaf.cosmere.surgebinding.common.Surgebinding;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

import javax.annotation.Nullable;
import java.lang.ref.WeakReference;

//places the books say storms treat differently
public final class StormShelter
{
	//must match the urithiru plateau density function
	private static final int PLATEAU_Y = 250;
	private static final int PLATEAU_RADIUS = 512;
	private static final int PLATEAU_BLEND = 320;
	//gems lowered over the rim still get charged
	private static final int UNDER_RIM = 10;

	//thaylen city sits in a lait, kharbranth behind a ridge
	private static final int THAYLEN_LEE = 300;
	private static final int KHARBRANTH_LEE = 250;
	private static final double LEE_FLOOR = 0.3;
	private static final double LEE_FADE = 0.5;

	public static final ResourceKey<Biome> CHASMS =
			ResourceKey.create(Registries.BIOME, Surgebinding.rl("shattered_chasms"));
	public static final int FLOOD_DEPTH = 24;
	private static final int UNDER_FLOOR = 2;
	//noise column is too dear to redo every check
	private static final int FLOOR_CACHE = 4096;
	private static final Long2IntOpenHashMap FLOORS = new Long2IntOpenHashMap();
	private static WeakReference<ServerLevel> floorsOf = new WeakReference<>(null);

	//akinah's storm never stops
	public static final int AKINAH_RADIUS = 400;
	private static final int AKINAH_FADE = 160;

	private StormShelter()
	{
	}

	public static int topAt(int x, int z, int topY)
	{
		final BlockPos site = StormSites.urithiru();
		final int low = Math.min(topY, PLATEAU_Y - UNDER_RIM);
		if (site == null || low == topY)
		{
			return topY;
		}
		final long dx = x - site.getX();
		final long dz = z - site.getZ();
		final long d2 = dx * dx + dz * dz;
		final long outer = PLATEAU_RADIUS + PLATEAU_BLEND;
		if (d2 >= outer * outer)
		{
			return topY;
		}
		if (d2 <= (long) PLATEAU_RADIUS * PLATEAU_RADIUS)
		{
			return low;
		}
		final double t = (Math.sqrt(d2) - PLATEAU_RADIUS) / PLATEAU_BLEND;
		final double s = t * t * (3 - 2 * t);
		return (int) Math.round(low + (topY - low) * s);
	}

	public static double lee(int x, int z)
	{
		return Math.min(leeOf(StormSites.thaylenCity(), THAYLEN_LEE, x, z),
				leeOf(StormSites.kharbranth(), KHARBRANTH_LEE, x, z));
	}

	private static double leeOf(@Nullable BlockPos site, int radius, int x, int z)
	{
		if (site == null)
		{
			return 1;
		}
		final double dx = x - site.getX();
		final double dz = z - site.getZ();
		final double outer = radius * (1 + LEE_FADE);
		final double d2 = dx * dx + dz * dz;
		if (d2 >= outer * outer)
		{
			return 1;
		}
		final double d = Math.sqrt(d2);
		if (d <= radius)
		{
			return LEE_FLOOR;
		}
		return LEE_FLOOR + (1 - LEE_FLOOR) * (d - radius) / (outer - radius);
	}

	public static boolean inFloodedChasm(Level level, BlockPos at)
	{
		final boolean chasm = level.getNoiseBiome(QuartPos.fromBlock(at.getX()),
				QuartPos.fromBlock(at.getY()), QuartPos.fromBlock(at.getZ())).is(CHASMS);
		return chasm && belowFloodLine(level, at);
	}

	public static boolean belowFloodLine(Level level, BlockPos at)
	{
		final int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
		if (at.getY() >= top + FLOOD_DEPTH)
		{
			return false;
		}
		if (!(level instanceof ServerLevel server))
		{
			return true;
		}
		//bridges and roofs don't raise the water
		final int floor = generatedFloor(server, at.getX(), at.getZ());
		return at.getY() >= floor - UNDER_FLOOR && at.getY() < floor + FLOOD_DEPTH;
	}

	private static int generatedFloor(ServerLevel level, int x, int z)
	{
		if (floorsOf.get() != level || FLOORS.size() >= FLOOR_CACHE)
		{
			FLOORS.clear();
			floorsOf = new WeakReference<>(level);
		}
		final long key = (long) x << 32 | (z & 0xFFFFFFFFL);
		if (FLOORS.containsKey(key))
		{
			return FLOORS.get(key);
		}
		final int floor = level.getChunkSource().getGenerator().getBaseHeight(x, z,
				Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState());
		FLOORS.put(key, floor);
		return floor;
	}

	public static float akinahStorm(double x, double z)
	{
		final BlockPos site = StormSites.akinah();
		if (site == null)
		{
			return 0;
		}
		final double dx = x - site.getX();
		final double dz = z - site.getZ();
		final double outer = AKINAH_RADIUS + AKINAH_FADE;
		final double d2 = dx * dx + dz * dz;
		if (d2 >= outer * outer)
		{
			return 0;
		}
		final double d = Math.sqrt(d2);
		return d <= AKINAH_RADIUS ? 1 : (float) (1 - (d - AKINAH_RADIUS) / AKINAH_FADE);
	}
}
