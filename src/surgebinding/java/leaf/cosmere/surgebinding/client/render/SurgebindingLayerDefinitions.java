/*
 * File updated ~ 6 - 2 - 2025 ~ Leaf
 */

package leaf.cosmere.surgebinding.client.render;

import leaf.cosmere.surgebinding.client.render.model.*;
import leaf.cosmere.surgebinding.common.Surgebinding;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public class SurgebindingLayerDefinitions
{
	public static final ModelLayerLocation SHARDPLATE = new ModelLayerLocation(Surgebinding.rl("shardplate_base"), "shardplate");
	public static final ModelLayerLocation CHULL = new ModelLayerLocation(Surgebinding.rl("chull"), "chull");
	public static final ModelLayerLocation BRIDGE = new ModelLayerLocation(Surgebinding.rl("bridge"), "main");

	// TODO This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation CRYPTIC = new ModelLayerLocation(Surgebinding.rl("cryptic"), "cryptic");
	public static final ModelLayerLocation HONORSPREN = new ModelLayerLocation(Surgebinding.rl("honorspren"), "honorspren");
	public static final ModelLayerLocation SHARDBLADE = new ModelLayerLocation(Surgebinding.rl("shardblade"), "shardblade");

	public static void register(EntityRenderersEvent.RegisterLayerDefinitions evt)
	{
		//shardplate
		evt.registerLayerDefinition(SurgebindingLayerDefinitions.SHARDPLATE, DynamicShardplateModel::createBodyLayer);
		evt.registerLayerDefinition(SurgebindingLayerDefinitions.CHULL, ChullModel::createBodyLayer);
		evt.registerLayerDefinition(SurgebindingLayerDefinitions.BRIDGE, BridgeModel::createBodyLayer);
		evt.registerLayerDefinition(SurgebindingLayerDefinitions.CRYPTIC, CrypticModel::createBodyLayer);
		evt.registerLayerDefinition(SurgebindingLayerDefinitions.HONORSPREN, HonorsprenModel::createBodyLayer);

		evt.registerLayerDefinition(SurgebindingLayerDefinitions.SHARDBLADE, ShardbladeModel::createLayerDefinition);
	}
}
