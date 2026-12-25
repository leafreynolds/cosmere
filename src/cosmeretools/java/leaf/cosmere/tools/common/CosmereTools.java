/*
 * File updated ~ 24 - 6 - 2026 ~ Leaf
 */

package leaf.cosmere.tools.common;

import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.IModModule;
import leaf.cosmere.api.ISpiritwebSubmodule;
import leaf.cosmere.api.Version;
import leaf.cosmere.common.Cosmere;
import leaf.cosmere.tools.common.registries.ToolsCreativeTabs;
import leaf.cosmere.tools.common.registries.ToolsItems;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

import javax.annotation.Nullable;

@Mod(CosmereTools.MODID)
public class CosmereTools implements IModModule
{
	public static final String MODID = "cosmeretools";

	public static CosmereTools instance;

	public final Version versionNumber;

	public CosmereTools(IEventBus modBus, ModContainer modContainer)
	{
		Cosmere.addModule(instance = this);

		modBus.addListener(this::commonSetup);

		ToolsItems.ITEMS.register(modBus);
		ToolsCreativeTabs.CREATIVE_TABS.register(modBus);

		versionNumber = new Version(modContainer);
	}

	public static ResourceLocation rl(String path)
	{
		return ResourceLocation.fromNamespaceAndPath(CosmereTools.MODID, path);
	}

	private void commonSetup(FMLCommonSetupEvent event)
	{
		CosmereAPI.logger.info("Cosmere: Tools module Version {} initializing...", versionNumber);
	}

	@Override
	public Version getVersion()
	{
		return versionNumber;
	}

	@Override
	public String getName()
	{
		return "Cosmere: Tools";
	}

	//tools and armor have no powers to track on the spiritweb
	@Nullable
	@Override
	public ISpiritwebSubmodule makeSubmodule()
	{
		return null;
	}
}
