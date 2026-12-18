package leaf.cosmere.surgebinding.client.render;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.surgebinding.client.HighstormClientEffects;
import leaf.cosmere.surgebinding.common.Surgebinding;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4fStack;

import javax.annotation.Nullable;

//spray and grit tearing past the player
@EventBusSubscriber(modid = Surgebinding.MODID, value = Dist.CLIENT)
public final class StormSheetRenderer
{
	//cards are anchored in the world, not the camera
	private static final double BOX = 56;
	private static final double BAND = 24;
	private static final double FAR_FADE = 18;
	private static final double NEAR_FADE = 4;
	private static final int CARDS = 64;
	private static final float ALPHA = 0.55f;

	private record Card(double x, double z, double y, double width, double height, double speed, int seed)
	{
	}

	private static final Card[] DECK = makeDeck();

	@Nullable
	private static ShaderInstance shader;

	private StormSheetRenderer()
	{
	}

	private static Card[] makeDeck()
	{
		final RandomSource random = RandomSource.create(0x5EE7L);
		final Card[] deck = new Card[CARDS];
		for (int i = 0; i < CARDS; i++)
		{
			deck[i] = new Card(
					random.nextDouble() * BOX,
					random.nextDouble() * BOX,
					random.nextDouble() * BAND,
					8 + random.nextDouble() * 12,
					3 + random.nextDouble() * 5,
					1.1 + random.nextDouble() * 0.9,
					i);
		}
		return deck;
	}

	@SubscribeEvent
	public static void registerShaders(RegisterShadersEvent event)
	{
		shader = null;
		try
		{
			event.registerShader(new ShaderInstance(event.getResourceProvider(),
					Surgebinding.rl("storm_sheet"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> shader = s);
		}
		catch (Exception e)
		{
			CosmereAPI.logger.error("Storm sheet shader failed to load, skipping the sheets", e);
		}
	}

	public static void render(RenderLevelStageEvent event, Minecraft mc)
	{
		final ShaderInstance sheet = shader;
		final TextureTarget depth = StormHazeRenderer.copiedDepth();
		final float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
		final float strength = HighstormClientEffects.rain(pt) * HighstormClientEffects.openness(pt);
		if (sheet == null || depth == null || mc.level == null || strength <= 0.01f || ShaderPackCheck.active())
		{
			return;
		}
		final int count = mc.options.graphicsMode().get() == GraphicsStatus.FAST ? CARDS / 2 : CARDS;
		final Vec3 cam = event.getCamera().getPosition();
		final double time = mc.level.getGameTime() + pt;
		final float day = Mth.clamp((mc.level.getSkyDarken(pt) - 0.2f) / 0.8f, 0f, 1f);
		final float light = (0.6f + 0.4f * day) + HighstormClientEffects.flash(pt) * 0.6f;
		final float red = 0.42f * light;
		final float green = 0.44f * light;
		final float blue = 0.5f * light;

		final BufferBuilder buffer = Tesselator.getInstance()
				.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		for (int i = 0; i < count; i++)
		{
			final Card card = DECK[i];
			final double dx = wrap(card.x() - time * card.speed() - cam.x);
			final double dz = wrap(card.z() - cam.z);
			final double dy = Mth.positiveModulo(card.y() - cam.y + BAND * 0.5, BAND) - BAND * 0.5;
			final double dist = Math.sqrt(dx * dx + dz * dz);
			final float alpha = ALPHA * strength
					* (1 - smooth(FAR_FADE, BOX * 0.5, dist))
					* smooth(NEAR_FADE * 0.4, NEAR_FADE, dist)
					//no popping at band edges
					* (1 - smooth(BAND * 0.3, BAND * 0.5, Math.abs(dy + card.height() * 0.5)));
			if (alpha <= 0.005f)
			{
				continue;
			}
			final double len = Math.max(dist, 0.001);
			final double rx = -dz / len * card.width() * 0.5;
			final double rz = dx / len * card.width() * 0.5;
			final float x0 = (float) (dx - rx);
			final float z0 = (float) (dz - rz);
			final float x1 = (float) (dx + rx);
			final float z1 = (float) (dz + rz);
			final float y0 = (float) dy;
			final float y1 = (float) (dy + card.height());
			final int colour = argb(alpha, red, green, blue);
			final float seed = card.seed();
			buffer.addVertex(x0, y0, z0).setUv(0, seed).setColor(colour);
			buffer.addVertex(x1, y0, z1).setUv(1, seed).setColor(colour);
			buffer.addVertex(x1, y1, z1).setUv(1, seed + 0.999f).setColor(colour);
			buffer.addVertex(x0, y1, z0).setUv(0, seed + 0.999f).setColor(colour);
		}
		final MeshData mesh = buffer.build();
		if (mesh == null)
		{
			return;
		}

		sheet.setSampler("DepthSampler", depth.getDepthTextureId());
		sheet.safeGetUniform("ScreenSize").set((float) depth.width, (float) depth.height);
		sheet.safeGetUniform("Near").set(0.05f);
		sheet.safeGetUniform("Far").set(mc.gameRenderer.getDepthFar());
		sheet.safeGetUniform("Time").set((float) (mc.level.getGameTime() % 24000L) + pt);

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.disableCull();
		RenderSystem.setShader(() -> sheet);
		final Matrix4fStack stack = RenderSystem.getModelViewStack();
		stack.pushMatrix();
		stack.set(event.getModelViewMatrix());
		RenderSystem.applyModelViewMatrix();
		BufferUploader.drawWithShader(mesh);
		stack.popMatrix();
		RenderSystem.applyModelViewMatrix();
		RenderSystem.enableCull();
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
	}

	private static double wrap(double offset)
	{
		return Mth.positiveModulo(offset + BOX * 0.5, BOX) - BOX * 0.5;
	}

	private static float smooth(double edge0, double edge1, double x)
	{
		final double s = Mth.clamp((x - edge0) / (edge1 - edge0), 0, 1);
		return (float) (s * s * (3 - 2 * s));
	}

	private static int argb(float a, float r, float g, float b)
	{
		return ((int) (Mth.clamp(a, 0f, 1f) * 255) << 24)
				| ((int) (Mth.clamp(r, 0f, 1f) * 255) << 16)
				| ((int) (Mth.clamp(g, 0f, 1f) * 255) << 8)
				| (int) (Mth.clamp(b, 0f, 1f) * 255);
	}
}
