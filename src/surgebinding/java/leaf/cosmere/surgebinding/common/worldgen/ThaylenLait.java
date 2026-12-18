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

//terraced bowl walled by mountains, open to the sea
public record ThaylenLait(Channel channel, DensityFunction argument, int shoreY, int wardY, int ridgeY,
                          int depthFromY, int depthToY) implements DensityFunction
{
	public static final MapCodec<ThaylenLait> MAP_CODEC =
			RecordCodecBuilder.mapCodec(i -> i.group(
					Channel.CODEC.fieldOf("channel").forGetter(ThaylenLait::channel),
					DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(ThaylenLait::argument),
					Codec.INT.fieldOf("shore_y").forGetter(ThaylenLait::shoreY),
					Codec.INT.fieldOf("ward_y").forGetter(ThaylenLait::wardY),
					Codec.INT.fieldOf("ridge_y").forGetter(ThaylenLait::ridgeY),
					Codec.INT.fieldOf("depth_from_y").forGetter(ThaylenLait::depthFromY),
					Codec.INT.fieldOf("depth_to_y").forGetter(ThaylenLait::depthToY)
			).apply(i, ThaylenLait::new));

	public static final KeyDispatchDataCodec<ThaylenLait> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

	public static final double BOWL_DEPTH = 280;
	public static final double BOWL_HALF = 220;
	//in bowl sizes
	private static final double RIM = 0.4;
	private static final double FADE = 0.7;
	private static final double TERRACE = 6;
	private static final double TERRACE_SHARE = 0.6;
	private static final SimplexNoise PEAK_NOISE = new SimplexNoise(new XoroshiroRandomSource(0x5448414CL));
	private static final double PEAK = 14;
	private static final double PEAK_PERIOD = 80;
	//fades out past the shore
	private static final double SHORE_OUT = 20;
	private static final double SHORE_RAMP = 60;
	//smooth wards, rougher walls
	private static final double WARD_FACTOR = 12;
	private static final double WALL_FACTOR = 8;

	//found once from the map
	private static final class Axis
	{
		private static final int SCAN_DIRS = 72;
		private static final int SCAN_REACH = 800;
		private static final BlockPos SITE = RosharMap.get().physicalSites().get("thaylen_city");
		private static final boolean PRESENT = SITE != null;
		private static final double[] SEA = PRESENT ? seaward(SITE) : new double[]{-1, 0};
		private static final double SHORE = PRESENT ? shoreDistance(SITE, SEA) : 0;
		private static final double MOUTH_X = PRESENT ? SITE.getX() + SEA[0] * SHORE : 0;
		private static final double MOUTH_Z = PRESENT ? SITE.getZ() + SEA[1] * SHORE : 0;

		//average of the nearest water directions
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

	public static double[] seaward()
	{
		return Axis.SEA.clone();
	}

	private double offsetForHeight(double y)
	{
		return -(1.5 - 3 * (y - depthFromY) / (depthToY - depthFromY));
	}

	private static double smoothstep(double t)
	{
		t = Mth.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	private double wardAt(double t)
	{
		double y = Mth.lerp(Mth.clamp(t / BOWL_DEPTH, 0, 1), shoreY, wardY);
		double stepped = Math.floor(y / TERRACE) * TERRACE + TERRACE * smoothstep((y % TERRACE) / TERRACE);
		return Mth.lerp(TERRACE_SHARE, y, stepped);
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
		double mx = x - Axis.MOUTH_X;
		double mz = z - Axis.MOUTH_Z;
		//inland and across the axis
		double t = -(mx * Axis.SEA[0] + mz * Axis.SEA[1]);
		double n = mz * Axis.SEA[0] - mx * Axis.SEA[1];
		//1 at the bowl's edge
		double e = Math.sqrt(Math.pow(n / BOWL_HALF, 2) + Math.pow(Math.max(t, 0) / BOWL_DEPTH, 2));
		if (e >= 1 + RIM + FADE)
		{
			return natural;
		}
		double shore = smoothstep((t + SHORE_OUT) / SHORE_RAMP);
		double w = (1 - smoothstep((e - 1 - RIM) / FADE)) * shore;
		if (w <= 0)
		{
			return natural;
		}
		//0 on the wards, 1 on the ridge
		double wall = smoothstep((e - 1) / RIM);
		return switch (channel)
		{
			case OFFSET ->
			{
				double edge = wardAt(Math.min(t, BOWL_DEPTH));
				double ridge = ridgeY + PEAK * PEAK_NOISE.getValue(x / PEAK_PERIOD, z / PEAK_PERIOD);
				yield Mth.lerp(w, natural, offsetForHeight(Mth.lerp(wall, e < 1 ? wardAt(t) : edge, ridge)));
			}
			case FACTOR -> Mth.lerp(w, natural, Mth.lerp(wall, WARD_FACTOR, WALL_FACTOR));
			case JAGGEDNESS -> natural * (1 - w);
		};
	}

	@Override
	public void fillArray(double[] array, ContextProvider contextProvider)
	{
		contextProvider.fillAllDirectly(array, this);
	}

	@Override
	public DensityFunction mapAll(Visitor visitor)
	{
		return visitor.apply(new ThaylenLait(channel, argument.mapAll(visitor), shoreY, wardY, ridgeY,
				depthFromY, depthToY));
	}

	@Override
	public double minValue()
	{
		return switch (channel)
		{
			case OFFSET -> Math.min(argument.minValue(), offsetForHeight(Math.min(shoreY, ridgeY - PEAK)));
			case FACTOR -> Math.min(argument.minValue(), WALL_FACTOR);
			case JAGGEDNESS -> Math.min(argument.minValue(), 0);
		};
	}

	@Override
	public double maxValue()
	{
		return switch (channel)
		{
			case OFFSET -> Math.max(argument.maxValue(), offsetForHeight(ridgeY + PEAK));
			case FACTOR -> Math.max(argument.maxValue(), WARD_FACTOR);
			case JAGGEDNESS -> argument.maxValue();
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
		JAGGEDNESS;

		public static final Codec<Channel> CODEC = StringRepresentable.fromEnum(Channel::values);

		@Override
		public String getSerializedName()
		{
			return name().toLowerCase(Locale.ROOT);
		}
	}
}
