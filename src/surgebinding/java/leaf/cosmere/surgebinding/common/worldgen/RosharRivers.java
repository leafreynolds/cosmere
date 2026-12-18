/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.Locale;

//the purelake is about mid calf deep
public record RosharRivers(Channel channel, DensityFunction argument, int bedY, int lakeY, int depthFromY,
                           int depthToY) implements DensityFunction
{
	public static final MapCodec<RosharRivers> MAP_CODEC =
			RecordCodecBuilder.mapCodec(i -> i.group(
					Channel.CODEC.fieldOf("channel").forGetter(RosharRivers::channel),
					DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(RosharRivers::argument),
					Codec.INT.fieldOf("bed_y").forGetter(RosharRivers::bedY),
					Codec.INT.fieldOf("lake_y").forGetter(RosharRivers::lakeY),
					Codec.INT.fieldOf("depth_from_y").forGetter(RosharRivers::depthFromY),
					Codec.INT.fieldOf("depth_to_y").forGetter(RosharRivers::depthToY)
			).apply(i, RosharRivers::new));

	public static final KeyDispatchDataCodec<RosharRivers> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

	private static final double VALLEY_EDGE = 0.15;
	private static final double VALLEY_FULL = 0.75;
	public static final double CHANNEL = 0.95;
	private static final double BANK_SLOPE = 200;
	private static final double BED_FACTOR = 12;
	public static final double LAKE_EDGE = 0.15;
	private static final double LAKE_FULL = 0.65;
	//stiffer snaps the bed to the cell corner at y 8
	private static final double LAKE_FACTOR = 20;
	private static final SimplexNoise LAKE_NOISE = new SimplexNoise(new XoroshiroRandomSource(0x5055524CL));
	//interpolation stretches half a block to about one
	private static final double LEDGE = 0.4;
	private static final double LEDGE_PERIOD = 40;
	private static final double OUTCROP = 5;
	private static final double OUTCROP_PERIOD = 24;
	private static final double OUTCROP_SHARE = 0.45;
	private static final double SINKHOLE = 1;
	private static final double SINKHOLE_PERIOD = 60;
	private static final double SINKHOLE_SHARE = 0.7;

	private double offsetForHeight(double y)
	{
		return -(1.5 - 3 * (y - depthFromY) / (depthToY - depthFromY));
	}

	@Override
	public double compute(FunctionContext context)
	{
		double carved = carve(context);
		double m = RosharMap.get().lake(context.blockX(), context.blockZ());
		if (m <= LAKE_EDGE)
		{
			return carved;
		}
		double w = smoothstep((m - LAKE_EDGE) / (LAKE_FULL - LAKE_EDGE));
		return switch (channel)
		{
			case OFFSET -> Mth.lerp(w, carved, offsetForHeight(lakeBed(context.blockX(), context.blockZ(), m)));
			case FACTOR -> Mth.lerp(w, carved, LAKE_FACTOR);
			case JAGGEDNESS -> carved * (1 - w);
		};
	}

	private double lakeBed(int x, int z, double m)
	{
		double ledge = LEDGE * LAKE_NOISE.getValue(x / LEDGE_PERIOD, z / LEDGE_PERIOD);
		double shore = 1 - smoothstep((m - LAKE_FULL) / (1 - LAKE_FULL));
		double outcrop = shore * OUTCROP * Math.max(0, LAKE_NOISE.getValue(x / OUTCROP_PERIOD + 70,
				z / OUTCROP_PERIOD) - OUTCROP_SHARE) / (1 - OUTCROP_SHARE);
		double sink = SINKHOLE * Math.max(0, LAKE_NOISE.getValue(x / SINKHOLE_PERIOD - 70,
				z / SINKHOLE_PERIOD) - SINKHOLE_SHARE) / (1 - SINKHOLE_SHARE);
		return lakeY + ledge + outcrop - sink;
	}

	private double carve(FunctionContext context)
	{
		double natural = argument.compute(context);
		double r = RosharMap.get().river(context.blockX(), context.blockZ());
		if (r <= VALLEY_EDGE)
		{
			return natural;
		}
		double w = smoothstep((r - VALLEY_EDGE) / (VALLEY_FULL - VALLEY_EDGE));
		double bankY = bedY + Math.max(0, CHANNEL - r) * BANK_SLOPE;
		double bed = smoothstep((r - 0.8) / (CHANNEL - 0.8));
		return switch (channel)
		{
			case OFFSET -> Math.min(natural, Mth.lerp(w, natural, offsetForHeight(bankY)));
			case FACTOR -> Mth.lerp(bed, natural, Math.max(natural, BED_FACTOR));
			case JAGGEDNESS -> natural * (1 - w);
		};
	}

	private static double smoothstep(double t)
	{
		t = Mth.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	@Override
	public void fillArray(double[] array, ContextProvider contextProvider)
	{
		contextProvider.fillAllDirectly(array, this);
	}

	@Override
	public DensityFunction mapAll(Visitor visitor)
	{
		return visitor.apply(new RosharRivers(channel, argument.mapAll(visitor), bedY, lakeY, depthFromY,
				depthToY));
	}

	@Override
	public double minValue()
	{
		return switch (channel)
		{
			case OFFSET -> Math.min(argument.minValue(),
					offsetForHeight(Math.min(bedY, lakeY - LEDGE - SINKHOLE)));
			case FACTOR -> Math.min(argument.minValue(), BED_FACTOR);
			case JAGGEDNESS -> Math.min(argument.minValue(), 0);
		};
	}

	@Override
	public double maxValue()
	{
		return switch (channel)
		{
			case OFFSET -> Math.max(argument.maxValue(), offsetForHeight(lakeY + LEDGE + OUTCROP));
			case JAGGEDNESS -> argument.maxValue();
			case FACTOR -> Math.max(argument.maxValue(), LAKE_FACTOR);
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
