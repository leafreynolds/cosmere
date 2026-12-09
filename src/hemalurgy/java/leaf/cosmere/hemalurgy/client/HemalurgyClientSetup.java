/*
 * File updated ~ 19 - 7 - 2023 ~ Leaf
 */

package leaf.cosmere.hemalurgy.client;

import leaf.cosmere.hemalurgy.client.render.HemalurgyLayerDefinitions;
import leaf.cosmere.hemalurgy.client.render.HemalurgyRenderers;
import leaf.cosmere.hemalurgy.client.render.model.KolossLargeModel;
import leaf.cosmere.hemalurgy.client.render.model.KolossMediumModel;
import leaf.cosmere.hemalurgy.client.render.model.KolossSmallModel;
import leaf.cosmere.hemalurgy.client.render.model.SpikeModel;
import leaf.cosmere.hemalurgy.common.Hemalurgy;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = Hemalurgy.MODID, value = Dist.CLIENT)
public class HemalurgyClientSetup
{
	@SubscribeEvent
	public static void registerLayers(final EntityRenderersEvent.RegisterLayerDefinitions evt)
	{
		evt.registerLayerDefinition(HemalurgyLayerDefinitions.SPIKE, SpikeModel::createLayer);
		evt.registerLayerDefinition(HemalurgyLayerDefinitions.KOLOSS_SMALL, KolossSmallModel::createBodyLayer);
		evt.registerLayerDefinition(HemalurgyLayerDefinitions.KOLOSS_MEDIUM, KolossMediumModel::createBodyLayer);
		evt.registerLayerDefinition(HemalurgyLayerDefinitions.KOLOSS_LARGE, KolossLargeModel::createBodyLayer);
	}

	@SubscribeEvent
	public static void init(final FMLClientSetupEvent event)
	{
		//queued since client setup runs mods in parallel
		event.enqueueWork(HemalurgyRenderers::register);
	}


}
