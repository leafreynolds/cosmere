package leaf.cosmere.sandmastery.gametest;

import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.config.SandmasteryConfigs;
import leaf.cosmere.sandmastery.common.manifestation.MasteryCushion;
import leaf.cosmere.sandmastery.common.utils.RibbonRules;
import leaf.cosmere.sandmastery.common.utils.SandmasteryConstants;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Sandmastery.MODID)
@PrefixGameTestTemplate(false)
public class RibbonStateGameTests
{
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void boosterSplitsLeftoverToLastUsed(GameTestHelper helper)
	{
		helper.assertTrue(RibbonRules.boostShare(3, 2, true) == 2, "the last used power should get the leftover ribbon");
		helper.assertTrue(RibbonRules.boostShare(3, 2, false) == 1, "the other power should get an even share");
		helper.assertTrue(RibbonRules.boostShare(0, 2, true) == 0, "boosted with an empty reserve");
		helper.assertTrue(RibbonRules.boostShare(3, 0, true) == 0, "boosted with no powers in use");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void workingPowersLeaveTheField(GameTestHelper helper)
	{
		FakePlayer player = SandCostGameTests.master(helper, 4);
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		SandmasterySpiritwebSubmodule ribbons = SandmasterySpiritwebSubmodule.get(spiritweb);
		ribbons.allocate(SandmasterySpiritwebSubmodule.RESERVE, 1, 4);
		ribbons.allocate(Taldain.Mastery.ELEVATE.ordinal(), 3, 4);
		helper.assertTrue(ribbons.fieldCount() == 4, "idle allocated ribbons should guard with the reserve");

		ribbons.updateFlags(SandmasteryConstants.ELEVATE_HOTKEY_FLAG);
		ribbons.tickServer(spiritweb);
		helper.assertTrue(ribbons.isInUse(Taldain.Mastery.ELEVATE), "holding elevate didn't put it in use");
		helper.assertTrue(ribbons.fieldCount() == 1, "elevate's ribbons should leave the field while lifting, field is " + ribbons.fieldCount());

		ribbons.updateFlags(SandmasteryConstants.ELEVATE_HOTKEY_FLAG | SandmasteryConstants.BOOST_HOTKEY_FLAG);
		ribbons.tickServer(spiritweb);
		helper.assertTrue(ribbons.fieldCount() == 0, "boosting should pull the reserve out of the field");
		helper.assertTrue(ribbons.ribbonsFor(Taldain.Mastery.ELEVATE) == 4, "boosting should give elevate the reserve ribbon");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE, timeoutTicks = 400)
	public static void fizzledRibbonsReform(GameTestHelper helper)
	{
		FakePlayer player = SandCostGameTests.master(helper, 2);
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		SandmasterySpiritwebSubmodule ribbons = SandmasterySpiritwebSubmodule.get(spiritweb);
		ribbons.allocate(SandmasterySpiritwebSubmodule.RESERVE, 2, 2);
		ribbons.fizzle(player, player.position());
		helper.assertTrue(ribbons.fieldCount() == 1, "a fizzled ribbon still guards");

		helper.runAfterDelay(SandmasteryConfigs.SERVER.FIZZLE_REFORM_TICKS.get() + 1, () ->
		{
			ribbons.tickServer(spiritweb);
			helper.assertTrue(ribbons.getFizzled() == 0, "the fizzled ribbon never re-formed");
			helper.assertTrue(ribbons.fieldCount() == 2, "the re-formed ribbon should be back in the field");
			helper.succeed();
		});
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void clashesFavourPractice(GameTestHelper helper)
	{
		helper.assertTrue(RibbonRules.onlyWeakerFizzlesChance(500, 500, 1000) == 0, "equal masters should always both fizzle");
		helper.assertTrue(RibbonRules.onlyWeakerFizzlesChance(0, 5000, 1000) == 0.9, "a huge gap should cap at 90%");
		helper.assertTrue(RibbonRules.onlyWeakerFizzlesChance(0, 500, 1000) == 0.5, "half the scale should be an even chance");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void hardHitsForceThroughTheField(GameTestHelper helper)
	{
		float small = RibbonRules.meleeAbsorbed(2, 4, 8);
		float big = RibbonRules.meleeAbsorbed(20, 4, 8);
		double cap = 8 * (1 - Math.pow(0.75, 4));
		helper.assertTrue(small / 2 > big / 20, "a big hit should be soaked by a smaller share than a small one");
		helper.assertTrue(big < cap, "no hit should be soaked past the field's cap");
		helper.assertTrue(RibbonRules.meleeAbsorbed(5, 0, 8) == 0, "no field soaked damage");
		helper.assertTrue(RibbonRules.meleeAbsorbed(5, 6, 8) - RibbonRules.meleeAbsorbed(5, 5, 8) < RibbonRules.meleeAbsorbed(5, 2, 8) - RibbonRules.meleeAbsorbed(5, 1, 8), "each ribbon should help less than the last");

		helper.assertTrue(RibbonRules.deflectChance(4, 1, 4) > RibbonRules.deflectChance(4, 3, 4), "faster projectiles should get past more often");
		helper.assertTrue(RibbonRules.deflectChance(4, 4, 4) == 0, "projectiles at the max speed should always get past");
		helper.assertTrue(RibbonRules.deflectChance(0, 1, 4) == 0, "no field deflected a projectile");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void cushionSlowsGradually(GameTestHelper helper)
	{
		//falling fast with 8 blocks to go, stepped the way the game moves a player each tick
		double height = 8;
		double vy = -2.0;
		double biggestSlowdown = 0;
		int ticks = 0;
		while (height > 0 && ticks < 200)
		{
			double before = vy;
			vy = MasteryCushion.cushionBrake(vy, height, 0.15);
			vy = (vy - 0.08) * 0.98;
			biggestSlowdown = Math.max(biggestSlowdown, vy - before);
			height += vy;
			ticks++;
		}
		helper.assertTrue(-vy < 0.3, "should touch down gently, landed at " + (-vy) + " blocks a tick");
		helper.assertTrue(ticks >= 5, "the catch should take a while, took " + ticks + " ticks");
		helper.assertTrue(biggestSlowdown < 0.6, "no single tick should stop most of the fall, biggest slowdown was " + biggestSlowdown);
		helper.succeed();
	}
}
