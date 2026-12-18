package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.investiture.IInvestitureStore;
import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.entities.HighstormBasketBlockEntity;
import leaf.cosmere.surgebinding.common.capabilities.SurgebindingSpiritwebSubmodule;
import leaf.cosmere.surgebinding.common.gems.Sphere;
import leaf.cosmere.surgebinding.common.investiture.Stormlight;
import leaf.cosmere.surgebinding.common.registries.SurgebindingBlocks;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class HighstormBasketGameTests
{
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void basketFillsItsGemsInAStorm(GameTestHelper helper)
	{
		BlockPos pos = new BlockPos(1, 2, 1);
		helper.setBlock(pos, SurgebindingBlocks.HIGHSTORM_BASKET.getBlock());
		HighstormBasketBlockEntity basket = helper.getBlockEntity(pos);

		ItemStack broam = SurgebindingItems.sphere(Sphere.BROAM, Roshar.Gemstone.SAPPHIRE).get().getDefaultInstance();
		ItemStack emerald = new ItemStack(Items.EMERALD);
		helper.assertTrue(basket.canPlaceItem(0, broam), "a basket should take a sphere");
		helper.assertTrue(basket.canPlaceItem(1, emerald), "a basket should take another mod's gem");
		helper.assertFalse(basket.canPlaceItem(2, new ItemStack(Items.DIRT)), "a basket shouldn't take dirt");
		basket.setItem(0, broam);
		basket.setItem(1, emerald);

		//the test level is never roshar, so storm ticks are driven by hand
		helper.assertFalse(SurgebindingSpiritwebSubmodule.isInHighstorm(helper.getLevel(),
				helper.absolutePos(pos).above()), "the test level shouldn't be in a highstorm");
		for (int tick = 0; tick < 20; tick++)
		{
			basket.charge();
		}
		for (int slot = 0; slot < 2; slot++)
		{
			ItemStack stack = basket.getItem(slot);
			IInvestitureStore store = Stormlight.store(stack);
			helper.assertTrue(store != null && Stormlight.stored(stack) >= store.capacity() - 20,
					stack.getItem() + " wasn't full after a second of storm in the basket");
		}
		helper.succeed();
	}
}
