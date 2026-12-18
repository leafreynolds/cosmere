/*
 * File updated ~ 10 - 10 - 2024 ~ Leaf
 */

package leaf.cosmere.tools;

import leaf.cosmere.api.helpers.RegistryHelper;
import leaf.cosmere.api.text.StringHelper;
import leaf.cosmere.tools.common.CosmereTools;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.data.LanguageProvider;

public class ToolsEngLangGen extends LanguageProvider
{
	public ToolsEngLangGen(PackOutput output)
	{
		super(output, CosmereTools.MODID, "en_us");
	}

	@Override
	protected void addTranslations()
	{
		addItemsAndBlocks();
		addCreativeTabs();
	}


	private void addItemsAndBlocks()
	{
		//Items and Blocks
		for (Item item : BuiltInRegistries.ITEM)
		{
			final ResourceLocation registryName = RegistryHelper.get(item);
			if (registryName.getNamespace().contentEquals(CosmereTools.MODID))
			{
				String localisedString = StringHelper.fixCapitalisation(registryName.getPath());
				add(item.getDescriptionId(), localisedString);
			}
		}
	}

	private void addCreativeTabs()
	{
		add("tabs.cosmeretools.items", "Cosmere Tools");
	}
}
