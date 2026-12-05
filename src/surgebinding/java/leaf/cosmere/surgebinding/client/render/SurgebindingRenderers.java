
/*
 * File updated ~ 14 - 1 - 2025 ~ Leaf
 * File updated ~ 12 - 7 - 2025 ~ Soar
 */

package leaf.cosmere.surgebinding.client.render;

import leaf.cosmere.surgebinding.client.render.renderer.ArmorRenderer;
import leaf.cosmere.surgebinding.client.render.renderer.BridgeRenderer;
import leaf.cosmere.surgebinding.client.render.renderer.ChullRenderer;
import leaf.cosmere.surgebinding.client.render.renderer.CrypticRenderer;
import leaf.cosmere.surgebinding.client.render.renderer.HonorsprenRenderer;
import leaf.cosmere.surgebinding.common.registries.SurgebindingEntityTypes;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.client.renderer.entity.EntityRenderers;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;

public class SurgebindingRenderers
{

	public static void register()
	{


		EntityRenderers.register(SurgebindingEntityTypes.CHULL.get(), ChullRenderer::new);
		EntityRenderers.register(SurgebindingEntityTypes.CRYPTIC.get(), CrypticRenderer::new);
		EntityRenderers.register(SurgebindingEntityTypes.HONORSPREN.get(), HonorsprenRenderer::new);
		EntityRenderers.register(SurgebindingEntityTypes.BRIDGE.get(), BridgeRenderer::new);

		CuriosRendererRegistry.register(SurgebindingItems.SHARDPLATE.asItem(), ArmorRenderer::new);
	}


}
