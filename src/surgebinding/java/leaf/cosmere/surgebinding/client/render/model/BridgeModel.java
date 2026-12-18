package leaf.cosmere.surgebinding.client.render.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import leaf.cosmere.surgebinding.common.entity.bridge.BridgeEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

public class BridgeModel extends EntityModel<BridgeEntity>
{
	//all in pixels, the deck runs along z
	private static final int HALF_LENGTH = 112;
	private static final int HALF_DECK = 21;
	private static final int PLANKS = 28;
	private static final int PLANK_PITCH = 8;
	private static final int BEAM_PIECE = 56;
	private static final float[] STRINGERS_X = {-12f, -1.5f, 9f};
	private static final int[] BAR_Z = {-88, -52, -16, 16, 52, 88};
	private static final int BAR_LENGTH = 18;

	private final ModelPart root;

	public BridgeModel(ModelPart root)
	{
		this.root = root;
	}

	public static LayerDefinition createBodyLayer()
	{
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		//cross planks in three looks
		CubeListBuilder planks = CubeListBuilder.create();
		for (int i = 0; i < PLANKS; i++)
		{
			int z = -HALF_LENGTH + i * PLANK_PITCH;
			planks.texOffs(0, ((i * 5 + i / 3) % 3) * 11)
					.addBox(-HALF_DECK, -8, z + 0.5f, HALF_DECK * 2, 3, PLANK_PITCH - 1);
		}
		root.addOrReplaceChild("planks", planks, PartPose.ZERO);

		//side beams a pixel proud
		CubeListBuilder beams = CubeListBuilder.create();
		CubeListBuilder stringers = CubeListBuilder.create();
		for (int z = -HALF_LENGTH; z < HALF_LENGTH; z += BEAM_PIECE)
		{
			beams.texOffs(0, 33).addBox(-HALF_DECK - 3, -9, z, 3, 9, BEAM_PIECE);
			beams.texOffs(0, 33).addBox(HALF_DECK, -9, z, 3, 9, BEAM_PIECE, true);
			for (float x : STRINGERS_X)
			{
				stringers.texOffs(120, 33).addBox(x, -5, z, 3, 5, BEAM_PIECE);
			}
		}
		root.addOrReplaceChild("beams", beams, PartPose.ZERO);
		root.addOrReplaceChild("stringers", stringers, PartPose.ZERO);

		//carrying bars out both sides
		CubeListBuilder bars = CubeListBuilder.create();
		for (int z : BAR_Z)
		{
			bars.texOffs(100, 0).addBox(HALF_DECK + 3, -4, z - 1, BAR_LENGTH, 2, 2);
			bars.texOffs(100, 0).addBox(-HALF_DECK - 3 - BAR_LENGTH, -4, z - 1, BAR_LENGTH, 2, 2, true);
		}
		root.addOrReplaceChild("bars", bars, PartPose.ZERO);

		return LayerDefinition.create(mesh, 256, 128);
	}

	@Override
	public void setupAnim(BridgeEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
	                      float netHeadYaw, float headPitch)
	{
	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color)
	{
		root.render(poseStack, buffer, packedLight, packedOverlay, color);
	}
}
