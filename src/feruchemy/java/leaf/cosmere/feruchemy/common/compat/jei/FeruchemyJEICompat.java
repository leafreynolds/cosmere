/*
 * File updated ~ 23 - 8 - 2026 ~ Leaf
 */

package leaf.cosmere.feruchemy.common.compat.jei;

import leaf.cosmere.api.Constants;
import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.text.TextHelper;
import leaf.cosmere.common.compat.jei.CustomDataSubtypeInterpreter;
import leaf.cosmere.feruchemy.common.registries.FeruchemyItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

@JeiPlugin
public class FeruchemyJEICompat implements IModPlugin
{
	@Override
	public ResourceLocation getPluginUid()
	{
		return Constants.Resources.JEI_FERUCHEMY;
	}

	@Override
	public void registerItemSubtypes(ISubtypeRegistration registration)
	{
		//empty and charged metalminds differ only by CUSTOM_DATA, so we have to tell JEI
		registration.registerSubtypeInterpreter(FeruchemyItems.BANDS_OF_MOURNING.asItem(), CustomDataSubtypeInterpreter.ALL);
		for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{
			if (metalType.hasFeruchemicalEffect())
			{
				registration.registerSubtypeInterpreter(FeruchemyItems.METAL_NECKLACES.get(metalType).asItem(), CustomDataSubtypeInterpreter.ALL);
				registration.registerSubtypeInterpreter(FeruchemyItems.METAL_RINGS.get(metalType).asItem(), CustomDataSubtypeInterpreter.ALL);
				registration.registerSubtypeInterpreter(FeruchemyItems.METAL_BRACELETS.get(metalType).asItem(), CustomDataSubtypeInterpreter.ALL);
				registration.registerSubtypeInterpreter(FeruchemyItems.METAL_MEDALLIONS.get(metalType).asItem(), CustomDataSubtypeInterpreter.ALL);
			}
		}
	}

	@Override
	public void registerRecipes(IRecipeRegistration reg)
	{
		for (Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{
			if (metalType.hasFeruchemicalEffect())
			{
				addItemInfoPage(reg, FeruchemyItems.METAL_NECKLACES.get(metalType).asItem());
				addItemInfoPage(reg, FeruchemyItems.METAL_RINGS.get(metalType).asItem());
				addItemInfoPage(reg, FeruchemyItems.METAL_BRACELETS.get(metalType).asItem());
				addItemInfoPage(reg, FeruchemyItems.METAL_MEDALLIONS.get(metalType).asItem());
			}
		}
	}

	private void addItemInfoPage(IRecipeRegistration reg, Item item)
	{
		reg.addIngredientInfo(
				item.getDefaultInstance(),
				VanillaTypes.ITEM_STACK,
				TextHelper.createTranslatedText(String.format("item.%s.%s.tooltip", getPluginUid().getNamespace(), item)
				));
	}

}
