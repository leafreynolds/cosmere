/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.gems;

import leaf.cosmere.surgebinding.common.registries.SurgebindingDataComponents;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

//what an uncut stone becomes at the gem cutting station, any light it held is lost in the cutting
public final class GemCutting
{
	//out of 100
	private static final int PERFECT_CHANCE = 5;
	private static final int FLAWED_CHANCE = 30;

	private GemCutting()
	{
	}

	public static boolean canCut(ItemStack stack)
	{
		GemData data = Gems.get(stack);
		return data != null && data.form() == GemForm.UNCUT;
	}

	//one whole gem of the same size, how well it was cut is down to luck
	public static ItemStack cutWhole(GemData data, RandomSource random)
	{
		ItemStack cut = new ItemStack(SurgebindingItems.cut(Gems.sizeOf(data.volume()), data.gem()).get());
		cut.set(SurgebindingDataComponents.GEM_CUT.get(), rollCut(random));
		return cut;
	}

	public static GemCut rollCut(RandomSource random)
	{
		int roll = random.nextInt(100);
		if (roll < PERFECT_CHANCE)
		{
			return GemCut.PERFECT;
		}
		return roll < PERFECT_CHANCE + FLAWED_CHANCE ? GemCut.FLAWED : GemCut.FINE;
	}

	//spheres take whatever pieces the stone breaks into, so the split is random
	//about half the stone survives as usable pieces
	//up to half of that goes to broams, then marks, and half the scraps are chips
	public static List<ItemStack> cutIntoSpheres(GemData data, RandomSource random)
	{
		int budget = (int) Math.round(data.volume() * (0.4 + random.nextDouble() * 0.2));

		int broams = pieces(budget, Sphere.BROAM.volume(), random);
		budget -= broams * Sphere.BROAM.volume();
		int marks = pieces(budget, Sphere.MARK.volume(), random);
		budget -= marks * Sphere.MARK.volume();
		int chips = budget / 2;

		List<ItemStack> result = new ArrayList<>();
		addStacks(result, SurgebindingItems.sphere(Sphere.BROAM, data.gem()).asItem(), broams);
		addStacks(result, SurgebindingItems.sphere(Sphere.MARK, data.gem()).asItem(), marks);
		addStacks(result, SurgebindingItems.sphere(Sphere.CHIP, data.gem()).asItem(), chips);
		return result;
	}

	//at least one if it fits, at most half the budget
	private static int pieces(int budget, int volume, RandomSource random)
	{
		if (budget < volume)
		{
			return 0;
		}
		return 1 + random.nextInt(Math.max(1, budget / 2 / volume));
	}

	private static void addStacks(List<ItemStack> result, Item item, int count)
	{
		int max = item.getDefaultMaxStackSize();
		while (count > 0)
		{
			int size = Math.min(max, count);
			result.add(new ItemStack(item, size));
			count -= size;
		}
	}
}
