/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import leaf.cosmere.surgebinding.common.worldgen.horneater.HorneaterCalderas;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.Locale;

public record RosharMapDensityFunction(Channel channel) implements DensityFunction.SimpleFunction
{
	public static final MapCodec<RosharMapDensityFunction> MAP_CODEC =
			RecordCodecBuilder.mapCodec(i -> i.group(
					Channel.CODEC.fieldOf("channel").forGetter(RosharMapDensityFunction::channel)
			).apply(i, RosharMapDensityFunction::new));

	public static final KeyDispatchDataCodec<RosharMapDensityFunction> CODEC =
			KeyDispatchDataCodec.of(MAP_CODEC);

	@Override
	public double compute(FunctionContext context)
	{
		RosharMap map = RosharMap.get();
		return switch (channel)
		{
			case CONTINENTS -> map.continents(context.blockX(), context.blockZ());
			case EROSION -> map.erosion(context.blockX(), context.blockZ());
			case MOUNTAIN -> map.mountain(context.blockX(), context.blockZ());
			case RIVER -> map.river(context.blockX(), context.blockZ());
			//shadesmar raises the purelake into a mountain range
			case LAKE -> map.lake(context.blockX(), context.blockZ());
			//drawn by the calderas, not the map
			case CALDERA_LAKE ->
			{
				HorneaterCalderas.Caldera c = HorneaterCalderas.at(context.blockX(), context.blockZ());
				yield c == null ? 0 : c.lakeShare(context.blockX(), context.blockZ());
			}
		};
	}

	@Override
	public double minValue()
	{
		return -1.5;
	}

	@Override
	public double maxValue()
	{
		return 1.5;
	}

	@Override
	public KeyDispatchDataCodec<? extends DensityFunction> codec()
	{
		return CODEC;
	}

	public enum Channel implements StringRepresentable
	{
		CONTINENTS,
		EROSION,
		MOUNTAIN,
		RIVER,
		LAKE,
		CALDERA_LAKE;

		public static final Codec<Channel> CODEC = StringRepresentable.fromEnum(Channel::values);

		@Override
		public String getSerializedName()
		{
			return name().toLowerCase(Locale.ROOT);
		}
	}
}
