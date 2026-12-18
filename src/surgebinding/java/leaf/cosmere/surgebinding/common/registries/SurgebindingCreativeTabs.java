/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.registries;

import leaf.cosmere.api.EnumUtils;
import leaf.cosmere.api.Roshar;
import leaf.cosmere.api.providers.IItemProvider;
import leaf.cosmere.common.registration.impl.BlockRegistryObject;
import leaf.cosmere.common.registration.impl.CreativeTabDeferredRegister;
import leaf.cosmere.common.registration.impl.CreativeTabRegistryObject;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.blocks.GemBlock;
import leaf.cosmere.surgebinding.common.gems.GemCut;
import leaf.cosmere.surgebinding.common.gems.Sphere;
import leaf.cosmere.surgebinding.common.items.GemstoneItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

import java.util.ArrayList;
import java.util.List;

public class SurgebindingCreativeTabs
{
	public static final CreativeTabDeferredRegister CREATIVE_TABS = new CreativeTabDeferredRegister(Surgebinding.MODID, SurgebindingCreativeTabs::addToExistingTabs);


	public static final CreativeTabRegistryObject ITEMS =
			CREATIVE_TABS.registerMain(
					Component.translatable("tabs." + Surgebinding.MODID + ".items"),
					SurgebindingItems.HONORBLADES.get(Roshar.RadiantOrder.SKYBREAKER),
					builder ->
							builder.withSearchBar()//Allow our tabs to be searchable for convenience purposes
									.displayItems((displayParameters, output) ->
									{
										//gems have a tab of their own because there's so many of them
										for (IItemProvider item : SurgebindingItems.ITEMS.getAllItems())
										{
											if (!(item.asItem() instanceof GemstoneItem))
											{
												CreativeTabDeferredRegister.addToDisplay(output, item);
											}
										}
										CreativeTabDeferredRegister.addToDisplay(SurgebindingBlocks.BLOCKS, output);
										SurgebindingItems.SHARDPLATE.get().addFilled(output);
										SurgebindingItems.HEATRIAL.get().addFilled(output);
									})
			);

	private static final ResourceKey<CreativeModeTab> MAIN_TAB =
			ResourceKey.create(Registries.CREATIVE_MODE_TAB, Surgebinding.rl(Surgebinding.MODID));

	public static final CreativeTabRegistryObject GEMS =
			CREATIVE_TABS.register(
					"gems",
					Component.translatable("tabs." + Surgebinding.MODID + ".gems"),
					SurgebindingItems.cut(Roshar.GemSize.LARGE, Roshar.Gemstone.SAPPHIRE),
					builder ->
							builder.withSearchBar()
									.withTabsBefore(MAIN_TAB)
									.displayItems((displayParameters, output) ->
									{
										for (Roshar.Gemstone gem : EnumUtils.GEMSTONE_TYPES)
										{
											addGems(output, gem);
										}
									})
			);

	//a gem's line runs uncut, cut, spheres, then the same again full of light
	private static void addGems(CreativeModeTab.Output output, Roshar.Gemstone gem)
	{
		List<GemstoneItem> charged = new ArrayList<>();
		for (Roshar.GemSize size : SIZES)
		{
			GemstoneItem uncut = SurgebindingItems.uncut(size, gem).get();
			output.accept(uncut);
			charged.add(uncut);
		}
		for (Roshar.GemSize size : SIZES)
		{
			GemstoneItem cut = SurgebindingItems.cut(size, gem).get();
			output.accept(cut);
			charged.add(cut);
		}
		for (Sphere sphere : Sphere.values())
		{
			GemstoneItem item = SurgebindingItems.sphere(sphere, gem).get();
			output.accept(item);
			charged.add(item);
		}
		for (GemstoneItem item : charged)
		{
			item.addFilled(output);
		}
		//a perfect cut never goes dun
		ItemStack perfect = new ItemStack(SurgebindingItems.cut(Roshar.GemSize.LARGE, gem).get());
		perfect.set(SurgebindingDataComponents.GEM_CUT.get(), GemCut.PERFECT);
		output.accept(perfect);
	}

	private static final Roshar.GemSize[] SIZES = {Roshar.GemSize.SMALL, Roshar.GemSize.MEDIUM, Roshar.GemSize.LARGE};

	private static void addToExistingTabs(BuildCreativeModeTabContentsEvent event)
	{
		ResourceKey<CreativeModeTab> tabKey = event.getTabKey();
		if (tabKey == CreativeModeTabs.BUILDING_BLOCKS)
		{
			//CreativeTabDeferredRegister.addToDisplay(event, BlocksRegistry.METALWORKING_TABLE);
		}
		else if (tabKey == CreativeModeTabs.NATURAL_BLOCKS)
		{
			/*for (var ore : BlocksRegistry.METAL_ORE.values())
			{
				CreativeTabDeferredRegister.addToDisplay(event, ore);
			}
			for (var ore : BlocksRegistry.METAL_ORE_DEEPSLATE.values())
			{
				CreativeTabDeferredRegister.addToDisplay(event, ore);
			}*/
		}
		else if (tabKey == CreativeModeTabs.COLORED_BLOCKS)
		{
			Roshar.Gemstone[] gemstonesTypes = {Roshar.Gemstone.SAPPHIRE, Roshar.Gemstone.SMOKESTONE, Roshar.Gemstone.RUBY, Roshar.Gemstone.DIAMOND, Roshar.Gemstone.GARNET, Roshar.Gemstone.ZIRCON, Roshar.Gemstone.TOPAZ, Roshar.Gemstone.HELIODOR, Roshar.Gemstone.AMETHYST};
			for (var gemstone : gemstonesTypes)
			{
				BlockRegistryObject<GemBlock, BlockItem> item = SurgebindingBlocks.GEM_BLOCKS.get(gemstone);
				CreativeTabDeferredRegister.addToDisplay(event, item);
			}
			CreativeTabDeferredRegister.addToDisplay(event, Items.EMERALD_BLOCK);
		}
		else if (tabKey == CreativeModeTabs.FUNCTIONAL_BLOCKS)
		{

		}
		else if (tabKey == CreativeModeTabs.REDSTONE_BLOCKS)
		{

		}
		else if (tabKey == CreativeModeTabs.TOOLS_AND_UTILITIES)
		{

		}
		else if (tabKey == CreativeModeTabs.COMBAT)
		{
			for (var gemstone : EnumUtils.RADIANT_ORDERS)
			{
				CreativeTabDeferredRegister.addToDisplay(event, SurgebindingItems.HONORBLADES.get(gemstone));
			}
			CreativeTabDeferredRegister.addToDisplay(event, SurgebindingItems.SHARDPLATE.get(), SurgebindingItems.NIGHTBLOOD.get(), SurgebindingItems.SHARDBLADE.get());
		}
		else if (tabKey == CreativeModeTabs.FOOD_AND_DRINKS)
		{
			//ItemsRegistry.SOME_FOOD.get().addItems(event);
		}
		else if (tabKey == CreativeModeTabs.SPAWN_EGGS)
		{
			CreativeTabDeferredRegister.addToDisplay(
					event,
					SurgebindingItems.CHULL_EGG,
					SurgebindingItems.CRYPTIC_EGG);
		}
		else if (tabKey == CreativeModeTabs.INGREDIENTS)
		{
			for (var gemstone : EnumUtils.GEMSTONE_TYPES)
			{
				for (Roshar.GemSize size : SIZES)
				{
					CreativeTabDeferredRegister.addToDisplay(event, SurgebindingItems.uncut(size, gemstone));
				}
				for (Sphere sphere : Sphere.values())
				{
					CreativeTabDeferredRegister.addToDisplay(event, SurgebindingItems.sphere(sphere, gemstone));
				}
			}
		}
	}

}
