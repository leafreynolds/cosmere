/*
 * File updated ~ 20 - 11 - 2024 ~ Leaf
 */

package leaf.cosmere.allomancy.client.eventHandlers;

import leaf.cosmere.allomancy.client.gui.CoinPouchContainerScreen;
import leaf.cosmere.allomancy.client.mists.MistRenderer;
import leaf.cosmere.allomancy.client.render.AllomancyLayerDefinitions;
import leaf.cosmere.allomancy.client.render.AllomancyRenderers;
import leaf.cosmere.allomancy.client.render.IronSteelRenderer;
import leaf.cosmere.allomancy.client.render.model.MistcloakModel;
import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.coinpouch.CoinPouchContainerMenu;
import leaf.cosmere.allomancy.common.items.MetalVialItem;
import leaf.cosmere.allomancy.common.registries.AllomancyItems;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import leaf.cosmere.allomancy.common.registries.AllomancyEntityTypes;
import leaf.cosmere.allomancy.common.registries.AllomancyMenuTypes;
import leaf.cosmere.api.CosmereAPI;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

@EventBusSubscriber(modid = Allomancy.MODID, value = Dist.CLIENT)
public class AllomancyModClientEvents
{

	@SubscribeEvent
	public static void init(final FMLClientSetupEvent event)
	{
		//queued since client setup runs mods in parallel
		event.enqueueWork(AllomancyRenderers::register);
		event.enqueueWork(() -> ItemProperties.register(
				AllomancyItems.METAL_VIAL.get(),
				MetalVialItem.FILL,
				(stack, level, entity, seed) -> MetalVialItem.fillSteps(stack)));
		CosmereAPI.logger.info("Allomancy client setup complete!");
	}

	//tint 0 is the glass, tint n is the nth step of shavings from the bottom
	@SubscribeEvent
	public static void registerItemColors(RegisterColorHandlersEvent.Item event)
	{
		event.register(
				(stack, tintIndex) -> MetalVialItem.stepColour(stack, tintIndex - 1),
				AllomancyItems.METAL_VIAL.get());
	}

	@SubscribeEvent
	public static void registerMenuScreens(RegisterMenuScreensEvent event)
	{
		event.register((MenuType<CoinPouchContainerMenu>) AllomancyMenuTypes.COIN_POUCH.get(), CoinPouchContainerScreen::new);
		CosmereAPI.logger.info("Allomancy registered menutypes!");
	}

	@SubscribeEvent
	public static void RegisterRenderers(EntityRenderersEvent.RegisterRenderers event)
	{
		event.registerEntityRenderer(AllomancyEntityTypes.COIN_PROJECTILE.get(), ThrownItemRenderer::new);
	}

	@SubscribeEvent
	public static void registerLayers(final EntityRenderersEvent.RegisterLayerDefinitions evt)
	{
		//shardplate
		evt.registerLayerDefinition(AllomancyLayerDefinitions.MISTCLOAK, MistcloakModel::createBodyLayer);
	}

	//mist and iron/steel shaders
	@SubscribeEvent
	public static void registerShaders(RegisterShadersEvent event)
	{
		MistRenderer.registerShaders(event);
		IronSteelRenderer.registerShaders(event);
	}

	/* todo - re setup power icon registration
	//special thank you to the chisels and bits team who have an example of how to register other sprites
	@SubscribeEvent
	public static void registerIconTextures(TextureStitchEvent.Pre event)
	{
		final TextureAtlas map = event.getAtlas();
		if (!map.location().equals(InventoryMenu.BLOCK_ATLAS))
		{
			return;
		}

		event.addSprite(Allomancy.rl("icon/allomancy"));

		for (final Metals.MetalType metalType : EnumUtils.METAL_TYPES)
		{
			if (!metalType.hasAssociatedManifestation())
			{
				continue;
			}

			String metalToLower = metalType.toString().toLowerCase(Locale.ROOT);
			event.addSprite(Allomancy.rl("icon/allomancy/" + metalToLower));
		}
	}*/
}
