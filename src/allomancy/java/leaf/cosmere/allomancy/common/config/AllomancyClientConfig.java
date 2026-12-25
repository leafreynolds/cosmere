/*
 * File updated ~ 4 - 11 - 2023 ~ Leaf
 */

package leaf.cosmere.allomancy.common.config;

import leaf.cosmere.common.config.ICosmereConfig;
import net.neoforged.fml.config.ModConfig.Type;
import net.neoforged.neoforge.common.ModConfigSpec;

public class AllomancyClientConfig implements ICosmereConfig
{
	private final ModConfigSpec configSpec;
	public final ModConfigSpec.BooleanValue drawMetalLines;
	public final ModConfigSpec.BooleanValue drawMetalBoxes;
	public final ModConfigSpec.BooleanValue drawMetalEntities;
	public final ModConfigSpec.BooleanValue canHearRain;
	public final ModConfigSpec.IntValue pixelationAmount;
	public final ModConfigSpec.BooleanValue muffledSound;
	public final ModConfigSpec.DoubleValue muffleNear;
	public final ModConfigSpec.DoubleValue muffleFar;
	public final ModConfigSpec.DoubleValue muffleVolume;
	public final ModConfigSpec.DoubleValue muffleTreble;
	public final ModConfigSpec.EnumValue<MistQuality> mistQuality;
	public final ModConfigSpec.BooleanValue mistProfile;

	//HIGH half res, LOW quarter res
	//OFF uses plain fog
	public enum MistQuality
	{
		HIGH,
		LOW,
		OFF
	}

	AllomancyClientConfig()
	{
		ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
		builder.comment("Client Config. This config only exists on the client").push("Allomancy");

		drawMetalLines = builder.comment("Iron/Steel vision draws metal lines between the user and the source of metal").define("drawMetalLines", true);
		drawMetalBoxes = builder.comment("Iron/Steel vision draws a blue box overlay over blocks that contain metal").define("drawMetalBoxes", true);
		drawMetalEntities = builder.comment("Iron/Steel vision draws a blue highlight over metal entities, dropped metal items, and worn/held metal gear").define("drawMetalEntities", true);
		canHearRain = builder.comment("Allomantic Tin picks up rain sounds, generating a sculk particle to player and showing an image at position of sound").define("canHearRain", true);
		pixelationAmount = builder.comment("Amount of pixelation on the Allomancy power wheel").defineInRange("pixelationAmount", 1, 1, 10);

		muffledSound = builder
				.comment("Sounds heard from inside the mist are quieter and duller, unless burning tin")
				.define("muffledSound", true);
		muffleNear = builder
				.comment("Sounds closer than this many blocks are never muffled")
				.defineInRange("muffleNear", 4D, 0D, 64D);
		muffleFar = builder
				.comment("Distance in blocks where muffling reaches full strength")
				.defineInRange("muffleFar", 24D, 1D, 128D);
		muffleVolume = builder
				.comment("Volume lost at full muffling in the thickest mist (0.5 is half volume)")
				.defineInRange("muffleVolume", 0.5D, 0D, 1D);
		muffleTreble = builder
				.comment("High frequencies lost at full muffling in the thickest mist")
				.defineInRange("muffleTreble", 0.7D, 0D, 1D);

		mistQuality = builder
				.comment("How the night mists are drawn. HIGH and LOW draw volumetric mist, OFF uses plain fog")
				.defineEnum("mistQuality", MistQuality.HIGH);

		builder.comment("Developer tools, leave off for normal play").push("debug");
		mistProfile = builder
				.comment("Logs mist render timings every 5 seconds")
				.define("mistProfile", false);
		builder.pop();

		builder.pop();
		configSpec = builder.build();
	}

	@Override
	public String getFileName()
	{
		return "AllomancyClient";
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
		drawMetalBoxes.clearCache();
		drawMetalEntities.clearCache();
		drawMetalLines.clearCache();
		canHearRain.clearCache();
		muffledSound.clearCache();
		muffleNear.clearCache();
		muffleFar.clearCache();
		muffleVolume.clearCache();
		muffleTreble.clearCache();
		mistQuality.clearCache();
		mistProfile.clearCache();
	}
}
