/*
 * File updated ~ 27 - 4 - 2026 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.compat.jei;

import leaf.cosmere.api.Constants;
import leaf.cosmere.sandmastery.common.registries.SandmasteryDataComponents;
import leaf.cosmere.sandmastery.common.registries.SandmasteryItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

@JeiPlugin
public class SandmasteryJEICompat implements IModPlugin
{
	@Override
	public ResourceLocation getPluginUid()
	{
		return Constants.Resources.JEI_SANDMASTERY;
	}

	@Override
	public void registerItemSubtypes(ISubtypeRegistration registration)
	{
		registration.registerSubtypeInterpreter(SandmasteryItems.QIDO_ITEM.asItem(), QIDO_WATER);
	}

	//each fill level shows separately, but recipes match any qido
	private static final ISubtypeInterpreter<ItemStack> QIDO_WATER = new ISubtypeInterpreter<>()
	{
		@Override
		public Object getSubtypeData(ItemStack ingredient, UidContext context)
		{
			if (context == UidContext.Recipe)
			{
				return null;
			}
			return ingredient.get(SandmasteryDataComponents.QIDO_WATER.get());
		}

		@Override
		public String getLegacyStringSubtypeInfo(ItemStack ingredient, UidContext context)
		{
			Object data = getSubtypeData(ingredient, context);
			return data == null ? "" : data.toString();
		}
	};
}