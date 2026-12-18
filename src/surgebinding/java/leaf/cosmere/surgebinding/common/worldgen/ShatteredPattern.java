/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.Arrays;

//terrain and biomes share it so chasm floors get the chasm biome
public final class ShatteredPattern
{
	//crackle plateau size in blocks
	private static final double CELL = 140;
	private static final double BROAD_CELL = 380;
	private static final double JITTER = 0.8;
	private static final double HALF_WIDTH = 5;
	private static final double ERODED_WIDTH = 2.5;
	private static final double BROAD_SHARE = 0.35;
	//over about 0.8 the worst worn cells vanish
	private static final double SHRINK = 1.1;
	private static final double VARIED_WIDTH = 0.4;
	private static final SimplexNoise WIDTH_NOISE = new SimplexNoise(new XoroshiroRandomSource(0x4E4152414BL));
	private static final double WIDTH_PERIOD = 90;
	private static final double BROAD_WOBBLE = 45;
	private static final double BROAD_WOBBLE_PERIOD = 120;
	private static final double MAIN_WIDTH = 1.8;
	private static final double ROUNDING = 0.6;
	private static final SimplexNoise WEAR_NOISE = new SimplexNoise(new XoroshiroRandomSource(0x544F574552L));
	private static final double WEAR_PERIOD = 500;
	//strips thinner than this crumble away
	private static final int SMOOTH_REACH = 5;
	//clears specks that barely dip under
	private static final double SPECK = 0.5;
	private static final double NARAK = 150;
	private static final double NARAK_MOAT = 8;
	private static final double NARAK_WOBBLE = 12;
	private static final double NARAK_WOBBLE_PERIOD = 60;
	public static final double NARAK_LIFT = 8;
	//oathgate platform reach plus a margin
	public static final double ISLAND = 74;
	private static final double MOAT = 6;
	private static final double ISLAND_LIFT = 6;
	//shares of the plains radius
	private static final double CRESCENT_OFF = 1.07;
	private static final double CRESCENT_RING = 0.107;
	private static final double CRESCENT_BAND = 45;
	private static final double CRESCENT_WIDEN = 12;
	private static final double CRATER_FLOOR = 190;
	public static final double CRATER_OUTER = 215;
	public static final double CRATER_BLEND = 40;
	//walls worn open facing the plains
	private static final double CRATER_OPEN = 0.35;
	private static final double CRATER_FLOOR_LIFT = 2;
	private static final double CRATER_WALL_LIFT = 22;
	//books give fifty to a hundred fifty foot chasms
	public static final double LIFT_LOW = -6;
	public static final double LIFT_HIGH = 10;
	private static final int PILLAR_GRID = 24;
	private static final double PILLAR_SHARE = 0.35;
	private static final double PILLAR_WEAR = 0.5;
	private static final double PILLAR_MIN = 2.5;
	private static final double PILLAR_MAX = 4.5;
	//steep so wall noise only roughens it
	private static final double PILLAR_STEEP = 5;
	//traced off the prime map
	private static final double[] TOWER_X = {-158, -219, -140, 24, 255, 267, -30};
	private static final double[] TOWER_Z = {-316, -121, 164, 261, 164, 42, -243};
	//the southeast corner rises high
	private static final int TOWER_PEAK = 4;
	private static final double TOWER_REACH = 480;
	private static final double TOWER_MOAT = 14;
	private static final double TOWER_WOBBLE = 9;
	private static final double TOWER_WOBBLE_PERIOD = 70;
	private static final double TOWER_LIFT = 4;
	private static final double TOWER_RISE = 72;

	private ShatteredPattern()
	{
	}

	//positive in a chasm, negative on a plateau
	public static double chasmDepth(int blockX, int blockZ)
	{
		double depth = smoothedDepth(blockX, blockZ);
		//smoothing would crumble pillars like slivers
		return depth > 0 ? Math.min(depth, pillar(blockX, blockZ)) : depth;
	}

	private static double smoothedDepth(int blockX, int blockZ)
	{
		double depth = rawDepth(blockX, blockZ);
		if (Math.abs(depth) > SMOOTH_REACH + 2)
		{
			return depth;
		}
		//straight walls average out, slivers go positive
		int r = SMOOTH_REACH;
		int d = (int) Math.round(SMOOTH_REACH / Math.sqrt(2));
		double sum = rawDepth(blockX + r, blockZ) + rawDepth(blockX - r, blockZ)
				+ rawDepth(blockX, blockZ + r) + rawDepth(blockX, blockZ - r)
				+ rawDepth(blockX + d, blockZ + d) + rawDepth(blockX - d, blockZ - d)
				+ rawDepth(blockX + d, blockZ - d) + rawDepth(blockX - d, blockZ + d);
		return sum / 8 + SPECK;
	}

	public static double pillar(int blockX, int blockZ)
	{
		double wear = wear(blockX);
		if (wear <= PILLAR_WEAR)
		{
			return Double.MAX_VALUE;
		}
		//relative to narak so the map can move it
		BlockPos narak = RosharMap.get().narakSite();
		int px = blockX - narak.getX();
		int pz = blockZ - narak.getZ();
		int gx = Math.floorDiv(px, PILLAR_GRID);
		int gz = Math.floorDiv(pz, PILLAR_GRID);
		long h = hash(gx + 0x5049, gz - 0x4C52);
		if (unit(h, 23) >= PILLAR_SHARE * (wear - PILLAR_WEAR) / (1 - PILLAR_WEAR))
		{
			return Double.MAX_VALUE;
		}
		double r = Mth.lerp(unit(h, 29), PILLAR_MIN, PILLAR_MAX);
		//kept inside its square so no neighbour check
		double span = PILLAR_GRID - 2 * r;
		double dx = px - (gx * PILLAR_GRID + r + span * unit(h, 31));
		double dz = pz - (gz * PILLAR_GRID + r + span * unit(h, 37));
		return (Math.sqrt(dx * dx + dz * dz) - r) * PILLAR_STEEP;
	}

	//smoothing reads each column several times
	private static final ThreadLocal<RawCache> RAW = ThreadLocal.withInitial(RawCache::new);

	private static final class RawCache
	{
		private final long[] keys = new long[4096];
		public final double[] values = new double[4096];

		private RawCache()
		{
			Arrays.fill(keys, Long.MIN_VALUE);
		}
	}

	private static double rawDepth(int blockX, int blockZ)
	{
		RawCache cache = RAW.get();
		int slot = (blockX & 63) | (blockZ & 63) << 6;
		long key = (long) blockX << 32 | blockZ & 0xFFFFFFFFL;
		if (cache.keys[slot] != key)
		{
			cache.keys[slot] = key;
			cache.values[slot] = computeDepth(blockX, blockZ);
		}
		return cache.values[slot];
	}

	private static double computeDepth(int blockX, int blockZ)
	{
		RosharMap map = RosharMap.get();
		double strength = map.shattered(blockX, blockZ);
		if (strength <= 0.05)
		{
			return -1000;
		}
		double crater = fromCrater(blockX, blockZ);
		if (crater < CRATER_OUTER)
		{
			return crater - CRATER_OUTER - 20;
		}
		double ramp = Mth.clamp((strength - 0.05) / 0.45, 0, 1);
		double variety = variety(blockX);
		double wear = wear(blockX);
		double band = crescentBand(blockX, blockZ);
		double halfWidth = halfWidth(blockX, blockZ, VARIED_WIDTH * variety + (1 - VARIED_WIDTH) * wear)
				+ CRESCENT_WIDEN * band;
		Plateau plateau = plateau(blockX, blockZ, variety);
		double worn = Math.max(wear, 0.6 * band) * plateau.eaten;
		double size = plateau.size;
		double depth = halfWidth + worn * SHRINK * size / 2 - plateau.cell.edge() * size;
		//an unworn plateau never reaches this
		double rounded = plateau.cell.f1 * size - size * (0.9 - ROUNDING * worn);
		double main = halfWidth * MAIN_WIDTH * Math.min(1, 3 * variety) - plateau.broad.edge() * BROAD_CELL;
		double crackle = Math.max(Math.max(depth, rounded), main) * ramp - (1 - ramp) * 8;
		double narak = narakEdge(blockX, blockZ);
		if (narak < 0)
		{
			return narak;
		}
		double narakMoat = NARAK_MOAT - Math.abs(narak - NARAK_MOAT);
		double fromGate = fromGate(blockX, blockZ);
		double ring = MOAT - Math.abs(fromGate - ISLAND - MOAT);
		if (fromGate < ISLAND + MOAT)
		{
			return ring;
		}
		double tower = towerEdge(blockX, blockZ);
		if (tower < 0)
		{
			return tower;
		}
		double towerMoat = TOWER_MOAT - Math.abs(tower - TOWER_MOAT);
		return Math.max(Math.max(crackle, narakMoat), Math.max(ring, towerMoat));
	}

	//negative inside the rim
	public static double narakEdge(int blockX, int blockZ)
	{
		double wobble = NARAK_WOBBLE * WIDTH_NOISE.getValue(blockX / NARAK_WOBBLE_PERIOD + 500,
				blockZ / NARAK_WOBBLE_PERIOD + 500);
		return fromNarak(blockX, blockZ) - NARAK - wobble;
	}

	public static double fromGate(int blockX, int blockZ)
	{
		BlockPos gate = RosharMap.get().narakGateSite();
		double dx = blockX - gate.getX();
		double dz = blockZ - gate.getZ();
		return Math.sqrt(dx * dx + dz * dz);
	}

	//negative inside the rim
	public static double towerEdge(int blockX, int blockZ)
	{
		BlockPos site = RosharMap.get().towerSite();
		if (site == null)
		{
			return Double.MAX_VALUE;
		}
		double x = blockX - site.getX();
		double z = blockZ - site.getZ();
		if (x * x + z * z > TOWER_REACH * TOWER_REACH)
		{
			return Double.MAX_VALUE;
		}
		double nearest = Double.MAX_VALUE;
		boolean inside = false;
		for (int i = 0, j = TOWER_X.length - 1; i < TOWER_X.length; j = i++)
		{
			double ax = TOWER_X[j];
			double az = TOWER_Z[j];
			double ex = TOWER_X[i] - ax;
			double ez = TOWER_Z[i] - az;
			double t = Mth.clamp(((x - ax) * ex + (z - az) * ez) / (ex * ex + ez * ez), 0, 1);
			double dx = x - ax - ex * t;
			double dz = z - az - ez * t;
			nearest = Math.min(nearest, dx * dx + dz * dz);
			if ((TOWER_Z[i] > z) != (az > z) && x < ax + ex * (z - az) / ez)
			{
				inside = !inside;
			}
		}
		double wobble = TOWER_WOBBLE * WIDTH_NOISE.getValue(blockX / TOWER_WOBBLE_PERIOD + 300,
				blockZ / TOWER_WOBBLE_PERIOD + 300);
		return (inside ? -Math.sqrt(nearest) : Math.sqrt(nearest)) + wobble;
	}

	//0 at the narrow point, 1 at the rising corner
	public static double towerRise(int blockX, int blockZ)
	{
		BlockPos site = RosharMap.get().towerSite();
		double ax = TOWER_X[TOWER_PEAK] - TOWER_X[0];
		double az = TOWER_Z[TOWER_PEAK] - TOWER_Z[0];
		double t = ((blockX - site.getX() - TOWER_X[0]) * ax + (blockZ - site.getZ() - TOWER_Z[0]) * az)
				/ (ax * ax + az * az);
		return Mth.clamp(t, 0, 1);
	}

	public static double plateauLift(int blockX, int blockZ)
	{
		double crater = fromCrater(blockX, blockZ);
		if (crater < CRATER_OUTER + CRATER_BLEND)
		{
			return craterLift(blockX, blockZ, crater);
		}
		if (narakEdge(blockX, blockZ) < 0)
		{
			return NARAK_LIFT;
		}
		if (fromGate(blockX, blockZ) < ISLAND + MOAT)
		{
			return ISLAND_LIFT;
		}
		if (towerEdge(blockX, blockZ) < 0)
		{
			double t = towerRise(blockX, blockZ);
			return TOWER_LIFT + TOWER_RISE * t * t * t * t;
		}
		Plateau plateau = plateau(blockX, blockZ, variety(blockX));
		return Mth.lerp(unit(plateau.cell.id, 17), LIFT_LOW, LIFT_HIGH);
	}

	public static double fromNarak(int blockX, int blockZ)
	{
		BlockPos narak = RosharMap.get().narakSite();
		double dx = blockX - narak.getX();
		double dz = blockZ - narak.getZ();
		return Math.sqrt(dx * dx + dz * dz);
	}

	private static double halfWidth(int blockX, int blockZ, double widen)
	{
		BlockPos narak = RosharMap.get().narakSite();
		double dx = blockX - narak.getX();
		double dz = blockZ - narak.getZ();
		return HALF_WIDTH * (0.55 + 0.45 * turnNoise(dx, dz, WIDTH_PERIOD, 0))
				* (1 + (ERODED_WIDTH - 1) * widen);
	}

	private static Plateau plateau(int blockX, int blockZ, double variety)
	{
		BlockPos narak = RosharMap.get().narakSite();
		double dx = blockX - narak.getX();
		double dz = blockZ - narak.getZ();
		//unturned, storms don't respect the pattern
		double wear = Mth.clamp(0.5 + 1.2 * WEAR_NOISE.getValue(dx / WEAR_PERIOD, dz / WEAR_PERIOD), 0, 1);
		//outlines wander to read as worn rock
		double r = Math.max(1, Math.sqrt(dx * dx + dz * dz));
		double out = BROAD_WOBBLE * turnNoise(dx, dz, BROAD_WOBBLE_PERIOD, 50);
		double round = BROAD_WOBBLE * turnNoise(dx, dz, BROAD_WOBBLE_PERIOD, -50);
		double bx = dx + (out * dx - round * dz) / r;
		double bz = dz + (out * dz + round * dx) / r;
		Cell broad = cell(bx / BROAD_CELL, bz / BROAD_CELL);
		if (unit(broad.id, 7) < BROAD_SHARE * variety * variety)
		{
			return new Plateau(broad, broad, BROAD_CELL, 0.15 * unit(broad.id, 11));
		}
		Cell fine = cell(dx / CELL, dz / CELL);
		return new Plateau(fine, broad, CELL, (0.2 + 0.8 * unit(fine.id, 13)) * wear);
	}

	//same id a quarter turn round narak
	public static long crackleId(int blockX, int blockZ)
	{
		BlockPos narak = RosharMap.get().narakSite();
		return cell((blockX - narak.getX()) / CELL, (blockZ - narak.getZ()) / CELL).id;
	}

	//repeats each quarter turn round narak with no seam
	private static double turnNoise(double dx, double dz, double period, double salt)
	{
		double r = Math.sqrt(dx * dx + dz * dz);
		if (r < 1)
		{
			return WIDTH_NOISE.getValue(salt, 0, 0);
		}
		double c = dx / r;
		double s = dz / r;
		double cos4 = 8 * c * c * c * c - 8 * c * c + 1;
		double sin4 = 4 * c * s * (c * c - s * s);
		double ring = r / (4 * period);
		return WIDTH_NOISE.getValue(r / period + salt, ring * cos4, ring * sin4);
	}

	private record Plateau(Cell cell, Cell broad, double size, double eaten)
	{
	}


	//-1 at the west rim, 0 at narak, 1 at the east rim
	private static double across(int blockX)
	{
		RosharMap map = RosharMap.get();
		return (blockX - map.narakSite().getX()) / (double) map.shatteredRadius();
	}

	//0 at the west rim, 1 from narak on
	public static double variety(int blockX)
	{
		double t = Mth.clamp(across(blockX) + 1, 0, 1);
		return t * t * (3 - 2 * t);
	}

	//0 up to narak, 1 at the east rim
	public static double wear(int blockX)
	{
		double t = Mth.clamp(across(blockX), 0, 1);
		return t * t * (3 - 2 * t);
	}

	private static final class Camps
	{
		private static final double EAST = RosharMap.get().warcamps().stream()
				.mapToDouble(BlockPos::getX).max().orElse(-Double.MAX_VALUE) + CRATER_OUTER + CRATER_BLEND;
	}

	public static double fromCrater(int blockX, int blockZ)
	{
		if (blockX > Camps.EAST)
		{
			return Double.MAX_VALUE;
		}
		double best = Double.MAX_VALUE;
		for (BlockPos c : RosharMap.get().warcamps())
		{
			double dx = blockX - c.getX();
			double dz = blockZ - c.getZ();
			best = Math.min(best, dx * dx + dz * dz);
		}
		return Math.sqrt(best);
	}

	private static double craterLift(int blockX, int blockZ, double crater)
	{
		double wall = Mth.clamp((crater - CRATER_FLOOR) / (CRATER_OUTER - CRATER_FLOOR), 0, 1);
		double ridge = Math.sin(Math.PI * wall);
		BlockPos narak = RosharMap.get().narakSite();
		BlockPos c = nearestCrater(blockX, blockZ);
		double ox = blockX - c.getX();
		double oz = blockZ - c.getZ();
		double tx = narak.getX() - c.getX();
		double tz = narak.getZ() - c.getZ();
		double facing = (ox * tx + oz * tz) / Math.max(1, Math.sqrt(ox * ox + oz * oz) * Math.sqrt(tx * tx + tz * tz));
		double standing = 1 - Mth.clamp((facing - CRATER_OPEN + 0.2) / 0.4, 0, 1);
		return CRATER_FLOOR_LIFT + CRATER_WALL_LIFT * ridge * standing;
	}

	private static BlockPos nearestCrater(int blockX, int blockZ)
	{
		BlockPos best = null;
		double bestD = Double.MAX_VALUE;
		for (BlockPos c : RosharMap.get().warcamps())
		{
			double dx = blockX - c.getX();
			double dz = blockZ - c.getZ();
			double d = dx * dx + dz * dz;
			if (d < bestD)
			{
				bestD = d;
				best = c;
			}
		}
		return best;
	}

	//only the half facing narak shows
	public static double crescentBand(int blockX, int blockZ)
	{
		RosharMap map = RosharMap.get();
		double radius = map.shatteredRadius();
		double dx = Math.abs(blockX - map.narakSite().getX());
		double dz = Math.abs(blockZ - map.narakSite().getZ());
		//fold all four onto the first quarter
		double c = CRESCENT_OFF * radius * Math.sqrt(0.5);
		double ox = dx - c;
		double oz = dz - c;
		double d = Math.sqrt(ox * ox + oz * oz);
		double off = Math.abs(d - CRESCENT_RING * radius);
		if (off >= CRESCENT_BAND)
		{
			return 0;
		}
		double facing = -(ox + oz) / Math.max(1, d * Math.sqrt(2));
		double half = Mth.clamp((facing + 0.2) / 0.4, 0, 1);
		double across = 1 - off / CRESCENT_BAND;
		return across * across * (3 - 2 * across) * half;
	}

	public static boolean inChasm(int blockX, int blockZ)
	{
		return chasmDepth(blockX, blockZ) > 0;
	}

	private static double unit(long cell, int salt)
	{
		long h = mix(cell + salt * 0x632BE59BD9B4E019L);
		return (h >>> 11) * 0x1.0p-53;
	}

	private static double seedX(int i, long h)
	{
		return i + 0.5 + JITTER * (((h & 0xFFFF) / 65535.0) - 0.5);
	}

	private static double seedZ(int j, long h)
	{
		return j + 0.5 + JITTER * ((((h >>> 16) & 0xFFFF) / 65535.0) - 0.5);
	}

	//distances in cell units
	private record Cell(double f1, double f2, long id)
	{
		private double edge()
		{
			return (f2 - f1) / 2;
		}
	}

	//one quarter draws seeds, the rest turn them
	private static Cell cell(double x, double z)
	{
		int cx = Mth.floor(x);
		int cz = Mth.floor(z);
		double f1 = Double.MAX_VALUE;
		double f2 = Double.MAX_VALUE;
		long id = 0;
		for (int i = cx - 1; i <= cx + 1; i++)
		{
			for (int j = cz - 1; j <= cz + 1; j++)
			{
				int ci;
				int cj;
				int turns;
				if (i >= 0 && j >= 0)
				{
					ci = i;
					cj = j;
					turns = 0;
				}
				else if (j >= 0)
				{
					ci = j;
					cj = -i - 1;
					turns = 1;
				}
				else if (i < 0)
				{
					ci = -i - 1;
					cj = -j - 1;
					turns = 2;
				}
				else
				{
					ci = -j - 1;
					cj = i;
					turns = 3;
				}
				long h = hash(ci, cj);
				double sx = seedX(ci, h);
				double sz = seedZ(cj, h);
				//a quarter turn takes x z to -z x
				double px = switch (turns)
				{
					case 1 -> -sz;
					case 2 -> -sx;
					case 3 -> sz;
					default -> sx;
				};
				double pz = switch (turns)
				{
					case 1 -> sx;
					case 2 -> -sz;
					case 3 -> -sx;
					default -> sz;
				};
				double dx = x - px;
				double dz = z - pz;
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d < f1)
				{
					f2 = f1;
					f1 = d;
					id = h;
				}
				else if (d < f2)
				{
					f2 = d;
				}
			}
		}
		return new Cell(f1, f2, id);
	}

	private static long hash(int i, int j)
	{
		return mix(i * 0x9E3779B97F4A7C15L ^ j * 0xC2B2AE3D27D4EB4FL);
	}

	private static long mix(long h)
	{
		h ^= h >>> 31;
		h *= 0xBF58476D1CE4E5B9L;
		return h ^ (h >>> 29);
	}
}
