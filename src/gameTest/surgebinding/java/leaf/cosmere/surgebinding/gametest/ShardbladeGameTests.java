package leaf.cosmere.surgebinding.gametest;

import leaf.cosmere.gametest.HarnessGameTests;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(Surgebinding.MODID)
@PrefixGameTestTemplate(false)
public class ShardbladeGameTests
{
	//a tier's -1 uses broke blades on the first hit in 1.21
	@GameTest(template = HarnessGameTests.FLOOR, templateNamespace = HarnessGameTests.FLOOR_NAMESPACE)
	public static void bladesNeverBreak(GameTestHelper helper)
	{
		List<Item> blades = new ArrayList<>();
		SurgebindingItems.HONORBLADES.values().forEach(blade -> blades.add(blade.get()));
		blades.add(SurgebindingItems.SHARDBLADE.get());
		blades.add(SurgebindingItems.NIGHTBLOOD.get());

		ServerLevel level = helper.getLevel();
		for (Item item : blades)
		{
			ItemStack blade = new ItemStack(item);
			helper.assertFalse(blade.isDamageableItem(), item + " can take damage");
			blade.hurtAndBreak(100, level, null, broken -> {});
			helper.assertFalse(blade.isEmpty(), item + " broke");
		}
		helper.succeed();
	}
}
