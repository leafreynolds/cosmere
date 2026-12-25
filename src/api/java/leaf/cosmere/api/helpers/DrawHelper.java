/*
 * File updated ~ 12 - 11 - 2023 ~ Leaf
 */

package leaf.cosmere.api.helpers;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import leaf.cosmere.api.CosmereAPI;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.BiFunction;
import java.util.function.Supplier;

public class DrawHelper
{

	//Draw our allomancy lines
	@Deprecated
	public static void drawLinesFromPoint(PoseStack poseStack, Vec3 originPoint, float range, Color color, List<Vec3> lineEndPositions, Vec3 highlightVector)
	{
		poseStack.pushPose();

		//move where the line is in the world. otherwise it is drawn around origin 0,0,0 I think?
		Vec3 view = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

		RenderSystem.disableDepthTest();
		RenderSystem.setShaderColor(1, 1, 1, 1);

		poseStack.translate(-view.x, -view.y, -view.z);

		//Tell the render system we're about to draw our lines
		//Use our line settings, special thanks to chisels and bits showing how that works.
		final MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
		final VertexConsumer bufferIn = bufferSource.getBuffer(CosmereAPIRenderTypes.LINE_OVERLAY.get());

		//For all found things, draw the line
		for (Vec3 endPos : lineEndPositions)
		{
			Color finalColor = color;

			if (highlightVector != null)
			{
				if (endPos.equals(highlightVector))
				{
					finalColor = Color.decode("#66b2ff");
				}
			}

			int alpha = (int) Math.max(0, Math.floor((1 - (originPoint.distanceTo(endPos) / range)) * finalColor.getAlpha()));  // distance dims the lines until out of range
			Matrix4f matrix = poseStack.last().pose();
			final PoseStack.Pose normal = poseStack.last();

			Vec3 norm = endPos.subtract(originPoint);
			norm = norm.normalize();

			// apparently, the shader for RENDERTYPE_LINES_SHADER uses the normal as the normal vector for the line now rather than the normal in a lighting sense...
			bufferIn.addVertex(matrix, (float) originPoint.x(), (float) originPoint.y(), (float) originPoint.z())
					.setColor(finalColor.getRed(), finalColor.getGreen(), finalColor.getBlue(), alpha)
					.setNormal(normal, (float) norm.x, (float) norm.y, (float) norm.z);

			bufferIn.addVertex(matrix, (float) endPos.x(), (float) endPos.y(), (float) endPos.z())
					.setColor(finalColor.getRed(), finalColor.getGreen(), finalColor.getBlue(), alpha)
					.setNormal(normal, (float) norm.x, (float) norm.y, (float) norm.z);
		}

		bufferSource.endBatch(CosmereAPIRenderTypes.LINE_OVERLAY.get());
		poseStack.popPose();
		RenderSystem.enableDepthTest();
	}

	public static void drawSquareAtPoint(PoseStack pStack, Color color, List<Vec3> squarePosList, Vec3 destinationVec)
	{
		pStack.pushPose();
		Vec3 view = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

		RenderSystem.disableDepthTest();
		RenderSystem.setShaderColor(1, 1, 1, 1);

		pStack.translate(-view.x, -view.y, -view.z);

		RenderSystem.setShader(GameRenderer::getPositionTexShader);

		// set up texture and buffer
		final ResourceLocation icon = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/particle/note.png");
		final RenderType RENDER_TYPE = CosmereAPIRenderTypes.SQUARE_TEX_OVERLAY(icon);
		final MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
		final VertexConsumer bufferIn = bufferSource.getBuffer(RENDER_TYPE);

		//aim the squares in the viewer's body frame so they don't roll on screen under changed gravity
		final Entity viewer = Minecraft.getInstance().getCameraEntity();
		final Quaternionf body = viewer == null
		                         ? new Quaternionf()
		                         : RotationHelper.bodyRotation(viewer, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
		final Quaternionf worldToBody = new Quaternionf(body).conjugate();

		final float size = 0.3F;
		for (Vec3 pos : squarePosList)
		{
			Vec3 directionalVec = pos.subtract(destinationVec).normalize();
			Vector3f localDir = worldToBody.transform(new Vector3f((float) directionalVec.x, (float) directionalVec.y, (float) directionalVec.z));

			Matrix4f matrix4f = pStack.last().pose();
			PoseStack.Pose normal = pStack.last();

			double pitch = Math.asin(-localDir.y);
			double yaw = Math.atan2(localDir.x, localDir.z);

			Quaternionf rotQuat = new Quaternionf(body);
			rotQuat.mul(Axis.YP.rotationDegrees((float) Math.toDegrees(yaw)));
			rotQuat.mul(Axis.XP.rotationDegrees((float) Math.toDegrees(pitch) + 90));

			float[] vertices = {
					-size, 0, -size,
					-size, 0, size,
					size, 0, size,
					size, 0, -size
			};

			float[] textureCoords = {
					1.0F, 0.0F,
					1.0F, 1.0F,
					0.0F, 1.0F,
					0.0F, 0.0F,
			};

			for (int i = 0; i < vertices.length; i += 3)
			{
				float vertexX = vertices[i];
				float vertexY = vertices[i + 1];
				float vertexZ = vertices[i + 2];

				Vector3f rotQuatVec = new Vector3f(vertexX, vertexY, vertexZ);
				rotQuatVec.rotate(rotQuat);

				float finalX = (float) (rotQuatVec.x() + pos.x());
				float finalY = (float) (rotQuatVec.y() + pos.y());
				float finalZ = (float) (rotQuatVec.z() + pos.z());

				int textureUCoord = (int) textureCoords[i / 3 * 2];
				int textureVCoord = (int) textureCoords[i / 3 * 2 + 1];

				squareTexVertex(bufferIn, matrix4f, normal, 1, finalX, finalY, finalZ, textureUCoord, textureVCoord, color);
			}
		}

		bufferSource.endBatch(RENDER_TYPE);
		pStack.popPose();
		RenderSystem.enableDepthTest();
	}

	//copied from DragonFireballRenderer.java
	private static void squareTexVertex(VertexConsumer vertexConsumer, Matrix4f matrix4f, PoseStack.Pose normal, int uv2, float pX, float pY, float pZ, int pU, int pV, Color color)
	{
		vertexConsumer.addVertex(matrix4f, pX, pY, pZ)
				.setUv((float) pU, (float) pV).setColor(color.getRed(), color.getGreen(), color.getBlue(), 127)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(uv2)
				.setNormal(normal, 0.0F, 1.0F, 0.0F);
	}

	@Deprecated
	public static void drawBlocksAtPoint(PoseStack poseStack, Color color, List<BlockPos> blockPosList, float range, Vec3 highlightVector, ArrayList<BlockPos> targetedClusterBlockList)
	{
		poseStack.pushPose();

		//move where the line is in the world. otherwise it is drawn around origin 0,0,0 I think?
		Vec3 view = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

		RenderSystem.disableDepthTest();
		RenderSystem.setShaderColor(1, 1, 1, 1);


		poseStack.translate(-view.x, -view.y, -view.z);

		//Tell the render system we're about to draw our lines
		//Use our line settings, special thanks to chisels and bits showing how that works.
		final VertexConsumer bufferIn = Minecraft.getInstance().renderBuffers().bufferSource().getBuffer(CosmereAPIRenderTypes.BLOCK_OVERLAY.get());

		Matrix4f matrix = poseStack.last().pose();
		//For all found things, draw the line
		for (BlockPos blockPos : blockPosList)
		{
			Color finalColor = color;
			if (highlightVector != null)
			{
				if (targetedClusterBlockList.contains(blockPos))
				{
					finalColor = Color.decode("#66b2ff");
				}
				else if (blockPos.getCenter().equals(highlightVector))
				{
					finalColor = Color.decode("#66b2ff");
				}
			}

			float alphaPercent = (float) Math.max(0f, (1.0f - (view.distanceTo(blockPos.getCenter()) / range)));

			renderColoredBlock(poseStack, bufferIn, finalColor, alphaPercent, blockPos);
		}

		//we are meant to end batches... but if I don't, then the boxes draw over other boxes.
		Minecraft.getInstance().renderBuffers().bufferSource().endBatch(CosmereAPIRenderTypes.BLOCK_OVERLAY.get());
		poseStack.popPose();
		RenderSystem.enableDepthTest();
	}


	protected static void renderColoredBlock(PoseStack poseStack, VertexConsumer builder, Color color, float alphaPercent, BlockPos pos)
	{
		renderBoxSolid(
				poseStack,
				builder,
				pos,
				color.getRed() / 255f,
				color.getGreen() / 255f,
				color.getBlue() / 255f,
				0.15f * alphaPercent);
	}

	protected static void renderBoxSolid(PoseStack poseStack, VertexConsumer builder, BlockPos pos, float r, float g, float b, float alpha)
	{
		double x = pos.getX() - 0.001;
		double y = pos.getY() - 0.001;
		double z = pos.getZ() - 0.001;
		double xEnd = pos.getX() + 1.0015;
		double yEnd = pos.getY() + 1.0015;
		double zEnd = pos.getZ() + 1.0015;

		renderBoxSolid(poseStack, builder, x, y, z, xEnd, yEnd, zEnd, r, g, b, alpha);
	}

	protected static void renderBoxSolid(PoseStack poseStack, VertexConsumer builder, double x, double y, double z, double xEnd, double yEnd, double zEnd, float red, float green, float blue, float alpha)
	{
		float startX = (float) x;
		float startY = (float) y;
		float startZ = (float) z;
		float endX = (float) xEnd;
		float endY = (float) yEnd;
		float endZ = (float) zEnd;

		Matrix4f matrix = poseStack.last().pose();
		final PoseStack.Pose normal = poseStack.last();

		//down
		builder.addVertex(matrix, startX, startY, startZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, endX, startY, startZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, endX, startY, endZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, startX, startY, endZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);

		//up
		builder.addVertex(matrix, startX, endY, startZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, startX, endY, endZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, endX, endY, endZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, endX, endY, startZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);

		//east
		builder.addVertex(matrix, startX, startY, startZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, startX, endY, startZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, endX, endY, startZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, endX, startY, startZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);

		//west
		builder.addVertex(matrix, startX, startY, endZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, endX, startY, endZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, endX, endY, endZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, startX, endY, endZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);

		//south
		builder.addVertex(matrix, endX, startY, startZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, endX, endY, startZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, endX, endY, endZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, endX, startY, endZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);

		//north
		builder.addVertex(matrix, startX, startY, startZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, startX, startY, endZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, startX, endY, endZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
		builder.addVertex(matrix, startX, endY, startZ).setColor(red, green, blue, alpha).setNormal(normal, 0, 1, 0);
	}

	//Special thanks to Chisels and Bits for showing how this works
	public enum CosmereAPIRenderTypes
	{
		@Deprecated
		LINE_OVERLAY(() -> Internal.LINE_OVERLAY),
		@Deprecated
		BLOCK_OVERLAY(() -> Internal.BLOCK_OVERLAY);

		private final Supplier<RenderType> typeSupplier;

		CosmereAPIRenderTypes(final Supplier<RenderType> typeSupplier)
		{
			this.typeSupplier = typeSupplier;
		}

		public RenderType get()
		{
			return typeSupplier.get();
		}

		public static RenderType SQUARE_TEX_OVERLAY(ResourceLocation icon)
		{
			return Internal.SQUARE_OVERLAY.apply(icon, true);
		}

		private static class Internal extends RenderType
		{
			private static final RenderType LINE_OVERLAY = RenderType.create(CosmereAPI.COSMERE_MODID + ":lines",
					DefaultVertexFormat.POSITION_COLOR_NORMAL,
					VertexFormat.Mode.LINES,
					256,
					false,
					false,
					CompositeState.builder()
							.setShaderState(RENDERTYPE_LINES_SHADER)
							.setLineState(new LineStateShard(OptionalDouble.of(2.5d)))
							.setLayeringState(VIEW_OFFSET_Z_LAYERING)
							.setTransparencyState(TRANSLUCENT_TRANSPARENCY)
							.setOutputState(TRANSLUCENT_TARGET)
							.setWriteMaskState(COLOR_WRITE)
							.setCullState(NO_CULL)
							.setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
							.createCompositeState(false));

			private static final RenderType BLOCK_OVERLAY = create(CosmereAPI.COSMERE_MODID + ":block_render",
					DefaultVertexFormat.POSITION_COLOR_NORMAL,
					VertexFormat.Mode.QUADS,
					25565,
					false,
					false,
					RenderType.CompositeState.builder()
							.setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
							.setTextureState(NO_TEXTURE)
							.setLayeringState(VIEW_OFFSET_Z_LAYERING) // view_offset_z_layering
							.setTransparencyState(TRANSLUCENT_TRANSPARENCY)
							.setOutputState(TRANSLUCENT_TARGET)
							.setWriteMaskState(COLOR_WRITE)
							.setCullState(NO_CULL)
							.setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
							.createCompositeState(false));

			private static final BiFunction<ResourceLocation, Boolean, RenderType> SQUARE_OVERLAY = Util.memoize((icon, createComposite) ->
			{
				return create(CosmereAPI.COSMERE_MODID + ":square_render",
						DefaultVertexFormat.POSITION_TEX,
						VertexFormat.Mode.QUADS,
						25565,
						false,
						false,
						RenderType.CompositeState.builder()
								.setShaderState(RenderStateShard.POSITION_TEX_SHADER)
								.setTextureState(new RenderStateShard.TextureStateShard(icon, false, false))
								.setLayeringState(VIEW_OFFSET_Z_LAYERING) // view_offset_z_layering
								.setTransparencyState(TRANSLUCENT_TRANSPARENCY)
								.setOutputState(TRANSLUCENT_TARGET)
								.setWriteMaskState(COLOR_WRITE)
								.setCullState(NO_CULL)
								.setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
								.createCompositeState(createComposite));
			});


			private Internal(String name, VertexFormat fmt, VertexFormat.Mode glMode, int size, boolean doCrumbling, boolean depthSorting, Runnable onEnable, Runnable onDisable)
			{
				super(name, fmt, glMode, size, doCrumbling, depthSorting, onEnable, onDisable);
				throw new IllegalStateException("This class must not be instantiated");
			}
		}
	}

}
