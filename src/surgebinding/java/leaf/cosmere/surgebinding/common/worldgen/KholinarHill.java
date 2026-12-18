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

//sits under the rivers so they still carve through
public record KholinarHill(Channel channel, DensityFunction argument, int cityY, int hillY,
                           int depthFromY, int depthToY) implements DensityFunction
{
	public static final MapCodec<KholinarHill> MAP_CODEC =
			RecordCodecBuilder.mapCodec(i -> i.group(
					Channel.CODEC.fieldOf("channel").forGetter(KholinarHill::channel),
					DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(KholinarHill::argument),
					Codec.INT.fieldOf("city_y").forGetter(KholinarHill::cityY),
					Codec.INT.fieldOf("hill_y").forGetter(KholinarHill::hillY),
					Codec.INT.fieldOf("depth_from_y").forGetter(KholinarHill::depthFromY),
					Codec.INT.fieldOf("depth_to_y").forGetter(KholinarHill::depthToY)
			).apply(i, KholinarHill::new));

	public static final KeyDispatchDataCodec<KholinarHill> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

	//even so the city middle lands on a whole block
	public static final int HILL_OFF = 184;
	public static final double HILL_TOP = 45;
	public static final double HILL_BASE = 150;
	public static final double RISE_INNER = 300;
	public static final double RISE_OUTER = 440;
	//gone on the hill so it stays highest
	private static final SimplexNoise ROLL_NOISE = new SimplexNoise(new XoroshiroRandomSource(0x4B484F4CL));
	private static final double ROLL = 6;
	private static final double ROLL_PERIOD = 140;
	//smooth enough to build on
	private static final double CITY_FACTOR = 12;
	private static final int SCAN_STEP = 24;

	//found once from the map
	private static final class Site
	{
		private static final BlockPos GATE = RosharMap.get().physicalSites().get("kholinar");
		private static final boolean PRESENT = GATE != null;
		private static final int[] HILLWARD = PRESENT ? hillward(GATE) : new int[]{1, 0};
		private static final int HILL_X = PRESENT ? GATE.getX() + HILLWARD[0] * HILL_OFF : 0;
		private static final int HILL_Z = PRESENT ? GATE.getZ() + HILLWARD[1] * HILL_OFF : 0;
		private static final int CENTRE_X = PRESENT ? (GATE.getX() + HILL_X) / 2 : 0;
		private static final int CENTRE_Z = PRESENT ? (GATE.getZ() + HILL_Z) / 2 : 0;

		//square to the grid, the driest side wins
		private static int[] hillward(BlockPos gate)
		{
			RosharMap map = RosharMap.get();
			int[][] sides = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
			int[] best = sides[0];
			double bestWet = Double.MAX_VALUE;
			int reach = (int) HILL_BASE;
			for (int[] side : sides)
			{
				int hx = gate.getX() + side[0] * HILL_OFF;
				int hz = gate.getZ() + side[1] * HILL_OFF;
				double wet = 0;
				for (int dx = -reach; dx <= reach; dx += SCAN_STEP)
				{
					for (int dz = -reach; dz <= reach; dz += SCAN_STEP)
					{
						if (dx * dx + dz * dz > reach * reach)
						{
							continue;
						}
						wet += map.river(hx + dx, hz + dz);
						if (map.regionAt(hx + dx, hz + dz).isWater())
						{
							wet += 1;
						}
					}
				}
				if (wet < bestWet)
				{
					bestWet = wet;
					best = side;
				}
			}
			return best;
		}
	}

	//y unset
	public static BlockPos hill()
	{
		return new BlockPos(Site.HILL_X, 0, Site.HILL_Z);
	}

	//halfway from gate to hill, y unset
	public static BlockPos centre()
	{
		return new BlockPos(Site.CENTRE_X, 0, Site.CENTRE_Z);
	}

	public static int[] hillward()
	{
		return Site.HILLWARD.clone();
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

	private double heightAt(int x, int z)
	{
		double hx = x - Site.HILL_X;
		double hz = z - Site.HILL_Z;
		double h = 1 - smoothstep((Math.sqrt(hx * hx + hz * hz) - HILL_TOP) / (HILL_BASE - HILL_TOP));
		double city = cityY + ROLL * ROLL_NOISE.getValue(x / ROLL_PERIOD, z / ROLL_PERIOD);
		return Mth.lerp(h, city, hillY);
	}

	@Override
	public double compute(FunctionContext context)
	{
		double natural = argument.compute(context);
		if (!Site.PRESENT)
		{
			return natural;
		}
		int x = context.blockX();
		int z = context.blockZ();
		double cx = x - Site.CENTRE_X;
		double cz = z - Site.CENTRE_Z;
		double d2 = cx * cx + cz * cz;
		if (d2 >= RISE_OUTER * RISE_OUTER)
		{
			return natural;
		}
		double w = 1 - smoothstep((Math.sqrt(d2) - RISE_INNER) / (RISE_OUTER - RISE_INNER));
		if (w <= 0)
		{
			return natural;
		}
		return switch (channel)
		{
			case OFFSET -> Mth.lerp(w, natural, offsetForHeight(heightAt(x, z)));
			case FACTOR -> Mth.lerp(w, natural, CITY_FACTOR);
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
		return visitor.apply(new KholinarHill(channel, argument.mapAll(visitor), cityY, hillY,
				depthFromY, depthToY));
	}

	@Override
	public double minValue()
	{
		return switch (channel)
		{
			case OFFSET -> Math.min(argument.minValue(), offsetForHeight(Math.min(cityY - ROLL, hillY)));
			case FACTOR -> Math.min(argument.minValue(), CITY_FACTOR);
			case JAGGEDNESS -> Math.min(argument.minValue(), 0);
		};
	}

	@Override
	public double maxValue()
	{
		return switch (channel)
		{
			case OFFSET -> Math.max(argument.maxValue(), offsetForHeight(Math.max(cityY + ROLL, hillY)));
			case FACTOR -> Math.max(argument.maxValue(), CITY_FACTOR);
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
