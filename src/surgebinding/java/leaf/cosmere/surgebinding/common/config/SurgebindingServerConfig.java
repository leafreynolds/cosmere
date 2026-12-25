/*
 * File updated ~ 4 - 2 - 2025 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.config;

import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.common.config.ICosmereConfig;
import net.neoforged.fml.config.ModConfig.Type;
import leaf.cosmere.surgebinding.common.highstorm.WorldDamage;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

public class SurgebindingServerConfig implements ICosmereConfig
{
	private final ModConfigSpec configSpec;

	public final ModConfigSpec.IntValue MAX_SHARDBLADES;
	public final ModConfigSpec.BooleanValue DEATH_DISMISSES_SHARDBLADES;
	public final ModConfigSpec.ConfigValue<List<? extends Number>> MAX_STORMLIGHT_BEU_BY_IDEAL;
	public final ModConfigSpec.ConfigValue<List<? extends Number>> LEAK_BEU_PER_SECOND_BY_IDEAL;
	public final ModConfigSpec.ConfigValue<List<? extends Number>> EFFICIENCY_BY_IDEAL;
	public final ModConfigSpec.DoubleValue HONORBLADE_EFFICIENCY;
	public final ModConfigSpec.DoubleValue HEAL_BEU_PER_HALF_HEART;
	public final ModConfigSpec.DoubleValue LOW_LIGHT_FRACTION;
	public final ModConfigSpec.DoubleValue LOW_LIGHT_HEAL_COST_MULTIPLIER;
	public final ModConfigSpec.ConfigValue<List<? extends Number>> REGEN_TIERS_BEU;
	public final ModConfigSpec.ConfigValue<List<? extends Number>> TOUGHNESS_TIERS_BEU;
	public final ModConfigSpec.ConfigValue<List<? extends Number>> HEAL_LEVEL_BY_TIER;
	public final ModConfigSpec.DoubleValue DAMAGE_RESISTANCE_PER_TIER;
	public final ModConfigSpec.DoubleValue COMBAT_BUFF_BEU_PER_SECOND;
	public final ModConfigSpec.DoubleValue IDLE_BUFF_BEU_PER_SECOND;
	public final ModConfigSpec.DoubleValue WATER_BREATHING_BEU_PER_SECOND;
	public final ModConfigSpec.DoubleValue PLATE_LEECH_BEU_PER_SECOND;

	public final ModConfigSpec.DoubleValue ABRASION_BEU_PER_TICK_PER_LEVEL;
	public final ModConfigSpec.DoubleValue TENSION_BEU_PER_TICK_PER_LEVEL;
	public final ModConfigSpec.DoubleValue ILLUMINATION_BEU_PER_TICK;
	public final ModConfigSpec.DoubleValue TRANSPORTATION_GLOW_BEU_PER_ENTITY;
	public final ModConfigSpec.DoubleValue GRAVITATION_FLIGHT_BEU_PER_TICK;
	public final ModConfigSpec.DoubleValue GRAVITATION_LASH_BEU;
	public final ModConfigSpec.IntValue GRAVITATION_LASH_TICKS;
	public final ModConfigSpec.DoubleValue GRAVITATION_MAX_SELF_LASHINGS;
	public final ModConfigSpec.DoubleValue GRAVITATION_LANDING_BEU;
	public final ModConfigSpec.BooleanValue GRAVITATION_LEGACY_FLIGHT;
	public final ModConfigSpec.DoubleValue ADHESION_LASH_BEU;
	public final ModConfigSpec.DoubleValue ADHESION_REFUND_BEU_PER_SECOND;
	public final ModConfigSpec.DoubleValue COHESION_BREAK_BEU;
	public final ModConfigSpec.DoubleValue DIVISION_IGNITE_BEU;
	public final ModConfigSpec.DoubleValue DIVISION_DESTROY_BEU;
	public final ModConfigSpec.DoubleValue DIVISION_WITHER_BEU;
	public final ModConfigSpec.DoubleValue SOULCAST_BEU;
	public final ModConfigSpec.DoubleValue SOULCAST_METAL_BEU;
	public final ModConfigSpec.DoubleValue PROGRESSION_BONEMEAL_COST;
	public final ModConfigSpec.DoubleValue PROGRESSION_HEAL_COST;
	public final ModConfigSpec.DoubleValue PROGRESSION_AGE_UP_COST;
	public final ModConfigSpec.BooleanValue NIGHTBLOOD_SPOILERS;

	public final ModConfigSpec.DoubleValue HIGHSTORM_SEASON_SHAPE;
	public final ModConfigSpec.DoubleValue HIGHSTORM_IRREGULARITY;
	public final ModConfigSpec.DoubleValue HIGHSTORM_MIDPEACE_DAYS;
	public final ModConfigSpec.IntValue HIGHSTORM_TOP_Y;
	public final ModConfigSpec.IntValue HIGHSTORM_CALM_BAND;
	public final ModConfigSpec.DoubleValue HIGHSTORM_HOURS;
	public final ModConfigSpec.DoubleValue HIGHSTORM_GAP_GROWTH;
	public final ModConfigSpec.DoubleValue HIGHSTORM_DAMAGE_SCALE;
	public final ModConfigSpec.DoubleValue HIGHSTORM_KNOCKBACK_SCALE;
	public final ModConfigSpec.DoubleValue WINDRUNNER_CARRY_CAP;
	public final ModConfigSpec.BooleanValue CREM_ENABLED;
	public final ModConfigSpec.DoubleValue CREM_AMOUNT;
	public final ModConfigSpec.EnumValue<WorldDamage> HIGHSTORM_WORLD_DAMAGE;
	public final ModConfigSpec.DoubleValue SHARDPLATE_PROTECTION_INVESTITURE_COST;
	public final ModConfigSpec.DoubleValue SPHERE_LEAK_DAYS;
	public final ModConfigSpec.DoubleValue UNCUT_LEAK_DAYS;
	public final ModConfigSpec.DoubleValue SMALL_CUT_LEAK_DAYS;
	public final ModConfigSpec.DoubleValue MEDIUM_CUT_LEAK_DAYS;
	public final ModConfigSpec.DoubleValue LARGE_CUT_LEAK_DAYS;
	public final ModConfigSpec.DoubleValue GEM_DUN_CURVE;
	public final ModConfigSpec.IntValue BRIDGE_CARRIERS_FOR_FULL_SPEED;
	public final ModConfigSpec.DoubleValue BRIDGE_UNDERMANNED_SPEED;


	//public final ModConfigSpec.ConfigValue<List<? extends String>> FIRST_IDEALS;
	public final ModConfigSpec.ConfigValue<List<? extends String>> SECOND_IDEALS;
	public final ModConfigSpec.ConfigValue<List<? extends String>> THIRD_IDEALS;
	public final ModConfigSpec.ConfigValue<List<? extends String>> FOURTH_IDEALS;
	public final ModConfigSpec.ConfigValue<List<? extends String>> FIFTH_IDEALS;

	public static final String IDEAL_NOT_IMPLEMENTED = "notyetimplemented";

	SurgebindingServerConfig()
	{
		ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
		builder.comment("Surgebinding Config. This config is synced between server and client.").push("surgebinding");

		MAX_SHARDBLADES = builder.comment("How many shardblades total that the user can bond").defineInRange("shardbladeBondAmount", 10, 0, 20);
		DEATH_DISMISSES_SHARDBLADES = builder.comment("Whether a bearer's death dismisses their bonded shardblades back to them, or leaves them in the world to be claimed").define("deathDismissesShardblades", false);
		final Predicate<Object> beuValidator = o -> o instanceof Number n && n.doubleValue() >= 0;

		builder.push("radiant");
		MAX_STORMLIGHT_BEU_BY_IDEAL = builder.comment("Most stormlight in BEU a radiant can hold, one entry per ideal from first to fifth").defineList("maxStormlightBeuByIdeal", List.<Number>of(1000.0, 1250.0, 1500.0, 1750.0, 2000.0), beuValidator);
		LEAK_BEU_PER_SECOND_BY_IDEAL = builder.comment("BEU of held stormlight that leaks from the body each second, one entry per ideal from first to fifth").defineList("leakBeuPerSecondByIdeal", List.<Number>of(0.3, 0.2, 0.1, 0.05, 0.02), beuValidator);
		EFFICIENCY_BY_IDEAL = builder.comment("How well a radiant uses stormlight, one entry per ideal from first to fifth. A cost of 10 at 0.5 takes 20").defineList("efficiencyByIdeal", List.<Number>of(0.5, 0.6, 0.7, 0.8, 0.9), o -> o instanceof Number n && n.doubleValue() > 0);
		HONORBLADE_EFFICIENCY = builder.comment("How well someone uses stormlight when their surges come from an honorblade and not a bond. Worse than any radiant").defineInRange("honorbladeEfficiency", 0.3, 0.01, 1.0);
		HEAL_BEU_PER_HALF_HEART = builder.comment("BEU spent per half heart of passive healing").defineInRange("healBeuPerHalfHeart", 2.0, 0.0, 1000.0);
		LOW_LIGHT_FRACTION = builder.comment("Below this share of their own maximum held, passive healing costs more").defineInRange("lowLightFraction", 0.1, 0.0, 1.0);
		LOW_LIGHT_HEAL_COST_MULTIPLIER = builder.comment("Passive healing costs this many times the BEU while below lowLightFraction").defineInRange("lowLightHealCostMultiplier", 2.0, 1.0, 100.0);
		REGEN_TIERS_BEU = builder.comment("BEU held to reach each healing speed tier, lowest first").defineList("regenTiersBeu", List.<Number>of(1000.0, 1500.0, 2000.0), beuValidator);
		TOUGHNESS_TIERS_BEU = builder.comment("BEU held to reach each damage resistance tier, lowest first. Nothing below the first").defineList("toughnessTiersBeu", List.<Number>of(1000.0, 1500.0, 2000.0), beuValidator);
		HEAL_LEVEL_BY_TIER = builder.comment("Healing speed level, same curve as tapping gold, so a half heart every 200 / level^1.5 ticks. The first entry is below the first tier, then one per tier reached. Capped at 10").defineList("healLevelByTier", List.<Number>of(3, 5, 8, 10), o -> o instanceof Number n && n.intValue() >= 1 && n.intValue() <= 10);
		DAMAGE_RESISTANCE_PER_TIER = builder.comment("Share of incoming damage resisted per toughness tier reached").defineInRange("damageResistancePerTier", 0.05, 0.0, 0.2);
		COMBAT_BUFF_BEU_PER_SECOND = builder.comment("BEU per second for the strength and speed boost after being hurt by a mob").defineInRange("combatBuffBeuPerSecond", 0.5, 0.0, 1000.0);
		IDLE_BUFF_BEU_PER_SECOND = builder.comment("BEU per second for the haste and speed boost out of combat").defineInRange("idleBuffBeuPerSecond", 0.1, 0.0, 1000.0);
		WATER_BREATHING_BEU_PER_SECOND = builder.comment("BEU per second to breathe underwater").defineInRange("waterBreathingBeuPerSecond", 0.1, 0.0, 1000.0);
		PLATE_LEECH_BEU_PER_SECOND = builder.comment("BEU each second a radiant's own worn shardplate draws from them while it isn't full").defineInRange("plateLeechBeuPerSecond", 10.0, 0.0, 10000.0);
		builder.pop();

		builder.push("surges");
		ABRASION_BEU_PER_TICK_PER_LEVEL = builder.comment("BEU per tick per mode level for abrasion").defineInRange("abrasionBeuPerTickPerLevel", 0.01, 0.0, 100.0);
		TENSION_BEU_PER_TICK_PER_LEVEL = builder.comment("BEU per tick per mode level for tension").defineInRange("tensionBeuPerTickPerLevel", 0.005, 0.0, 100.0);
		ILLUMINATION_BEU_PER_TICK = builder.comment("BEU per tick for illumination").defineInRange("illuminationBeuPerTick", 0.004, 0.0, 100.0);
		TRANSPORTATION_GLOW_BEU_PER_ENTITY = builder.comment("BEU per entity transportation marks with glowing").defineInRange("transportationGlowBeuPerEntity", 0.1, 0.0, 1000.0);
		GRAVITATION_FLIGHT_BEU_PER_TICK = builder.comment("BEU per tick spent flying with gravitation, per full Lashing when lashing yourself").defineInRange("gravitationFlightBeuPerTick", 0.025, 0.0, 100.0);
		GRAVITATION_LASH_BEU = builder.comment("BEU per hit to lash a target into the sky").defineInRange("gravitationLashBeu", 2.0, 0.0, 1000.0);
		GRAVITATION_LASH_TICKS = builder.comment("Ticks a target lashed by a gravitation punch falls toward the sky before its gravity returns").defineInRange("gravitationLashTicks", 60, 1, 1200);
		GRAVITATION_MAX_SELF_LASHINGS = builder.comment("Most Lashings a radiant can hold on themselves at once, a Half Lashing counts as 0.5").defineInRange("gravitationMaxSelfLashings", 10.0, 0.5, 100.0);
		GRAVITATION_LANDING_BEU = builder.comment("BEU to survive a landing that would kill, leaving half a heart").defineInRange("gravitationLandingBeu", 5.0, 0.0, 1000.0);
		GRAVITATION_LEGACY_FLIGHT = builder.comment("Also allow the old gravitation flight: gliding without an elytra and double jump flight").define("gravitationLegacyFlight", false);
		ADHESION_LASH_BEU = builder.comment("BEU per hit for a full lashing").defineInRange("adhesionLashBeu", 3.0, 0.0, 1000.0);
		ADHESION_REFUND_BEU_PER_SECOND = builder.comment("BEU refunded per second left when a full lashing is released").defineInRange("adhesionRefundBeuPerSecond", 0.05, 0.0, 1000.0);
		COHESION_BREAK_BEU = builder.comment("BEU per stone block broken with cohesion").defineInRange("cohesionBreakBeu", 1.0, 0.0, 1000.0);
		DIVISION_IGNITE_BEU = builder.comment("BEU per block set alight with division").defineInRange("divisionIgniteBeu", 1.0, 0.0, 1000.0);
		DIVISION_DESTROY_BEU = builder.comment("BEU per block destroyed with division").defineInRange("divisionDestroyBeu", 1.0, 0.0, 1000.0);
		DIVISION_WITHER_BEU = builder.comment("BEU per hit to wither a target with division").defineInRange("divisionWitherBeu", 3.0, 0.0, 1000.0);
		SOULCAST_BEU = builder.comment("BEU per block soulcast").defineInRange("soulcastBeu", 10.0, 0.0, 10000.0);
		SOULCAST_METAL_BEU = builder.comment("BEU per block soulcast into metal").defineInRange("soulcastMetalBeu", 40.0, 0.0, 10000.0);
		PROGRESSION_BONEMEAL_COST = builder.comment("BEU to trigger the bonemeal effect").defineInRange("progressionBonemealBeu", 1.0, 0.0, 1000.0);
		PROGRESSION_HEAL_COST = builder.comment("BEU per half a heart healed on another").defineInRange("progressionHealBeuPerHalfHeart", 2.0, 0.0, 1000.0);
		PROGRESSION_AGE_UP_COST = builder.comment("BEU per age up on a baby mob").defineInRange("progressionAgeUpBeu", 5.0, 0.0, 1000.0);
		builder.pop();

		builder.push("highstorm");
		HIGHSTORM_SEASON_SHAPE = builder.comment("How sharply storms speed up toward Midpeace. 1 is a plain yearly wave, higher keeps them slow for longer").defineInRange("seasonShape", 1.0, 0.25, 4.0);
		HIGHSTORM_IRREGULARITY = builder.comment("How much the days between storms wander from the seasonal curve").defineInRange("irregularity", 1.4, 0.0, 2.5);
		HIGHSTORM_MIDPEACE_DAYS = builder.comment("Roshar days of calm around Midpeace with no storms").defineInRange("midpeaceDays", 10.0, 0.0, 40.0);
		HIGHSTORM_TOP_Y = builder.comment("Height of the top of the storm").defineInRange("topY", 400, 64, 1087);
		HIGHSTORM_CALM_BAND = builder.comment("Blocks of calm air at the top of the storm that still fill gems and radiants").defineInRange("calmBand", 32, 0, 128);
		HIGHSTORM_HOURS = builder.comment("Rosharan hours a storm takes to pass over a spot after the usual four day gap. A Rosharan hour is 1000 ticks").defineInRange("stormHours", 6.0, 0.5, 24.0);
		HIGHSTORM_GAP_GROWTH = builder.comment("How much longer storms run after a long gap between them. 0 keeps every storm the same length").defineInRange("gapGrowth", 0.35, 0.0, 1.0);
		HIGHSTORM_DAMAGE_SCALE = builder.comment("Multiplier on debris damage to anyone caught outside").defineInRange("damageScale", 1.0, 0.0, 10.0);
		HIGHSTORM_KNOCKBACK_SCALE = builder.comment("Multiplier on the wind's push").defineInRange("knockbackScale", 1.0, 0.0, 10.0);
		WINDRUNNER_CARRY_CAP = builder.comment("Fastest the stormwinds carry a windrunner, in blocks a second. Raise it if your server loads chunks fast").defineInRange("windrunnerCarryCap", 45.0, 0.0, 200.0);
		CREM_ENABLED = builder.comment("Storms leave crem on exposed natural ground").define("cremEnabled", true);
		CREM_AMOUNT = builder.comment("Multiplier on how much crem each storm leaves").defineInRange("cremAmount", 1.0, 0.0, 3.0);
		HIGHSTORM_WORLD_DAMAGE = builder.comment("OFF never changes blocks, LIGHT strips plants and natural leaves and puts out fires, FULL also knocks off torches and loose blocks").defineEnum("worldDamage", WorldDamage.LIGHT);
		builder.pop();

		NIGHTBLOOD_SPOILERS = builder.comment("Enable this to allow Nightblood to have certain feature, which is spoilers for WindAndTruth").define("nightbloodSpoilers", true);

		SHARDPLATE_PROTECTION_INVESTITURE_COST = builder.comment("BEU the plate spends per point of damage it absorbs").defineInRange("shardplateProtectionBeuPerDamage", 10.0, 0.0, 10000.0);

		builder.push("gems");
		SPHERE_LEAK_DAYS = builder.comment("Days for a full sphere to go dun, 0 for never").defineInRange("sphereLeakDays", 5.0, 0.0, 365.0);
		UNCUT_LEAK_DAYS = builder.comment("Days for a full uncut gem to go dun, 0 for never").defineInRange("uncutLeakDays", 1.0, 0.0, 365.0);
		SMALL_CUT_LEAK_DAYS = builder.comment("Days for a full small cut gem to go dun before its cut's scale, 0 for never").defineInRange("smallCutLeakDays", 10.0, 0.0, 365.0);
		MEDIUM_CUT_LEAK_DAYS = builder.comment("Days for a full medium cut gem to go dun before its cut's scale, 0 for never").defineInRange("mediumCutLeakDays", 20.0, 0.0, 365.0);
		LARGE_CUT_LEAK_DAYS = builder.comment("Days for a full large cut gem to go dun before its cut's scale, 0 for never").defineInRange("largeCutLeakDays", 30.0, 0.0, 365.0);
		GEM_DUN_CURVE = builder.comment("How long a gem holds its light before fading. 1 leaks evenly, 5 keeps a full gem 97% bright halfway through and 76% at three quarters").defineInRange("dunCurve", 5.0, 1.0, 20.0);
		builder.pop();

		builder.push("bridge");
		BRIDGE_CARRIERS_FOR_FULL_SPEED = builder
				.comment("How many players carrying a bridge it takes to run at full speed. Set to 1 to test alone")
				.defineInRange("carriersForFullSpeed", 2, 1, 3);
		BRIDGE_UNDERMANNED_SPEED = builder
				.comment("Speed multiplier for carriers when there are fewer of them than carriersForFullSpeed")
				.defineInRange("undermannedSpeed", 0.5, 0.05, 1.0);
		builder.pop();

		final Predicate<Object> elementValidator = o -> o instanceof String;

		SECOND_IDEALS = builder.defineList(
				"second_ideals",
				List.of(
						"I will protect those who cannot protect themselves.", //windrunner
						"I swear to seek justice, to let it guide me, until I find a more perfect Ideal.", //skybreaker
						"To control my power, I will control myself.", //dustbringer
						"I will remember those who have been forgotten.", //edgedancer
						"I will seek the truth wherever it is hidden.", //truthwatcher
						IDEAL_NOT_IMPLEMENTED, //lightweaver
						"I will reach my potential.", //elsecaller //Needs to be better, not accurate to canon
						"I will seek freedom for those in bondage.", //willshaper
						"I will step forward when others fall back.", //stoneward
						"I will unite instead of divide." //bondsmith
				),
				elementValidator);

		THIRD_IDEALS = builder.defineList(
				"third_ideals",
				List.of(
						"I will protect even those I hate, so long as it is right.", //windrunner
						IDEAL_NOT_IMPLEMENTED, //skybreaker
						"To understand my power, I will understand what power is", //dustbringer
						"I will listen to those who have been ignored.", //edgedancer
						IDEAL_NOT_IMPLEMENTED, //truthwatcher
						IDEAL_NOT_IMPLEMENTED, //lightweaver
						"I will achieve my goals, no matter the cost", //elsecaller
						"I will fight oppression", //willshaper
						"I will be the foundation on which others can build.", //stoneward
						"I will take responsibility for what I have done. If I must fall, I will rise each time a better" //bondsmith
				),
				elementValidator);

		FOURTH_IDEALS = builder.defineList(
				"fourth_ideals",
				List.of(
						"I accept that there will be those I cannot protect.", //windrunner
						IDEAL_NOT_IMPLEMENTED, //skybreaker
						"I will accept that destruction is sometimes necessary", //dustbringer
						IDEAL_NOT_IMPLEMENTED, //edgedancer
						IDEAL_NOT_IMPLEMENTED, //truthwatcher
						IDEAL_NOT_IMPLEMENTED, //lightweaver
						"I will accept that some goals are unobtainable", //elsecaller
						IDEAL_NOT_IMPLEMENTED, //willshaper
						IDEAL_NOT_IMPLEMENTED, //stoneward
						IDEAL_NOT_IMPLEMENTED //bondsmith
				),
				elementValidator);

		FIFTH_IDEALS = builder.defineList(
				"fifth_ideals",
				List.of(
						"I will protect myself, so that I may continue to protect others. ", //windrunner
						"I am THE LAW", //skybreaker
						IDEAL_NOT_IMPLEMENTED, //dustbringer
						IDEAL_NOT_IMPLEMENTED, //edgedancer
						IDEAL_NOT_IMPLEMENTED, //truthwatcher
						IDEAL_NOT_IMPLEMENTED, //lightweaver
						IDEAL_NOT_IMPLEMENTED, //elsecaller
						IDEAL_NOT_IMPLEMENTED, //willshaper
						IDEAL_NOT_IMPLEMENTED, //stoneward
						IDEAL_NOT_IMPLEMENTED //bondsmith
				),
				elementValidator);


		builder.pop();
		configSpec = builder.build();
	}

	@Override
	public String getFileName()
	{
		return "SurgebindingServer";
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
		for (ModConfigSpec.ConfigValue<?> value : List.of(
				MAX_SHARDBLADES, DEATH_DISMISSES_SHARDBLADES, MAX_STORMLIGHT_BEU_BY_IDEAL, LEAK_BEU_PER_SECOND_BY_IDEAL, EFFICIENCY_BY_IDEAL, HONORBLADE_EFFICIENCY,
				HEAL_BEU_PER_HALF_HEART, LOW_LIGHT_FRACTION, LOW_LIGHT_HEAL_COST_MULTIPLIER, REGEN_TIERS_BEU, TOUGHNESS_TIERS_BEU,
				HEAL_LEVEL_BY_TIER, DAMAGE_RESISTANCE_PER_TIER,
				COMBAT_BUFF_BEU_PER_SECOND, IDLE_BUFF_BEU_PER_SECOND, WATER_BREATHING_BEU_PER_SECOND, PLATE_LEECH_BEU_PER_SECOND,
				ABRASION_BEU_PER_TICK_PER_LEVEL, TENSION_BEU_PER_TICK_PER_LEVEL, ILLUMINATION_BEU_PER_TICK,
				TRANSPORTATION_GLOW_BEU_PER_ENTITY, GRAVITATION_FLIGHT_BEU_PER_TICK, GRAVITATION_LASH_BEU, GRAVITATION_LASH_TICKS,
				GRAVITATION_MAX_SELF_LASHINGS, GRAVITATION_LANDING_BEU, GRAVITATION_LEGACY_FLIGHT,
				ADHESION_LASH_BEU, ADHESION_REFUND_BEU_PER_SECOND, COHESION_BREAK_BEU, DIVISION_IGNITE_BEU,
				DIVISION_DESTROY_BEU, DIVISION_WITHER_BEU, SOULCAST_BEU, SOULCAST_METAL_BEU,
				PROGRESSION_BONEMEAL_COST, PROGRESSION_HEAL_COST, PROGRESSION_AGE_UP_COST,
				SHARDPLATE_PROTECTION_INVESTITURE_COST, BRIDGE_CARRIERS_FOR_FULL_SPEED, BRIDGE_UNDERMANNED_SPEED))
		{
			value.clearCache();
		}
	}

	//ideals count from 1, anything below uses the first entry and anything past the list uses the last
	public static double byIdeal(ModConfigSpec.ConfigValue<List<? extends Number>> value, int ideal)
	{
		return at(value, ideal - 1);
	}

	public static double at(ModConfigSpec.ConfigValue<List<? extends Number>> value, int index)
	{
		List<? extends Number> values = value.get();
		if (values.isEmpty())
		{
			return 0;
		}
		return values.get(Math.clamp(index, 0, values.size() - 1)).doubleValue();
	}

	//BEU straight from a config value, as investiture units
	public static long units(ModConfigSpec.DoubleValue beu)
	{
		return InvestitureUnits.fromBeu(beu.get());
	}

	public String getIdeal(int ideal, int order)
	{
		String idealString = null;

		switch (ideal)
		{
			default:
			case 1:
				idealString = "life before death, strength before weakness, journey before destination";
				break;
			case 2:
				idealString = SECOND_IDEALS.get().get(order);
				break;
			case 3:
				idealString = THIRD_IDEALS.get().get(order);
				break;
			case 4:
				idealString = FOURTH_IDEALS.get().get(order);
				break;
			case 5:
				idealString = FIFTH_IDEALS.get().get(order);
				break;
		}

		return cleanIdeal(idealString);
	}

	//todo move this to a utility class
	public static String cleanIdeal(String idealString)
	{
		String cleanedString = idealString
				.replace(" ", "")
				.replace(",", "")
				.replace(".", "")
				.replace(";", "")
				.toLowerCase(Locale.ROOT);

		return cleanedString;
	}
}