/*
 * File updated ~ 7 - 6 - 2023 ~ Leaf
 */

package leaf.cosmere.allomancy.common.config;

import leaf.cosmere.common.config.ICosmereConfig;
import net.neoforged.fml.config.ModConfig.Type;
import net.neoforged.neoforge.common.ModConfigSpec;

public class AllomancyServerConfig implements ICosmereConfig
{

	private final ModConfigSpec configSpec;

	public final ModConfigSpec.DoubleValue IRON_STEEL_RANGE;
	public final ModConfigSpec.DoubleValue PUSH_PULL_WEIGHT;
	public final ModConfigSpec.DoubleValue MAX_PUSH_PULL_WEIGHT;
	public final ModConfigSpec.DoubleValue STEEL_PUSH_ACCELERATION;
	public final ModConfigSpec.DoubleValue STEEL_FLIGHT_CONE_ANGLE;
	public final ModConfigSpec.IntValue MAX_INGESTIBLE_METAL;

	public final ModConfigSpec.BooleanValue MISTS_ENABLED;
	public final ModConfigSpec.DoubleValue MISTY_SHARE;
	public final ModConfigSpec.DoubleValue SIGHT_THICKEST;
	public final ModConfigSpec.DoubleValue SIGHT_THINNEST;
	public final ModConfigSpec.DoubleValue MIST_DENSITY;
	public final ModConfigSpec.DoubleValue MOB_DETECTION_LOSS;
	public final ModConfigSpec.DoubleValue MISTCLOAK_DODGE;
	public final ModConfigSpec.BooleanValue GAMEPLAY_FOLLOWS_VISIBLE_MIST;

	// Boost amount for Duralumin and Nicrosil
	//public final ModConfigSpec.DoubleValue boostAmount;


	AllomancyServerConfig()
	{
		ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
		builder.comment("Allomancy Config. This config is synced between server and client.").push("allomancy");

		//can't modify registry objects like that
		//boostAmount = builder.comment("Boost amount for Duralumin and Nicrosil").defineInRange("boostAmount", 0.334D, 0D, 1D);

		// max 10 might seem low, but the scanning thread chugs so hard at 10 that it's unusable and I doubt anyone will try it except for fun >> Gerbagel
		IRON_STEEL_RANGE = builder.comment("Multiplier for iron and steel range. At base strength (9) the range is 9 while burning and 18 while flaring").defineInRange("ironSteelRange", 1.0D, 0D, 10.0D);

		PUSH_PULL_WEIGHT = builder.comment("Push/pull weight adjustment per block.").defineInRange("pushPullWeight", 0.05D, 0.01D, 100.0D);
		MAX_PUSH_PULL_WEIGHT = builder.comment("Maximum pull/push weight adjustment. At 1.0 (default), push/pull power maxes out at 2 times (20 blocks)").defineInRange("maxPushPullWeight", 1.0D, 0D, 999999.0D);
		STEEL_PUSH_ACCELERATION = builder.comment("Acceleration of steelpushes").defineInRange("steelPushAcceleration", 0.2D, 0.01D, 5.0D);
		STEEL_FLIGHT_CONE_ANGLE = builder.comment("Half-angle in degrees of the steelflight anchor cone").defineInRange("steelFlightConeAngle", 45.0D, 5.0D, 89.0D);

		MAX_INGESTIBLE_METAL = builder.comment("Maximum amount of metal possible to ingest in nuggets").defineInRange("maxIngestibleMetal", 27, 1, 999999);

		builder.comment("Night mists on Scadrial. Strengths here are first guesses for playtesting.").push("mists");
		MISTS_ENABLED = builder.comment("Master switch for the night mists").define("mistsEnabled", true);
		MISTY_SHARE = builder.comment("Share of nights that are misty").defineInRange("mistyShare", 0.4D, 0D, 1D);
		SIGHT_THICKEST = builder.comment("Sight in blocks on the thickest night").defineInRange("sightThickest", 16D, 1D, 512D);
		SIGHT_THINNEST = builder.comment("Sight in blocks on the thinnest misty night").defineInRange("sightThinnest", 48D, 1D, 512D);
		MIST_DENSITY = builder
				.comment("Mist extinction is this divided by sight, so 3 leaves about 5% visible at sight")
				.defineInRange("mistDensity", 3D, 0.1D, 20D);
		MOB_DETECTION_LOSS = builder.comment("Share of mob detection range lost at full strength").defineInRange("mobDetectionLoss", 0.5D, 0D, 1D);
		MISTCLOAK_DODGE = builder.comment("Chance to dodge an attack in a mistcloak at full strength").defineInRange("mistcloakDodge", 0.15D, 0D, 1D);
		GAMEPLAY_FOLLOWS_VISIBLE_MIST = builder.comment("Gameplay effects only apply where the mist is drawn").define("gameplayFollowsVisibleMist", true);
		builder.pop();

		builder.pop();
		configSpec = builder.build();
	}

	@Override
	public String getFileName()
	{
		return "AllomancyServer";
	}

	@Override
	public ModConfigSpec getConfigSpec()
	{
		return configSpec;
	}

	@Override
	public Type getConfigType()
	{
		return Type.SERVER;
	}

	@Override
	public void clearCache() {  }
}
