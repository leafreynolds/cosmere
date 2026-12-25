package leaf.cosmere.surgebinding.common.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.Locale;

//the city climbs the cleft up from the tarat sea
public record KharbranthCleft(Channel channel, DensityFunction argument, int topY, int floorY,
                              int depthFromY, int depthToY) implements DensityFunction
{
	public static final MapCodec<KharbranthCleft> MAP_CODEC =
			RecordCodecBuilder.mapCodec(i -> i.group(
					Channel.CODEC.fieldOf("channel").forGetter(KharbranthCleft::channel),
					DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(KharbranthCleft::argument),
					Codec.INT.fieldOf("top_y").forGetter(KharbranthCleft::topY),
					Codec.INT.fieldOf("floor_y").forGetter(KharbranthCleft::floorY),
					Codec.INT.fieldOf("depth_from_y").forGetter(KharbranthCleft::depthFromY),
					Codec.INT.fieldOf("depth_to_y").forGetter(KharbranthCleft::depthToY)
			).apply(i, KharbranthCleft::new));

	public static final KeyDispatchDataCodec<KharbranthCleft> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

	public static final double LENGTH = 380;
	public static final double MOUTH_HALF = 40;
	public static final double BACK_HALF = 8;
	public static final double FLOOR_RISE = 24;
	//keeps the mouth open to the water
	private static final double MOUTH_OUT = 80;
	private static final double MOUTH_FLARE = 0.5;
	//steep but the city can terrace them
	private static final double LEAN = 0.12;
	private static final double WALL_SLOPE = 0.25;
	private static final SimplexNoise WALL_NOISE = new SimplexNoise(new XoroshiroRandomSource(0x4B484152L));
	private static final double WALL_BUMP = 2.5;
	private static final double WALL_BUMP_PERIOD = 11;

	private static final double MOUNTAIN_BACK = 260;
	private static final double MOUNTAIN_INNER = 260;
	public static final double MOUNTAIN_OUTER = 430;
	private static final double DOME = 20;
	private static final SimplexNoise PEAK_NOISE = new SimplexNoise(new XoroshiroRandomSource(0x50454B53L));
	private static final double PEAK = 12;
	private static final double PEAK_PERIOD = 90;
	//sea cliffs
	private static final double SHORE_OUT = 30;
	private static final double SHORE_RAMP = 90;
	private static final double MOUNTAIN_FACTOR = 10;

	//found once from the map
	private static final class Axis
	{
		private static final int SCAN_DIRS = 72;
		private static final int SCAN_REACH = 800;
		private static final BlockPos SITE = RosharMap.get().physicalSites().get("kharbranth");
		private static final boolean PRESENT = SITE != null;
		private static final double[] SEA = PRESENT ? seaward(SITE) : new double[]{-1, 0};
		private static final double SHORE = PRESENT ? shoreDistance(SITE, SEA) : 0;
		private static final double MOUTH_X = PRESENT ? SITE.getX() + SEA[0] * SHORE : 0;
		private static final double MOUTH_Z = PRESENT ? SITE.getZ() + SEA[1] * SHORE : 0;
		private static final double CENTRE_X = MOUTH_X - SEA[0] * MOUNTAIN_BACK;
		private static final double CENTRE_Z = MOUTH_Z - SEA[1] * MOUNTAIN_BACK;

		//averages directions that reach water about as soon
		private static double[] seaward(BlockPos site)
		{
			RosharMap map = RosharMap.get();
			int[] reach = new int[SCAN_DIRS];
			int best = Integer.MAX_VALUE;
			for (int i = 0; i < SCAN_DIRS; i++)
			{
				double a = Mth.TWO_PI * i / SCAN_DIRS;
				reach[i] = Integer.MAX_VALUE;
				for (int d = 0; d <= SCAN_REACH; d += 16)
				{
					if (map.regionAt(site.getX() + (int) (Math.cos(a) * d),
							site.getZ() + (int) (Math.sin(a) * d)).isWater())
					{
						reach[i] = d;
						break;
					}
				}
				best = Math.min(best, reach[i]);
			}
			if (best == Integer.MAX_VALUE)
			{
				return new double[]{-1, 0};
			}
			double x = 0;
			double z = 0;
			for (int i = 0; i < SCAN_DIRS; i++)
			{
				if (reach[i] <= best + 48)
				{
					double a = Mth.TWO_PI * i / SCAN_DIRS;
					x += Math.cos(a);
					z += Math.sin(a);
				}
			}
			double len = Math.max(1e-6, Math.sqrt(x * x + z * z));
			return new double[]{x / len, z / len};
		}

		private static double shoreDistance(BlockPos site, double[] sea)
		{
			RosharMap map = RosharMap.get();
			for (int d = 0; d <= SCAN_REACH; d += 4)
			{
				if (map.regionAt(site.getX() + (int) (sea[0] * d), site.getZ() + (int) (sea[1] * d)).isWater())
				{
					return d;
				}
			}
			return 0;
		}
	}

	//y unset
	public static BlockPos mouth()
	{
		return BlockPos.containing(Axis.MOUTH_X, 0, Axis.MOUTH_Z);
	}

	//y unset
	public static BlockPos centre()
	{
		return BlockPos.containing(Axis.CENTRE_X, 0, Axis.CENTRE_Z);
	}

	public static double[] seaward()
	{
		return Axis.SEA.clone();
	}

	//t is blocks inland
	public static double halfWidth(double t)
	{
		if (t < 0)
		{
			return MOUTH_HALF - t * MOUTH_FLARE;
		}
		return Mth.lerp(Math.min(t / LENGTH, 1), MOUTH_HALF, BACK_HALF);
	}

	private double offsetForHeight(double y)
	{
		return -(1.5 - 3 * (y - depthFromY) / (depthToY - depthFromY));
	}

	private double floorAt(double t)
	{
		return floorY + FLOOR_RISE * Mth.clamp(t / LENGTH, 0, 1);
	}

	@Override
	public double compute(FunctionContext context)
	{
		double natural = argument.compute(context);
		if (!Axis.PRESENT)
		{
			return natural;
		}
		int x = context.blockX();
		int z = context.blockZ();
		double cx = x - Axis.CENTRE_X;
		double cz = z - Axis.CENTRE_Z;
		double d2 = cx * cx + cz * cz;
		if (d2 >= MOUNTAIN_OUTER * MOUNTAIN_OUTER)
		{
			return natural;
		}
		double mx = x - Axis.MOUTH_X;
		double mz = z - Axis.MOUTH_Z;
		//blocks inland and blocks off the axis
		double t = -(mx * Axis.SEA[0] + mz * Axis.SEA[1]);
		double n = Math.abs(mz * Axis.SEA[0] - mx * Axis.SEA[1]);
		if (channel == Channel.CLEFT)
		{
			return cleft(natural, x, context.blockY(), z, t, n);
		}
		double dist = Math.sqrt(d2);
		double s = Mth.clamp((dist - MOUNTAIN_INNER) / (MOUNTAIN_OUTER - MOUNTAIN_INNER), 0, 1);
		double shore = Mth.clamp((t + SHORE_OUT) / SHORE_RAMP, 0, 1);
		double w = (1 - s * s * (3 - 2 * s)) * shore * shore * (3 - 2 * shore);
		if (w <= 0)
		{
			return natural;
		}
		return switch (channel)
		{
			case OFFSET ->
			{
				double r = dist / MOUNTAIN_OUTER;
				double height = topY - DOME * r * r
						+ PEAK * PEAK_NOISE.getValue(x / PEAK_PERIOD, z / PEAK_PERIOD);
				yield Mth.lerp(w, natural, offsetForHeight(height));
			}
			case FACTOR -> Mth.lerp(w, natural, MOUNTAIN_FACTOR);
			case JAGGEDNESS -> natural * (1 - w);
			case CLEFT -> natural;
		};
	}

	private double cleft(double natural, int x, int y, int z, double t, double n)
	{
		if (natural <= 0 || t < -MOUTH_OUT || y < floorY - 4)
		{
			return natural;
		}
		double floor = floorAt(t);
		double under = Mth.clamp((floor - y) * WALL_SLOPE, -1, 1);
		if (under >= 1)
		{
			return natural;
		}
		double half = halfWidth(t) + Math.max(0, y - floor) * LEAN;
		double past = Math.max(0, t - LENGTH);
		double off = past > 0 ? Math.sqrt(n * n + past * past) : n;
		double inside = half - off;
		if (inside < -WALL_BUMP - 1 / WALL_SLOPE)
		{
			return natural;
		}
		inside += WALL_BUMP * WALL_NOISE.getValue(x / WALL_BUMP_PERIOD, y / WALL_BUMP_PERIOD,
				z / WALL_BUMP_PERIOD);
		double wall = Mth.clamp(-inside * WALL_SLOPE, -1, 1);
		return Math.min(natural, Math.max(wall, under));
	}

	@Override
	public void fillArray(double[] array, ContextProvider contextProvider)
	{
		contextProvider.fillAllDirectly(array, this);
	}

	@Override
	public DensityFunction mapAll(Visitor visitor)
	{
		return visitor.apply(new KharbranthCleft(channel, argument.mapAll(visitor), topY, floorY,
				depthFromY, depthToY));
	}

	@Override
	public double minValue()
	{
		return switch (channel)
		{
			case OFFSET -> Math.min(argument.minValue(), offsetForHeight(depthFromY));
			case FACTOR -> Math.min(argument.minValue(), MOUNTAIN_FACTOR);
			case JAGGEDNESS -> Math.min(argument.minValue(), 0);
			case CLEFT -> Math.min(argument.minValue(), -1);
		};
	}

	@Override
	public double maxValue()
	{
		return switch (channel)
		{
			case OFFSET -> Math.max(argument.maxValue(), offsetForHeight(depthToY));
			case FACTOR -> Math.max(argument.maxValue(), MOUNTAIN_FACTOR);
			case JAGGEDNESS -> Math.max(argument.maxValue(), 0);
			case CLEFT -> argument.maxValue();
		};
	}

	@Override
	public KeyDispatchDataCodec<? extends DensityFunction> codec()
	{
		return CODEC;
	}

	public enum Channel implements StringRepresentable
	{
		OFFSET,
		FACTOR,
		JAGGEDNESS,
		CLEFT;

		public static final Codec<Channel> CODEC = StringRepresentable.fromEnum(Channel::values);

		@Override
		public String getSerializedName()
		{
			return name().toLowerCase(Locale.ROOT);
		}
	}
}
