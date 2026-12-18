package leaf.cosmere.surgebinding.common.worldgen.horneater;

import leaf.cosmere.surgebinding.common.worldgen.RosharMap;
import leaf.cosmere.surgebinding.common.worldgen.RosharRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

//picked from the map alone, never from terrain
public final class HorneaterCalderas
{
	public static final String POOL = "cultivation_perpendicularity";
	public static final double SADDLE_Y = 124;

	private static final double RIM_RADIUS = 190;
	private static final double SIZE_MIN = 0.8;
	private static final double SIZE_MAX = 1.25;
	private static final double WALL_WIDTH = 30;
	private static final double RISE_MIN = 78;
	private static final double RISE_MAX = 100;
	private static final double DROP_MIN = 34;
	private static final double DROP_MAX = 46;
	private static final double FLOOR_FALL = 8;
	//so noise can't spill the lake
	private static final double SHORE_LIFT = 5;
	private static final double LAKE_SHARE_MIN = 0.36;
	//shadesmar's mirror of the lake fades past the shore
	private static final double LAKE_SHORE = 6;
	private static final double LAKE_SHARE_MAX = 0.46;
	private static final double LAKE_DEPTH_MIN = 10;
	private static final double LAKE_DEPTH_MAX = 18;
	private static final double CONE_REACH = 230;

	private static final double POOL_RIM_RADIUS = 340;
	private static final double POOL_WALL_WIDTH = 40;
	private static final double POOL_RISE = 112;
	private static final double POOL_DROP = 48;
	private static final double POOL_FALL = 10;
	private static final double POOL_LAKE_SHARE = 0.56;
	private static final double POOL_LAKE_DEPTH = 24;
	private static final double POOL_CONE_REACH = 320;
	private static final double POOL_CRAG = 30;
	private static final double CRAG_FREQ = 6.5;

	private static final SimplexNoise SHAPE_NOISE = new SimplexNoise(new XoroshiroRandomSource(0x43414C44L));
	private static final double WOBBLE = 0.09;
	private static final double WOBBLE_FREQ = 1.3;
	private static final double WOBBLE_FINE = 0.03;
	private static final double WOBBLE_FINE_FREQ = 3.7;
	private static final double WOBBLE_MAX = 1 + WOBBLE + WOBBLE_FINE;
	private static final SimplexNoise RIM_NOISE = new SimplexNoise(new XoroshiroRandomSource(0x52494D53L));
	private static final double RIM_VARY = 7;
	private static final double RIM_FREQ = 2.2;
	private static final double GULLY = 5;
	private static final double GULLY_FREQ = 14;
	private static final double GULLY_BEND = 140;
	private static final double CONE_POW = 1.7;
	private static final double FADE_FROM = 0.55;
	private static final SimplexNoise FLOOR_NOISE = new SimplexNoise(new XoroshiroRandomSource(0x464C4F52L));
	private static final double FLOOR_ROLL = 2.5;
	private static final double FLOOR_PERIOD = 90;
	private static final double TERRACE = 3;
	private static final double BOWL = 0.6;
	private static final double WARM_WALL = 0.35;

	private static final int STEP = 128;
	private static final int JITTER = 48;
	private static final double MIN_MOUNTAIN = 0.7;
	//rivers would breach a rim or drain a lake
	private static final double MAX_RIVER = 0.1;
	private static final double IN_RANGE = 0.75;
	private static final int RING = 12;
	private static final double SADDLE_GAP = 120;
	private static final int MAX_CALDERAS = 11;
	private static final long SALT = 0x484F524E4541L;

	public record Caldera(int x, int z, boolean pool, double rimRadius, double wallWidth, double rimY,
	                      double floorY, double shoreY, double lakeY, double lakeRadius, double lakeDepth,
	                      double outerRadius, double phaseX, double phaseZ)
	{
		public BlockPos centre()
		{
			return new BlockPos(x, 0, z);
		}

		public double wallFoot()
		{
			return rimRadius - wallWidth;
		}

		public double bedY()
		{
			return lakeY - lakeDepth;
		}

		public double stretch(double ux, double uz)
		{
			return 1 + WOBBLE * SHAPE_NOISE.getValue(ux * WOBBLE_FREQ + phaseX, uz * WOBBLE_FREQ + phaseZ)
					+ WOBBLE_FINE * SHAPE_NOISE.getValue(ux * WOBBLE_FINE_FREQ + phaseZ,
					uz * WOBBLE_FINE_FREQ + phaseX);
		}

		//wobble taken out
		public double rho(double dx, double dz)
		{
			double r = Math.sqrt(dx * dx + dz * dz);
			if (r < 1e-3)
			{
				return 0;
			}
			return r / stretch(dx / r, dz / r);
		}

		public double crestY(double ux, double uz)
		{
			double crest = rimY + RIM_VARY * RIM_NOISE.getValue(ux * RIM_FREQ + phaseX, uz * RIM_FREQ + phaseZ);
			if (pool)
			{
				double crag = Math.max(0, RIM_NOISE.getValue(ux * CRAG_FREQ + phaseZ, uz * CRAG_FREQ - phaseX));
				crest += POOL_CRAG * crag * crag;
			}
			return crest;
		}

		//y unset
		public BlockPos at(double angle, double nominal)
		{
			double ux = Math.cos(angle);
			double uz = Math.sin(angle);
			double r = nominal * stretch(ux, uz);
			return BlockPos.containing(x + ux * r, 0, z + uz * r);
		}

		public double heightAt(int bx, int bz)
		{
			double dx = bx - x;
			double dz = bz - z;
			double r = Math.sqrt(dx * dx + dz * dz);
			double ux = r < 1e-3 ? 1 : dx / r;
			double uz = r < 1e-3 ? 0 : dz / r;
			double rho = r / stretch(ux, uz);
			if (rho >= rimRadius)
			{
				double t = Math.min(1, (rho - rimRadius) / (outerRadius - rimRadius));
				double cone = SADDLE_Y + (crestY(ux, uz) - SADDLE_Y) * Math.pow(1 - t, CONE_POW);
				double bend = rho / GULLY_BEND;
				return cone + GULLY * 4 * t * (1 - t) * SHAPE_NOISE.getValue(
						ux * GULLY_FREQ + phaseX + bend, uz * GULLY_FREQ + phaseZ - bend);
			}
			double foot = wallFoot();
			if (rho >= foot)
			{
				return Mth.lerp(smoothstep((rho - foot) / wallWidth), floorY, crestY(ux, uz));
			}
			if (rho >= lakeRadius)
			{
				double q = (rho - lakeRadius) / (foot - lakeRadius);
				double roll = FLOOR_ROLL * FLOOR_NOISE.getValue(bx / FLOOR_PERIOD, bz / FLOOR_PERIOD);
				double raw = Mth.lerp(q, shoreY, floorY) + roll * 4 * q * (1 - q);
				return terrace(raw);
			}
			double u = rho / lakeRadius;
			return Mth.lerp(smoothstep((1 - u) / BOWL), shoreY, bedY());
		}

		public double weightAt(int bx, int bz)
		{
			double rho = rho(bx - x, bz - z);
			if (rho <= rimRadius)
			{
				return 1;
			}
			double t = (rho - rimRadius) / (outerRadius - rimRadius);
			return 1 - smoothstep((t - FADE_FROM) / (1 - FADE_FROM));
		}

		public boolean warm(int bx, int bz)
		{
			return reaches(bx, bz, wallFoot() + wallWidth * WARM_WALL)
					&& rho(bx - x, bz - z) < wallFoot() + wallWidth * WARM_WALL;
		}

		public boolean inLake(int bx, int bz)
		{
			return reaches(bx, bz, lakeRadius) && rho(bx - x, bz - z) < lakeRadius;
		}

		public double lakeShare(int bx, int bz)
		{
			if (!reaches(bx, bz, lakeRadius + LAKE_SHORE))
			{
				return 0;
			}
			return 1 - smoothstep((rho(bx - x, bz - z) - lakeRadius) / LAKE_SHORE);
		}

		public boolean reaches(int bx, int bz, double nominal)
		{
			double dx = bx - x;
			double dz = bz - z;
			double reach = nominal * WOBBLE_MAX;
			return dx * dx + dz * dz < reach * reach;
		}

		public boolean lakeTouchesChunk(int minX, int minZ)
		{
			double nx = Mth.clamp(x, minX, minX + 15) - x;
			double nz = Mth.clamp(z, minZ, minZ + 15) - z;
			double reach = lakeRadius * WOBBLE_MAX + 1;
			return nx * nx + nz * nz < reach * reach;
		}
	}

	private static final class Lazy
	{
		private static final List<Caldera> ALL = build();
		private static final Caldera POOL_CALDERA = ALL.stream().filter(Caldera::pool).findFirst().orElse(null);
		//fast reject outside every cone
		private static final int MIN_X = (int) Math.floor(ALL.stream()
				.mapToDouble(c -> c.x() - c.outerRadius() * WOBBLE_MAX).min().orElse(0));
		private static final int MAX_X = (int) Math.ceil(ALL.stream()
				.mapToDouble(c -> c.x() + c.outerRadius() * WOBBLE_MAX).max().orElse(-1));
		private static final int MIN_Z = (int) Math.floor(ALL.stream()
				.mapToDouble(c -> c.z() - c.outerRadius() * WOBBLE_MAX).min().orElse(0));
		private static final int MAX_Z = (int) Math.ceil(ALL.stream()
				.mapToDouble(c -> c.z() + c.outerRadius() * WOBBLE_MAX).max().orElse(-1));
		private static final Caldera[] ARRAY = ALL.toArray(new Caldera[0]);
	}

	private HorneaterCalderas()
	{
	}

	//pool first
	public static List<Caldera> all()
	{
		return Lazy.ALL;
	}

	public static Optional<Caldera> pool()
	{
		return Optional.ofNullable(Lazy.POOL_CALDERA);
	}

	//cones never overlap so the first hit wins
	public static Caldera at(int x, int z)
	{
		if (x < Lazy.MIN_X || x > Lazy.MAX_X || z < Lazy.MIN_Z || z > Lazy.MAX_Z)
		{
			return null;
		}
		for (Caldera c : Lazy.ARRAY)
		{
			if (c.reaches(x, z, c.outerRadius()))
			{
				return c;
			}
		}
		return null;
	}

	public static boolean warm(int x, int z)
	{
		Caldera c = at(x, z);
		return c != null && c.warm(x, z);
	}

	private static double smoothstep(double t)
	{
		t = Mth.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	private static double terrace(double y)
	{
		double k = y / TERRACE;
		double step = Math.floor(k);
		return (step + smoothstep((k - step - 0.65) / 0.35)) * TERRACE;
	}

	private static List<Caldera> build()
	{
		RosharMap map = RosharMap.get();
		List<Caldera> out = new ArrayList<>();
		BlockPos site = map.physicalSites().get(POOL);
		if (site != null)
		{
			out.add(pool(site.getX(), site.getZ()));
		}
		int[] box = map.blockBounds(RosharRegion.HORNEATER_PEAKS);
		if (box == null)
		{
			return Collections.unmodifiableList(out);
		}
		//hashed order spreads picks along the range
		List<long[]> candidates = new ArrayList<>();
		for (int gx = box[0]; gx <= box[2]; gx += STEP)
		{
			for (int gz = box[1]; gz <= box[3]; gz += STEP)
			{
				long seed = Mth.getSeed(gx, 0, gz) ^ SALT;
				XoroshiroRandomSource random = new XoroshiroRandomSource(seed);
				int x = gx + random.nextInt(2 * JITTER + 1) - JITTER;
				int z = gz + random.nextInt(2 * JITTER + 1) - JITTER;
				candidates.add(new long[]{x, z, random.nextLong()});
			}
		}
		candidates.sort(Comparator.comparingLong(c -> c[2]));
		for (long[] c : candidates)
		{
			if (out.size() >= MAX_CALDERAS + (site != null ? 1 : 0))
			{
				break;
			}
			Caldera next = ordinary((int) c[0], (int) c[1], c[2]);
			if (spaced(out, next) && fits(map, next))
			{
				out.add(next);
			}
		}
		return Collections.unmodifiableList(out);
	}

	private static Caldera pool(int x, int z)
	{
		double rimY = SADDLE_Y + POOL_RISE;
		double floorY = rimY - POOL_DROP;
		double shoreY = floorY - POOL_FALL;
		double lakeRadius = POOL_LAKE_SHARE * (POOL_RIM_RADIUS - POOL_WALL_WIDTH);
		return new Caldera(x, z, true, POOL_RIM_RADIUS, POOL_WALL_WIDTH, rimY, floorY, shoreY,
				shoreY - SHORE_LIFT, lakeRadius, POOL_LAKE_DEPTH, POOL_RIM_RADIUS + POOL_CONE_REACH, 31.3, -17.9);
	}

	private static Caldera ordinary(int x, int z, long seed)
	{
		XoroshiroRandomSource random = new XoroshiroRandomSource(seed);
		double size = Mth.lerp(random.nextDouble(), SIZE_MIN, SIZE_MAX);
		double rimRadius = RIM_RADIUS * size;
		double rimY = SADDLE_Y + Mth.lerp(random.nextDouble(), RISE_MIN, RISE_MAX);
		double floorY = rimY - Mth.lerp(random.nextDouble(), DROP_MIN, DROP_MAX);
		double shoreY = floorY - FLOOR_FALL;
		double lakeRadius = Mth.lerp(random.nextDouble(), LAKE_SHARE_MIN, LAKE_SHARE_MAX)
				* (rimRadius - WALL_WIDTH);
		double depth = Mth.lerp(random.nextDouble(), LAKE_DEPTH_MIN, LAKE_DEPTH_MAX);
		return new Caldera(x, z, false, rimRadius, WALL_WIDTH, rimY, floorY, shoreY, shoreY - SHORE_LIFT,
				lakeRadius, depth, rimRadius + CONE_REACH * size,
				random.nextDouble() * 100, random.nextDouble() * 100);
	}

	private static boolean spaced(List<Caldera> placed, Caldera next)
	{
		for (Caldera c : placed)
		{
			double gap = (c.outerRadius() + next.outerRadius()) * WOBBLE_MAX + SADDLE_GAP;
			if (Mth.square((double) c.x() - next.x()) + Mth.square((double) c.z() - next.z()) < gap * gap)
			{
				return false;
			}
		}
		return true;
	}

	private static boolean fits(RosharMap map, Caldera c)
	{
		if (map.regionAt(c.x(), c.z()) != RosharRegion.HORNEATER_PEAKS
				|| map.mountain(c.x(), c.z()) < MIN_MOUNTAIN
				|| map.river(c.x(), c.z()) > MAX_RIVER)
		{
			return false;
		}
		for (int i = 0; i < RING; i++)
		{
			double a = Mth.TWO_PI * i / RING;
			double ux = Math.cos(a);
			double uz = Math.sin(a);
			double cone = c.outerRadius() * IN_RANGE;
			if (map.regionAt(c.x() + (int) (ux * cone), c.z() + (int) (uz * cone)) != RosharRegion.HORNEATER_PEAKS)
			{
				return false;
			}
			for (double r : new double[]{c.rimRadius() * 0.5, c.rimRadius(), c.rimRadius() + 40})
			{
				if (map.river(c.x() + (int) (ux * r), c.z() + (int) (uz * r)) > MAX_RIVER)
				{
					return false;
				}
			}
		}
		return true;
	}
}
