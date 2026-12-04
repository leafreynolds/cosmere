/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.sandmastery.gametest;

import leaf.cosmere.api.Taldain;
import leaf.cosmere.api.investiture.InvestitureUnits;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.gametest.TestPlayers;
import leaf.cosmere.sandmastery.common.Sandmastery;
import leaf.cosmere.sandmastery.common.manifestation.SandmasteryManifestation;
import leaf.cosmere.sandmastery.common.registries.SandmasteryManifestations;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Sandmastery.MODID)
@PrefixGameTestTemplate(false)
public class SandCostGameTests
{
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void sandCostsGrowWithHeight(GameTestHelper helper)
	{
		SandmasteryManifestation projectile = SandmasteryManifestations.SANDMASTERY_POWERS.get(Taldain.Mastery.PROJECTILE).get();
		SandmasteryManifestation elevate = SandmasteryManifestations.SANDMASTERY_POWERS.get(Taldain.Mastery.ELEVATE).get();

		//the floor is at y 1, so standing at y 2 is one block up
		FakePlayer onFloor = TestPlayers.standingAt(helper, new BlockPos(3, 2, 3));
		ISpiritweb low = SpiritwebCapability.get(onFloor).orElseThrow();
		helper.assertTrue(projectile.getSandCost(low) == InvestitureUnits.fromBeu(0.25), "a projectile one block up should cost 0.25 BEU, costs " + InvestitureUnits.format(projectile.getSandCost(low)));
		helper.assertTrue(elevate.getSandCost(low) == InvestitureUnits.fromBeu(0.002), "elevate one block up should cost 0.002 BEU a tick, costs " + InvestitureUnits.format(elevate.getSandCost(low)));

		FakePlayer raised = TestPlayers.standingAt(helper, new BlockPos(3, 4, 3));
		ISpiritweb high = SpiritwebCapability.get(raised).orElseThrow();
		helper.assertTrue(projectile.getSandCost(high) == InvestitureUnits.fromBeu(0.75), "a projectile three blocks up should cost 0.75 BEU, costs " + InvestitureUnits.format(projectile.getSandCost(high)));
		helper.succeed();
	}
}
