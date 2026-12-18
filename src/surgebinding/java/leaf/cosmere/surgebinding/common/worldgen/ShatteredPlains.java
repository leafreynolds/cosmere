/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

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

//lifts plateaus through vanilla's terrain inputs, then cuts chasms
public record ShatteredPlains(Channel channel, DensityFunction argument, int plateauY, int floorY,
                              int depthFromY, int depthToY) implements DensityFunction
{
	public static final MapCodec<ShatteredPlains> MAP_CODEC =
			RecordCodecBuilder.mapCodec(i -> i.group(
					Channel.CODEC.fieldOf("channel").forGetter(ShatteredPlains::channel),
					DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(ShatteredPlains::argument),
					Codec.INT.fieldOf("plateau_y").forGetter(ShatteredPlains::plateauY),
					Codec.INT.fieldOf("floor_y").forGetter(ShatteredPlains::floorY),
					Codec.INT.fieldOf("depth_from_y").forGetter(ShatteredPlains::depthFromY),
					Codec.INT.fieldOf("depth_to_y").forGetter(ShatteredPlains::depthToY)
			).apply(i, ShatteredPlains::new));

	public static final KeyDispatchDataCodec<ShatteredPlains> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

	//under urithiru's so tops keep some texture
	private static final double PLATEAU_FACTOR = 20;
	private static final double WALL_SLOPE = 0.25;
	private static final SimplexNoise FLOOR_NOISE = new SimplexNoise(new XoroshiroRandomSource(0x464C4F4F52L));
	private static final double FLOOR_SWING = 9;
	private static final double FLOOR_PERIOD = 320;
	private static final double FLOOR_ROUGH = 2.5;
	private static final double FLOOR_ROUGH_PERIOD = 30;
	private static final double ERODED_FILL = 8;
	private static final double TALUS_REACH = 6;
	private static final double TALUS_SLOPE = 1.4;
	private static final double FLOOR_DROP = 8;
	private static final SimplexNoise WALL_NOISE = new SimplexNoise(new XoroshiroRandomSource(0x57414C4CL));
	private static final double WALL_BUMP = 4;
	private static final double WALL_BUMP_PERIOD = 12;
	private static final double WALL_GRAIN = 1.5;
	private static final double WALL_GRAIN_PERIOD = 4;
	private static final double STRATA_JUT = 2.5;
	private static final double STRATA_PERIOD = 80;
	private static final double STRATA_THICKNESS = 4;
	private static final double WALL_REACH = WALL_BUMP + WALL_GRAIN + STRATA_JUT;
	private static final double SATURATE = 1 / WALL_SLOPE;
	private static final double MIN_GAP = 1.5;
	//roshar sits low
	private static final double CAVE_CEILING = 10;
	private static final double CAVE_FADE = 16;
	private static final double CAVE_CLOSE = 4;
	//any bigger snaps tops flat to cell corners
	private static final double CAVE_SHUT = 1.5625;
	private static final SimplexNoise RELIEF_NOISE = new SimplexNoise(new XoroshiroRandomSource(0x52454C46L));
	private static final double ROLL = 2.5;
	private static final double ROLL_PERIOD = 48;
	private static final double BUMP = 1.2;
	private static final double BUMP_PERIOD = 14;
	private static final double RISE = 16;
	private static final double RISE_PERIOD = 90;
	private static final double RISE_SHARE = 0.55;
	//the camps were built on crater floors
	private static final double CRATER_RELIEF = 0.3;

	//the five's spire, a crem stalagmite
	private static final double SPIRE_BASE = 13;
	private static final double SPIRE_TOP = 4;
	private static final double SPIRE_HEIGHT = 60;
	//so it never floats
	private static final double SPIRE_SINK = 6;
	private static final double SPIRE_LUMP = 1.2;
	private static final double SPIRE_LUMP_PERIOD = 7;
	private static final double STEP_TURN = 24;
	private static final double STEP_HEADROOM = 3;
	private static final double STEP_DEPTH = 2;
	//under final density's own top
	private static final double SPIRE_SOLID = 0.4;

	private double offsetForHeight(double y)
	{
		return -(1.5 - 3 * (y - depthFromY) / (depthToY - depthFromY));
	}

	private double floorHeight(int x, int z, double depth)
	{
		double swing = FLOOR_SWING * FLOOR_NOISE.getValue(x / FLOOR_PERIOD, z / FLOOR_PERIOD);
		double rough = FLOOR_ROUGH * FLOOR_NOISE.getValue(x / FLOOR_ROUGH_PERIOD + 100,
				z / FLOOR_ROUGH_PERIOD);
		double fill = ERODED_FILL * ShatteredPattern.wear(x);
		double talus = Math.max(0, TALUS_REACH - depth) * TALUS_SLOPE;
		return Math.max(floorY - FLOOR_DROP, floorY + swing + rough + fill) + talus;
	}

	private double wallDepth(int x, int y, int z, double depth)
	{
		double bump = WALL_BUMP * WALL_NOISE.getValue(x / WALL_BUMP_PERIOD, y / WALL_BUMP_PERIOD,
				z / WALL_BUMP_PERIOD);
		double grain = WALL_GRAIN * WALL_NOISE.getValue(x / WALL_GRAIN_PERIOD + 300, y / WALL_GRAIN_PERIOD,
				z / WALL_GRAIN_PERIOD);
		double strata = STRATA_JUT * WALL_NOISE.getValue(x / STRATA_PERIOD + 100, y / STRATA_THICKNESS,
				z / STRATA_PERIOD);
		double pushed = depth + bump + grain + strata;
		return depth > 0 ? Math.max(pushed, Math.min(depth, MIN_GAP)) : pushed;
	}

	private static double relief(int x, int z)
	{
		double roll = ROLL * RELIEF_NOISE.getValue(x / ROLL_PERIOD, z / ROLL_PERIOD);
		double bump = BUMP * RELIEF_NOISE.getValue(x / BUMP_PERIOD + 100, z / BUMP_PERIOD);
		double rise = RISE * Math.max(0,
				RELIEF_NOISE.getValue(x / RISE_PERIOD + 200, z / RISE_PERIOD) - RISE_SHARE);
		return roll + bump + rise;
	}

	private static double plateauRelief(int x, int z)
	{
		double r = relief(x, z);
		return ShatteredPattern.fromCrater(x, z) < ShatteredPattern.CRATER_OUTER ? r * CRATER_RELIEF : r;
	}

	private double spire(int x, int y, int z)
	{
		BlockPos narak = RosharMap.get().narakSite();
		double dx = x - narak.getX();
		double dz = z - narak.getZ();
		double d2 = dx * dx + dz * dz;
		double reach = SPIRE_BASE + SPIRE_LUMP + 1;
		if (d2 > reach * reach)
		{
			return -1;
		}
		double base = plateauY + ShatteredPattern.NARAK_LIFT - SPIRE_SINK;
		double h = (y - base) / (SPIRE_HEIGHT + SPIRE_SINK);
		if (h < 0 || h > 1)
		{
			return -1;
		}
		double r = SPIRE_BASE + (SPIRE_TOP - SPIRE_BASE) * Math.pow(h, 0.6)
				+ SPIRE_LUMP * WALL_NOISE.getValue(x / SPIRE_LUMP_PERIOD + 700, y / SPIRE_LUMP_PERIOD,
				z / SPIRE_LUMP_PERIOD);
		double d = Math.sqrt(d2);
		double solid = r - d;
		if (d > r - STEP_DEPTH)
		{
			double phase = Mth.TWO_PI * (y - base) / STEP_TURN - Math.atan2(dz, dx);
			double around = phase - Mth.TWO_PI * Math.floor(phase / Mth.TWO_PI);
			if (around < Mth.TWO_PI * STEP_HEADROOM / STEP_TURN)
			{
				solid = Math.min(solid, r - STEP_DEPTH - d);
			}
		}
		return Mth.clamp(solid * 0.5, -1, SPIRE_SOLID);
	}

	//chunk fill walks x and z innermost
	private static final ThreadLocal<Column[]> COLUMNS = ThreadLocal.withInitial(() ->
	{
		Column[] table = new Column[256];
		for (int i = 0; i < table.length; i++)
		{
			table[i] = new Column();
		}
		return table;
	});

	private static final class Column
	{
		//copies of this function share columns
		private long settings = Long.MIN_VALUE;
		public int x;
		public int z;
		private double depth;
		public double floor;
	}

	private Column column(Column[] table, int x, int z)
	{
		Column c = table[(x & 15) | (z & 15) << 4];
		long settings = (long) plateauY << 32 | floorY & 0xFFFFFFFFL;
		if (c.settings == settings && c.x == x && c.z == z)
		{
			return c;
		}
		c.settings = settings;
		c.x = x;
		c.z = z;
		c.depth = ShatteredPattern.chasmDepth(x, z);
		c.floor = c.depth > -SATURATE - WALL_REACH ? floorHeight(x, z, c.depth) : Double.NaN;
		return c;
	}

	//positive means no cave
	private static double guarded(double cave, int y)
	{
		return cave + Mth.clamp((y - CAVE_CEILING) / CAVE_FADE, 0, 1) * CAVE_CLOSE;
	}

	@Override
	public double compute(FunctionContext context)
	{
		return compute(context, channel == Channel.CHASMS ? COLUMNS.get() : null);
	}

	private double compute(FunctionContext context, Column[] table)
	{
		if (channel == Channel.CAVES && context.blockY() >= CAVE_CEILING + CAVE_FADE)
		{
			return CAVE_SHUT;
		}
		int x = context.blockX();
		int z = context.blockZ();
		if (channel == Channel.CAVES)
		{
			//the purelake sits on solid rock
			if (RosharMap.get().lake(x, z) > RosharRivers.LAKE_EDGE)
			{
				return CAVE_SHUT;
			}
			return guarded(argument.compute(context), context.blockY());
		}
		double natural = argument.compute(context);
		if (channel == Channel.CHASMS)
		{
			natural = Math.max(natural, spire(x, context.blockY(), z));
			if (natural <= 0)
			{
				return natural;
			}
			Column c = column(table, x, z);
			double depth = c.depth;
			if (depth <= -SATURATE - WALL_REACH)
			{
				return natural;
			}
			int y = context.blockY();
			double floor = Mth.clamp((c.floor - y) * WALL_SLOPE, -1, 1);
			if (floor >= 1)
			{
				return natural;
			}
			if (depth >= SATURATE + WALL_REACH)
			{
				return Math.min(natural, floor);
			}
			double wall = Mth.clamp(-wallDepth(x, y, z, depth) * WALL_SLOPE, -1, 1);
			return Math.min(natural, Math.max(wall, floor));
		}
		double m = RosharMap.get().shattered(x, z);
		//the map's blur would soften the craters
		double crater = Mth.clamp((ShatteredPattern.CRATER_OUTER + ShatteredPattern.CRATER_BLEND
				- ShatteredPattern.fromCrater(x, z)) / ShatteredPattern.CRATER_BLEND, 0, 1);
		if (m <= 0 && crater <= 0)
		{
			return natural;
		}
		double w = Math.max(m * m * (3 - 2 * m), crater * crater * (3 - 2 * crater));
		return switch (channel)
		{
			case OFFSET -> Mth.lerp(w, natural,
					offsetForHeight(plateauY + ShatteredPattern.plateauLift(x, z) + plateauRelief(x, z)));
			case FACTOR -> Mth.lerp(w, natural, PLATEAU_FACTOR);
			case JAGGEDNESS -> natural * (1 - w);
			case CHASMS, CAVES -> natural;
		};
	}

	@Override
	public void fillArray(double[] array, ContextProvider contextProvider)
	{
		Column[] table = channel == Channel.CHASMS ? COLUMNS.get() : null;
		for (int i = 0; i < array.length; i++)
		{
			array[i] = compute(contextProvider.forIndex(i), table);
		}
	}

	@Override
	public DensityFunction mapAll(Visitor visitor)
	{
		return visitor.apply(new ShatteredPlains(channel, argument.mapAll(visitor), plateauY, floorY,
				depthFromY, depthToY));
	}

	@Override
	public double minValue()
	{
		return switch (channel)
		{
			case OFFSET -> Math.min(argument.minValue(), offsetForHeight(depthFromY));
			case FACTOR -> Math.min(argument.minValue(), PLATEAU_FACTOR);
			case JAGGEDNESS -> Math.min(argument.minValue(), 0);
			case CHASMS -> Math.min(argument.minValue(), -1);
			case CAVES -> argument.minValue();
		};
	}

	@Override
	public double maxValue()
	{
		return switch (channel)
		{
			case OFFSET -> Math.max(argument.maxValue(), offsetForHeight(depthToY));
			case FACTOR -> Math.max(argument.maxValue(), PLATEAU_FACTOR);
			case JAGGEDNESS -> argument.maxValue();
			case CHASMS -> Math.max(argument.maxValue(), SPIRE_SOLID);
			case CAVES -> Math.max(argument.maxValue() + CAVE_CLOSE, CAVE_SHUT);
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
		CHASMS,
		CAVES;

		public static final Codec<Channel> CODEC = StringRepresentable.fromEnum(Channel::values);

		@Override
		public String getSerializedName()
		{
			return name().toLowerCase(Locale.ROOT);
		}
	}
}
