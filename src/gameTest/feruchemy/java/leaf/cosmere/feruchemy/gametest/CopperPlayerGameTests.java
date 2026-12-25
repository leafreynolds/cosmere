/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.feruchemy.gametest;

import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.manifestation.Manifestation;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.cap.item.CosmereItemCapabilities;
import leaf.cosmere.feruchemy.common.Feruchemy;
import leaf.cosmere.feruchemy.common.manifestation.FeruchemyCopper;
import leaf.cosmere.feruchemy.common.registries.FeruchemyItems;
import leaf.cosmere.gametest.CurioTestHelper;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Feruchemy.MODID)
@PrefixGameTestTemplate(false)
public class CopperPlayerGameTests
{
	//reaching level 30 from nothing takes 1395 points
	private static final int LEVEL_30_XP = 1395;

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void copperNecklaceBanksThirtyLevels(GameTestHelper helper)
	{
		FakePlayer player = TestPlayers.standingAt(helper, new BlockPos(3, 2, 3));
		ISpiritweb spiritweb = SpiritwebCapability.get(player).orElseThrow();
		Manifestation copper = Manifestations.ManifestationTypes.FERUCHEMY.getManifestation(Metals.MetalType.COPPER.getID());
		spiritweb.giveManifestation(copper, 10);
		ItemStack necklace = CurioTestHelper.equip(helper, player, "necklace", new ItemStack(FeruchemyItems.METAL_NECKLACES.get(Metals.MetalType.COPPER).get()));
		IInvestitureStore store = CosmereItemCapabilities.getInvestitureStore(necklace);

		player.giveExperiencePoints(LEVEL_30_XP);
		helper.assertTrue(player.experienceLevel == 30, "the player should start at level 30, is " + player.experienceLevel);

		//storing moves a level each active tick, so run enough of them to empty the player
		spiritweb.setMode(copper, 1);
		storeOrTapUntilDone(player, spiritweb, copper);
		helper.assertTrue(player.totalExperience == 0, "a copper necklace should bank all 30 levels, " + player.totalExperience + " points were left");
		long banked = InvestitureUnits.fromBeu((double) LEVEL_30_XP / FeruchemyCopper.XP_PER_BEU);
		helper.assertTrue(Math.abs(store.totalAmount() - banked) <= 1, "the necklace should hold 1395 points of xp, holds " + InvestitureUnits.format(store.totalAmount()) + " BEU");

		//tapping gives it all back
		spiritweb.setMode(copper, -1);
		storeOrTapUntilDone(player, spiritweb, copper);
		helper.assertTrue(player.experienceLevel == 30, "tapping should give back the 30 levels, gave " + player.experienceLevel);
		helper.succeed();
	}

	private static void storeOrTapUntilDone(FakePlayer player, ISpiritweb spiritweb, Manifestation copper)
	{
		for (int i = 0; i < 40; i++)
		{
			//line the tick count up so copper's once a second check fires
			player.tickCount = Math.floorMod(-copper.getPowerID(), 20) + i * 20;
			copper.tick(spiritweb);
		}
	}
}
