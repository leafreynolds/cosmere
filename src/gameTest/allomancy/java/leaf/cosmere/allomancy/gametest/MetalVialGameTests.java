package leaf.cosmere.allomancy.gametest;

import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.items.MetalVialItem;
import leaf.cosmere.allomancy.common.registries.AllomancyItems;
import leaf.cosmere.api.Metals;
import leaf.cosmere.gametest.HarnessGameTests;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

//the vial model picks its shaving steps and their colours from these
@GameTestHolder(Allomancy.MODID)
@PrefixGameTestTemplate(false)
public class MetalVialGameTests
{
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void vialFillsAStepPerMetal(GameTestHelper helper)
	{
		for (int count = 0; count <= 16; count++)
		{
			int steps = MetalVialItem.fillSteps(vial(Metals.MetalType.IRON, count));
			helper.assertTrue(steps == count, count + " metals should show " + count + " steps, shows " + steps);
		}
		helper.succeed();
	}

	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void stepsTakeTheColourOfTheMetalAtTheirHeight(GameTestHelper helper)
	{
		ItemStack vial = vial(Metals.MetalType.IRON, 3);
		MetalVialItem.addMetals(vial, Metals.MetalType.GOLD.getID(), 1);
		MetalVialItem.addMetals(vial, Metals.MetalType.TIN.getID(), 2);

		int iron = Metals.MetalType.IRON.getColorValue();
		int gold = Metals.MetalType.GOLD.getColorValue();
		int tin = Metals.MetalType.TIN.getColorValue();
		int[] expected = {iron, iron, iron, gold, tin, tin};
		for (int step = 0; step < expected.length; step++)
		{
			helper.assertTrue(MetalVialItem.stepColour(vial, step) == expected[step], "step " + step + " has the wrong metal");
		}
		helper.assertTrue(MetalVialItem.stepColour(vial, 6) == -1, "only six steps are filled");
		helper.assertTrue(MetalVialItem.stepColour(new ItemStack(AllomancyItems.METAL_VIAL.get()), 0) == -1, "an empty vial has nothing to tint");
		helper.succeed();
	}

	private static ItemStack vial(Metals.MetalType metal, int count)
	{
		ItemStack vial = new ItemStack(AllomancyItems.METAL_VIAL.get());
		if (count > 0)
		{
			MetalVialItem.addMetals(vial, metal.getID(), count);
		}
		return vial;
	}
}
