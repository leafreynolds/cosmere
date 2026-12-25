package leaf.cosmere.surgebinding.common.worldgen.horneater;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.Locale;

//sits under the rivers so they still cut the cones
public record HorneaterCalderaTerrain(Channel channel, DensityFunction argument, int depthFromY,
                                      int depthToY) implements DensityFunction
{
	public static final MapCodec<HorneaterCalderaTerrain> MAP_CODEC =
			RecordCodecBuilder.mapCodec(i -> i.group(
					Channel.CODEC.fieldOf("channel").forGetter(HorneaterCalderaTerrain::channel),
					DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument")
							.forGetter(HorneaterCalderaTerrain::argument),
					Codec.INT.fieldOf("depth_from_y").forGetter(HorneaterCalderaTerrain::depthFromY),
					Codec.INT.fieldOf("depth_to_y").forGetter(HorneaterCalderaTerrain::depthToY)
			).apply(i, HorneaterCalderaTerrain::new));

	public static final KeyDispatchDataCodec<HorneaterCalderaTerrain> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

	//smooth so terraces and shores land where asked
	private static final double FLOOR_FACTOR = 12;
	private static final double CONE_FACTOR = 7;
	private static final double FACTOR_EASE = 60;

	private double offsetForHeight(double y)
	{
		return -(1.5 - 3 * (y - depthFromY) / (depthToY - depthFromY));
	}

	@Override
	public double compute(FunctionContext context)
	{
		double natural = argument.compute(context);
		int x = context.blockX();
		int z = context.blockZ();
		HorneaterCalderas.Caldera c = HorneaterCalderas.at(x, z);
		if (c == null)
		{
			return natural;
		}
		double w = c.weightAt(x, z);
		if (w <= 0)
		{
			return natural;
		}
		return switch (channel)
		{
			case OFFSET -> Mth.lerp(w, natural, offsetForHeight(c.heightAt(x, z)));
			case FACTOR ->
			{
				double past = c.rho(x - c.x(), z - c.z()) - c.rimRadius();
				double target = Mth.lerp(Mth.clamp(past / FACTOR_EASE, 0, 1), FLOOR_FACTOR, CONE_FACTOR);
				yield Mth.lerp(w, natural, target);
			}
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
		return visitor.apply(new HorneaterCalderaTerrain(channel, argument.mapAll(visitor), depthFromY, depthToY));
	}

	@Override
	public double minValue()
	{
		return switch (channel)
		{
			case OFFSET -> Math.min(argument.minValue(), offsetForHeight(depthFromY));
			case FACTOR -> Math.min(argument.minValue(), CONE_FACTOR);
			case JAGGEDNESS -> Math.min(argument.minValue(), 0);
		};
	}

	@Override
	public double maxValue()
	{
		return switch (channel)
		{
			case OFFSET -> Math.max(argument.maxValue(), offsetForHeight(depthToY));
			case FACTOR -> Math.max(argument.maxValue(), FLOOR_FACTOR);
			case JAGGEDNESS -> Math.max(argument.maxValue(), 0);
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
