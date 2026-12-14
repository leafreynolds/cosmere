/*
 * File updated ~ 20 - 11 - 2023 ~ Leaf
 */

package leaf.cosmere.aviar.common.config;

import leaf.cosmere.common.config.ICosmereConfig;
import net.minecraft.world.entity.animal.Parrot;
import net.neoforged.fml.config.ModConfig.Type;
import net.neoforged.neoforge.common.ModConfigSpec;

public class AviarServerConfig implements ICosmereConfig
{

	private final ModConfigSpec configSpec;

	public final ModConfigSpec.DoubleValue AVIAR_BONUS_RANGE;
	public final ModConfigSpec.DoubleValue HOSTILE_SENSE_RANGE;
	public final ModConfigSpec.IntValue RECOVERY_SECONDS_SHOULDER;
	public final ModConfigSpec.IntValue RECOVERY_SECONDS_PERCH;
	public final ModConfigSpec.BooleanValue PERCH_TELEPORT_HOME;
	public final ModConfigSpec.DoubleValue KNOCKOUT_HOME_DISTANCE;

	public final ModConfigSpec.DoubleValue RED_BLUE_CONCEALMENT;
	public final ModConfigSpec.DoubleValue BLUE_FORTUNE;
	public final ModConfigSpec.DoubleValue GREEN_XP_RATE;
	public final ModConfigSpec.DoubleValue YELLOW_BLUE_DETERMINATION;
	public final ModConfigSpec.DoubleValue GRAY_HOSTILE_SENSE;


	AviarServerConfig()
	{
		ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
		builder.comment("Aviar Config. This config is synced between server and client.").push("aviar");

		AVIAR_BONUS_RANGE = builder.comment("How far away the player the tamed aviar can be and still get a bonus").defineInRange("aviar_bonus_range", 15d, 1d, 20d);
		HOSTILE_SENSE_RANGE = builder
				.comment("How far out a grey aviar highlights mobs targeting its owner")
				.defineInRange("hostile_sense_range", 64d, 8d, 128d);

		RECOVERY_SECONDS_SHOULDER = builder
				.comment("Seconds a knocked out aviar needs on a shoulder to wake")
				.defineInRange("recovery_seconds_shoulder", 60, 1, 3600);
		RECOVERY_SECONDS_PERCH = builder
				.comment("Seconds a knocked out aviar needs on a perch to wake")
				.defineInRange("recovery_seconds_perch", 20, 1, 3600);
		PERCH_TELEPORT_HOME = builder
				.comment("Send a knocked out aviar to its home perch when its owner is far away or offline")
				.define("perch_teleport_home", true);
		KNOCKOUT_HOME_DISTANCE = builder
				.comment("How far the owner can be from a knocked out aviar before it is sent home")
				.defineInRange("knockout_home_distance", 32d, 8d, 256d);

		builder.comment("Bonus strength each aviar variant grants its owner").push("bonuses");
		RED_BLUE_CONCEALMENT = builder
				.comment("Red aviar, cognitive concealment")
				.defineInRange("red_blue_concealment", 10d, 0d, 100d);
		BLUE_FORTUNE = builder
				.comment("Blue aviar, cosmere fortune")
				.defineInRange("blue_fortune", 1d, 0d, 10d);
		GREEN_XP_RATE = builder
				.comment("Green aviar, xp gain rate")
				.defineInRange("green_xp_rate", 1d, 0d, 10d);
		YELLOW_BLUE_DETERMINATION = builder
				.comment("Yellow aviar, determination")
				.defineInRange("yellow_blue_determination", 5d, 0d, 100d);
		GRAY_HOSTILE_SENSE = builder
				.comment("Grey aviar, hostile life sense. 1 or more highlights hunters")
				.defineInRange("gray_hostile_sense", 2d, 0d, 10d);
		builder.pop();


		builder.pop();
		configSpec = builder.build();
	}

	@Override
	public String getFileName()
	{
		return "AviarServer";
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

	public double getBondStrength(Parrot.Variant variant)
	{
		return switch (variant)
		{
			case RED_BLUE -> RED_BLUE_CONCEALMENT.get();
			case BLUE -> BLUE_FORTUNE.get();
			case GREEN -> GREEN_XP_RATE.get();
			case YELLOW_BLUE -> YELLOW_BLUE_DETERMINATION.get();
			case GRAY -> GRAY_HOSTILE_SENSE.get();
		};
	}

	@Override
	public void clearCache()
	{
		AVIAR_BONUS_RANGE.clearCache();
		HOSTILE_SENSE_RANGE.clearCache();
		RECOVERY_SECONDS_SHOULDER.clearCache();
		RECOVERY_SECONDS_PERCH.clearCache();
		PERCH_TELEPORT_HOME.clearCache();
		KNOCKOUT_HOME_DISTANCE.clearCache();
		RED_BLUE_CONCEALMENT.clearCache();
		BLUE_FORTUNE.clearCache();
		GREEN_XP_RATE.clearCache();
		YELLOW_BLUE_DETERMINATION.clearCache();
		GRAY_HOSTILE_SENSE.clearCache();
	}
}