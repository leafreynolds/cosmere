
/*
 * File updated ~ 8 - 10 - 2024 ~ Leaf
 * File updated ~ 12 - 7- 2025 ~ Soar
 */

package leaf.cosmere.surgebinding;

import leaf.cosmere.api.helpers.RegistryHelper;
import leaf.cosmere.api.providers.IItemProvider;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.items.KnobweedSapItem;
import leaf.cosmere.surgebinding.common.items.NightbloodItem;
import leaf.cosmere.surgebinding.common.items.ShardbladeItem;
import leaf.cosmere.surgebinding.common.items.ShardplateCurioItem;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.model.generators.ItemModelBuilder;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.function.Supplier;

public class SurgebindingItemModelsGen extends ItemModelProvider
{

	public SurgebindingItemModelsGen(PackOutput generator, ExistingFileHelper existingFileHelper)
	{
		super(generator, Surgebinding.MODID, existingFileHelper);
	}

	@Override
	protected void registerModels()
	{
		for (IItemProvider itemRegistryObject : SurgebindingItems.ITEMS.getAllItems())
		{
			String path = itemRegistryObject.getRegistryName().getPath();
			Item item = itemRegistryObject.asItem();

			//blocks have their own model rules
			if (item instanceof BlockItem)
			{
				continue;
			}
			if (item instanceof DeferredSpawnEggItem)
			{
				getBuilder(item.toString()).parent(new ModelFile.UncheckedModelFile("item/template_spawn_egg"));
				continue;
			}
			//otherwise set specific textures based on these item types
			else if (item instanceof ShardbladeItem)
			{
				/*if (item instanceof HonorbladeItem honorbladeItem)
				{
					this.getBuilder(path)
							.parent(new ModelFile.UncheckedModelFile("cosmere:item/test_blade"));
				}*/

				continue;
			}
			else if (item instanceof NightbloodItem)
			{
				// hand-written model in resources/assets/surgebinding/models/item/nightblood.json
				continue;
			}
			else if (item instanceof ShardplateCurioItem)
			{
				complexItem(path, "shardplate_helmet", "shardplate_helmet_visor");
				continue;
			}
			else if (item instanceof KnobweedSapItem)
			{
				knobweedSap(path);
				continue;
			}


			//else normal item texture rules apply
			simpleItem(path, path);
		}

	}

	public String getPath(Supplier<? extends Item> itemSupplier)
	{
		ResourceLocation location = RegistryHelper.get(itemSupplier.get());
		return location.getPath();
	}

	public ItemModelBuilder simpleItem(String path, String texturePath)
	{
		return this.getBuilder(path)
				.parent(new ModelFile.UncheckedModelFile("item/generated"))
				.texture("layer0", modLoc("item/" + texturePath));
	}

	//fill vanilla bottle with sap
	private void knobweedSap(String path)
	{
		final ItemModelBuilder sap = sapInBottle(path, path);
		for (int rows = 1; rows < KnobweedSapItem.SAP_ROWS; rows++)
		{
			final String level = path + "_level_" + rows;
			sap.override()
					.predicate(KnobweedSapItem.FILL, rows)
					.model(sapInBottle(level, level))
					.end();
		}
	}

	private ItemModelBuilder sapInBottle(String path, String sapTexture)
	{
		return this.getBuilder(path)
				.parent(new ModelFile.UncheckedModelFile("item/generated"))
				.texture("layer0", modLoc("item/" + sapTexture))
				.texture("layer1", mcLoc("item/potion"));
	}

	public ItemModelBuilder complexItem(String path, String texturePath1, String texturePath2)
	{
		return this.getBuilder(path)
				.parent(new ModelFile.UncheckedModelFile("item/generated"))
				.texture("layer0", modLoc("item/" + texturePath1))
				.texture("layer1", modLoc("item/" + texturePath2));
	}
}
