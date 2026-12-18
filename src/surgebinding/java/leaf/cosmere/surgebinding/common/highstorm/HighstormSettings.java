package leaf.cosmere.surgebinding.common.highstorm;

import io.netty.buffer.ByteBuf;
import leaf.cosmere.surgebinding.common.config.SurgebindingConfigs;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

public record HighstormSettings(double k, double irregularity, double midpeaceDays, int topY, int calmBand,
                                double stormHours, double gapGrowth)
{
	public static final HighstormSettings DEFAULT = new HighstormSettings(1.0, 1.4, 10.0, 400, 32, 6.0, 0.35);

	public static final StreamCodec<ByteBuf, HighstormSettings> STREAM_CODEC = NeoForgeStreamCodecs.composite(
			ByteBufCodecs.DOUBLE, HighstormSettings::k,
			ByteBufCodecs.DOUBLE, HighstormSettings::irregularity,
			ByteBufCodecs.DOUBLE, HighstormSettings::midpeaceDays,
			ByteBufCodecs.VAR_INT, HighstormSettings::topY,
			ByteBufCodecs.VAR_INT, HighstormSettings::calmBand,
			ByteBufCodecs.DOUBLE, HighstormSettings::stormHours,
			ByteBufCodecs.DOUBLE, HighstormSettings::gapGrowth,
			HighstormSettings::new);

	public static HighstormSettings fromConfig()
	{
		var config = SurgebindingConfigs.SERVER;
		if (!config.getConfigSpec().isLoaded())
		{
			return DEFAULT;
		}
		return new HighstormSettings(
				config.HIGHSTORM_SEASON_SHAPE.get(),
				config.HIGHSTORM_IRREGULARITY.get(),
				config.HIGHSTORM_MIDPEACE_DAYS.get(),
				config.HIGHSTORM_TOP_Y.get(),
				config.HIGHSTORM_CALM_BAND.get(),
				config.HIGHSTORM_HOURS.get(),
				config.HIGHSTORM_GAP_GROWTH.get());
	}
}
