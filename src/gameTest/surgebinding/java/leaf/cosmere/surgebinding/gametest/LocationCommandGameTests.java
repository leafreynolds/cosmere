package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.commands.subcommands.LocationCommand;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDimensions;
import leaf.cosmere.surgebinding.common.worldgen.RosharMap;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

//location jumps stay inside their own realm
@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class LocationCommandGameTests
{
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void eachRealmOffersOnlyItsOwnSites(GameTestHelper helper)
	{
		var roshar = LocationCommand.sites(SurgebindingDimensions.ROSHAR_DIM_KEY).keySet();
		var shadesmar = LocationCommand.sites(SurgebindingDimensions.SHADESMAR_DIM_KEY).keySet();
		RosharMap map = RosharMap.get();
		helper.assertTrue(!roshar.isEmpty() && !shadesmar.isEmpty(), "both realms should have sites");
		helper.assertTrue(roshar.containsAll(map.physicalSites().keySet()), "roshar should offer physical sites");
		helper.assertTrue(shadesmar.equals(map.cognitiveSites().keySet()),
				"shadesmar should offer only cognitive sites, got " + shadesmar);
		helper.assertTrue(map.cognitiveSites().keySet().stream()
						.filter(s -> !map.physicalSites().containsKey(s)).noneMatch(roshar::contains),
				"roshar shouldn't offer cognitive sites");
		helper.assertTrue(LocationCommand.sites(Level.OVERWORLD).isEmpty(), "the overworld has no sites");
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void sitesAreUsableOnlyFromTheirRealm(GameTestHelper helper)
	{
		var roshar = SurgebindingDimensions.ROSHAR_DIM_KEY;
		var shadesmar = SurgebindingDimensions.SHADESMAR_DIM_KEY;
		helper.assertTrue(LocationCommand.refusal(roshar, roshar) == null, "roshar sites work in roshar");
		helper.assertTrue(LocationCommand.refusal(shadesmar, shadesmar) == null, "shadesmar sites work in shadesmar");
		helper.assertTrue(LocationCommand.refusal(shadesmar, roshar) != null, "roshar sites refused from shadesmar");
		helper.assertTrue(LocationCommand.refusal(roshar, shadesmar) != null, "shadesmar sites refused from roshar");
		helper.assertTrue(LocationCommand.refusal(Level.OVERWORLD, roshar) != null, "roshar sites refused elsewhere");
		helper.succeed();
	}
}
