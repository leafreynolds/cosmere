package leaf.cosmere.surgebinding.common.compat.jei;

import leaf.cosmere.surgebinding.common.gems.GemData;
import leaf.cosmere.surgebinding.common.gems.GemForm;
import leaf.cosmere.surgebinding.common.gems.Gems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

//one uncut stone at the station, cut whole or crouched into spheres
public record GemCuttingRecipe(Item input, GemData data, boolean spheres)
{
	//every uncut gem, other mods' ones from the data map included
	public static List<GemCuttingRecipe> all()
	{
		List<GemCuttingRecipe> recipes = new ArrayList<>();
		for (Item item : BuiltInRegistries.ITEM)
		{
			GemData data = Gems.get(item.getDefaultInstance());
			if (data != null && data.form() == GemForm.UNCUT)
			{
				recipes.add(new GemCuttingRecipe(item, data, false));
				recipes.add(new GemCuttingRecipe(item, data, true));
			}
		}
		return recipes;
	}
}
