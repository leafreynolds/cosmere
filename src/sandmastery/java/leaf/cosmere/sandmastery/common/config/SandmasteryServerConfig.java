/*
 * File updated ~ 18 - 11 - 2023 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.config;

import leaf.cosmere.common.config.ICosmereConfig;
import net.neoforged.fml.config.ModConfig.Type;
import net.neoforged.neoforge.common.ModConfigSpec;

public class SandmasteryServerConfig implements ICosmereConfig
{

	private final ModConfigSpec configSpec;

	public final ModConfigSpec.IntValue STRIKE_COOLDOWN;
	public final ModConfigSpec.DoubleValue HYDRATION_COST_MULTIPLIER;
	public final ModConfigSpec.IntValue CHARGE_PER_RIBBON;
	public final ModConfigSpec.DoubleValue SAND_PER_EFFORT;
	public final ModConfigSpec.IntValue RIBBON_UPKEEP;
	public final ModConfigSpec.DoubleValue MAX_DEFLECT_SPEED;
	public final ModConfigSpec.DoubleValue MAX_ABSORB;
	public final ModConfigSpec.IntValue FIZZLE_XP_SCALE;
	public final ModConfigSpec.IntValue FIZZLE_REFORM_TICKS;
	public final ModConfigSpec.DoubleValue SHIELD_PASSIVE_FACTOR;
	public final ModConfigSpec.IntValue STARTING_HYDRATION;
	public final ModConfigSpec.IntValue MAX_HYDRATION;
	public final ModConfigSpec.IntValue OVERMASTERY_DURATION;
	public final ModConfigSpec.DoubleValue DEHYDRATION_THRESHOLD;
	public final ModConfigSpec.BooleanValue GIVE_QIDO_ON_FIRST_LOGIN;
	public final ModConfigSpec.IntValue QIDO_MAX_FILL;
	public final ModConfigSpec.DoubleValue DETECTION_TWO_RIBBON_CHANCE;
	public final ModConfigSpec.IntValue RIBBON_XP_PER_RIBBON;
	public final ModConfigSpec.IntValue TRIAL_FAIL_COOLDOWN;

	SandmasteryServerConfig()
	{
		ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
		builder.comment("Sandmastery Config. This config is synced between server and client.").push("sandmastery");

		STRIKE_COOLDOWN = builder.comment("How many ticks between strikes with 1 ribbon, divided by the ribbons striking. (1 second = 20 ticks)").defineInRange("strikeCooldown", 100, 24, 1000);

		HYDRATION_COST_MULTIPLIER = builder.comment("Water follows the sand an action uses: units of hydration per tenth of a layer of charge spent").defineInRange("hydrationCostMultiploer", 1.5, 0.5, 100);

		CHARGE_PER_RIBBON = builder.comment("Layers of charged sand each ribbon holds once formed").defineInRange("chargePerRibbon", 2, 1, 64);

		SAND_PER_EFFORT = builder.comment("BEU of ribbon charge spent per unit of effort. A launch with one ribbon is 2 effort, a strike is 3").defineInRange("sandPerEffort", 0.01, 0.0, 10.0);

		RIBBON_UPKEEP = builder.comment("Hydration each active ribbon (in reserve or allocated) costs per second. Dormant ribbons are free").defineInRange("ribbonUpkeep", 1, 0, 1000);

		MAX_DEFLECT_SPEED = builder.comment("Projectiles at or above this speed (blocks per tick) always get past a ribbon field. A fully drawn arrow is about 3").defineInRange("maxDeflectSpeed", 4.0, 0.1, 100.0);

		MAX_ABSORB = builder.comment("Most melee damage a ribbon field can soak from one hit, approached as ribbons are added").defineInRange("maxAbsorb", 8.0, 0.0, 1000.0);

		FIZZLE_XP_SCALE = builder.comment("Mastery xp gap at which a head-on ribbon clash is most likely to fizzle only the weaker master's ribbon").defineInRange("fizzleXpScale", 20000, 1, 10000000);

		FIZZLE_REFORM_TICKS = builder.comment("Ticks a fizzled ribbon takes to re-form").defineInRange("fizzleReformTicks", 60, 0, 6000);

		SHIELD_PASSIVE_FACTOR = builder.comment("How well the rest of the ribbon field still guards while the master focuses on holding a shield, 1 being as well as ever").defineInRange("shieldPassiveFactor", 0.25, 0.0, 1.0);

		STARTING_HYDRATION = builder.comment("Starting hydration a player has when they spawn into the world for the first time").defineInRange("startingHydration", 10000, 1, 100000);
		MAX_HYDRATION = builder.comment("Max hydration a player can have").defineInRange("maxHydration", 10000, 1, 100000);

		OVERMASTERY_DURATION = builder.comment("How long overmastery lasts in minutes").defineInRange("overmasteryDuration", 120, 1, 720);

		DEHYDRATION_THRESHOLD = builder.comment("The threshold at which a player will start to become dehydrated (percentage of max)").defineInRange("dehydrationThreshold", 0.01, 0.0, 100.0);

		GIVE_QIDO_ON_FIRST_LOGIN = builder.comment("Should the player be given a qido on first login?").define("qidoOnFirstLogin", false);

		QIDO_MAX_FILL = builder.comment("How much hydration should a qido restore in a single fill?").defineInRange("qidoMaxFill", 10000, 1, 1000000);

		DETECTION_TWO_RIBBON_CHANCE = builder.comment("Chance (0-1) that Diem talent detection grants 2 ribbons instead of 1").defineInRange("detectionTwoRibbonChance", 0.5, 0.0, 1.0);

		RIBBON_XP_PER_RIBBON = builder.comment("Mastery xp (charge spent) needed per ribbon already held to grow the next ribbon through practice. A layer of sand is 10 charge.").defineInRange("ribbonXpPerRibbon", 2000, 1, 1000000);

		TRIAL_FAIL_COOLDOWN = builder.comment("Ticks a player must wait before attempting another Diem trial after failing one. 24000 is one Minecraft day.").defineInRange("trialFailCooldown", 24000, 0, 1000000);

		builder.pop();
		configSpec = builder.build();
	}

	@Override
	public String getFileName()
	{
		return "SandmasteryServer";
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
	public void clearCache()
	{
		STRIKE_COOLDOWN.clearCache();
		HYDRATION_COST_MULTIPLIER.clearCache();
		CHARGE_PER_RIBBON.clearCache();
		SAND_PER_EFFORT.clearCache();
		RIBBON_UPKEEP.clearCache();
		MAX_DEFLECT_SPEED.clearCache();
		MAX_ABSORB.clearCache();
		FIZZLE_XP_SCALE.clearCache();
		FIZZLE_REFORM_TICKS.clearCache();
		SHIELD_PASSIVE_FACTOR.clearCache();
		GIVE_QIDO_ON_FIRST_LOGIN.clearCache();
		QIDO_MAX_FILL.clearCache();
		STARTING_HYDRATION.clearCache();
		MAX_HYDRATION.clearCache();
		OVERMASTERY_DURATION.clearCache();
		DEHYDRATION_THRESHOLD.clearCache();
		DETECTION_TWO_RIBBON_CHANCE.clearCache();
		RIBBON_XP_PER_RIBBON.clearCache();
		TRIAL_FAIL_COOLDOWN.clearCache();
	}
}