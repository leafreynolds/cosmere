package leaf.cosmere.surgebinding.common.config;

import leaf.cosmere.common.config.ICosmereConfig;
import net.neoforged.fml.config.ModConfig.Type;
import net.neoforged.neoforge.common.ModConfigSpec;

public class SurgebindingClientConfig implements ICosmereConfig
{
	private final ModConfigSpec configSpec;
	public final ModConfigSpec.EnumValue<LashingMarkerStyle> lashingMarkerStyle;

	//how each of your Lashings is marked on screen
	public enum LashingMarkerStyle
	{
		ICON,
		DOT
	}

	SurgebindingClientConfig()
	{
		ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
		builder.comment("Client Config. This config only exists on the client").push("Surgebinding");

		lashingMarkerStyle = builder
				.comment("How your Lashings are marked on screen: ICON draws the gravitation glyph, DOT a small square")
				.defineEnum("lashingMarkerStyle", LashingMarkerStyle.ICON);

		builder.pop();
		configSpec = builder.build();
	}

	@Override
	public String getFileName()
	{
		return "SurgebindingClient";
	}

	@Override
	public ModConfigSpec getConfigSpec()
	{
		return configSpec;
	}

	@Override
	public Type getConfigType()
	{
		return Type.CLIENT;
	}

	@Override
	public void clearCache()
	{
		lashingMarkerStyle.clearCache();
	}
}
