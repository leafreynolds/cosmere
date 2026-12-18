/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import leaf.cosmere.surgebinding.common.worldgen.oathgate.OathgateSites;
import net.minecraft.core.BlockPos;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.Locale;

//peaks behind the tower, cliffs out front
public record UrithiruPlateau(Channel channel, DensityFunction argument, int targetY, int radius, int blend,
                              int rim, int depthFromY, int depthToY) implements DensityFunction
{
	public static final MapCodec<UrithiruPlateau> MAP_CODEC =
			RecordCodecBuilder.mapCodec(i -> i.group(
					Channel.CODEC.fieldOf("channel").forGetter(UrithiruPlateau::channel),
					DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(UrithiruPlateau::argument),
					Codec.INT.fieldOf("target_y").forGetter(UrithiruPlateau::targetY),
					Codec.INT.fieldOf("radius").forGetter(UrithiruPlateau::radius),
					Codec.INT.fieldOf("blend").forGetter(UrithiruPlateau::blend),
					Codec.INT.fieldOf("rim").forGetter(UrithiruPlateau::rim),
					Codec.INT.fieldOf("depth_from_y").forGetter(UrithiruPlateau::depthFromY),
					Codec.INT.fieldOf("depth_to_y").forGetter(UrithiruPlateau::depthToY)
			).apply(i, UrithiruPlateau::new));

	public static final KeyDispatchDataCodec<UrithiruPlateau> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

	//high factor flattens the top
	private static final double PLATEAU_FACTOR = 32;
	private static final int RIM_PEAKS = 7;
	private static final double BACK_ROOM = 80;
	private static final double RIM_FRONT = 0.15;
	private static final double RIM_BACK = 1.5;
	//a cliff not a slope
	private static final double FRONT_BLEND = 0.35;

	private static final class Plaza
	{
		private static final BlockPos CENTRE = OathgateSites.ringCentre();
		private static final double[] BACK = towardTower();

		private static double[] towardTower()
		{
			BlockPos tower = OathgateSites.tower();
			double x = tower.getX() - CENTRE.getX();
			double z = tower.getZ() - CENTRE.getZ();
			double len = Math.max(1, Math.sqrt(x * x + z * z));
			return new double[]{x / len, z / len};
		}
	}

	//depth runs 1.5 to -1.5
	private double offsetForHeight(double y)
	{
		return -(1.5 - 3 * (y - depthFromY) / (depthToY - depthFromY));
	}

	@Override
	public double compute(FunctionContext context)
	{
		double natural = argument.compute(context);
		BlockPos centre = Plaza.CENTRE;
		double dx = context.blockX() - centre.getX();
		double dz = context.blockZ() - centre.getZ();
		double dist = Math.sqrt(dx * dx + dz * dz);
		if (dist >= radius + blend)
		{
			return natural;
		}
		//1 behind the tower, -1 out the front
		double back = dist < 1 ? 0 : (dx * Plaza.BACK[0] + dz * Plaza.BACK[1]) / dist;
		double behind = Math.max(0, back);
		double edge = radius - (radius - OathgateSites.RING_OFFSET - BACK_ROOM) * behind * behind;
		double reach = blend * (1 - (1 - FRONT_BLEND) * (1 - back) / 2);
		if (dist >= edge + reach)
		{
			return natural;
		}
		//0 at edge, 1 at the peaks
		double s = Mth.clamp((dist - edge) / reach, 0, 1);
		//holds the rim so the front drops sheer
		double fade = Mth.clamp(2 * s - 1, 0, 1);
		double w = 1 - fade * fade * (3 - 2 * fade);
		return switch (channel)
		{
			case OFFSET ->
			{
				double angle = Math.atan2(dz, dx);
				//rim dips form passes
				double ragged = 0.25 + 0.75 * Math.sin(RIM_PEAKS * angle + 3 * s);
				double peaks = rim * RIM_BACK * Math.max(RIM_FRONT, back);
				double height = targetY + peaks * Math.sin(Math.PI * s) * Math.max(ragged, 0);
				yield Mth.lerp(w, natural, offsetForHeight(height));
			}
			case FACTOR -> Mth.lerp(w, natural, PLATEAU_FACTOR);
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
		return visitor.apply(new UrithiruPlateau(channel, argument.mapAll(visitor), targetY, radius, blend,
				rim, depthFromY, depthToY));
	}

	@Override
	public double minValue()
	{
		return switch (channel)
		{
			case OFFSET -> Math.min(argument.minValue(), offsetForHeight(depthFromY));
			case FACTOR -> Math.min(argument.minValue(), PLATEAU_FACTOR);
			case JAGGEDNESS -> Math.min(argument.minValue(), 0);
		};
	}

	@Override
	public double maxValue()
	{
		return switch (channel)
		{
			case OFFSET -> Math.max(argument.maxValue(), offsetForHeight(depthToY));
			case FACTOR -> Math.max(argument.maxValue(), PLATEAU_FACTOR);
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
