package leaf.cosmere.surgebinding.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import leaf.cosmere.surgebinding.client.HighstormClientEffects;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4fStack;

//sideways storm rain
public final class StormRainRenderer
{
	private static final ResourceLocation RAIN =
			ResourceLocation.withDefaultNamespace("textures/environment/rain.png");
	//streak tops lean east
	private static final float SLANT = 0.9f;
	private static final float SCROLL = 4.5f;

	private StormRainRenderer()
	{
	}

	public static void render(RenderLevelStageEvent event, Minecraft mc)
	{
		final float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
		final float rain = HighstormClientEffects.rain(pt);
		final ClientLevel level = mc.level;
		if (rain < 0.01f || level == null)
		{
			return;
		}
		final Vec3 cam = event.getCamera().getPosition();
		final int radius = mc.options.graphicsMode().get() == GraphicsStatus.FAST ? 5 : 9;
		final int cx = Mth.floor(cam.x);
		final int cy = Mth.floor(cam.y);
		final int cz = Mth.floor(cam.z);
		final float time = level.getGameTime() + pt;
		final float gust = 0.5f + 0.5f * (float) Math.sin(time * 0.045) * (float) Math.sin(time * 0.017 + 1.3);
		final float amount = Math.min(1f, rain * (0.8f + 0.4f * gust));
		//riddens rain falls straight down
		final float slant = SLANT * (0.8f + 0.6f * gust) * HighstormClientEffects.gale(pt);
		final float sky = Mth.clamp((level.getSkyDarken(pt) - 0.2f) / 0.8f, 0f, 1f);
		final float shade = (0.35f + 0.5f * sky) * (1 - 0.3f * HighstormClientEffects.darkness(pt));
		final boolean sheltered = !HighstormClientEffects.exposed();
		//streaks lean from where they land
		final int here = level.getHeight(Heightmap.Types.MOTION_BLOCKING, cx, cz);
		final int lean = Math.round(slant * Math.max(0, cy - here));

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(Minecraft.useShaderTransparency());
		RenderSystem.disableCull();
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, RAIN);
		final Matrix4fStack stack = RenderSystem.getModelViewStack();
		stack.pushMatrix();
		stack.set(event.getModelViewMatrix());
		RenderSystem.applyModelViewMatrix();

		final BufferBuilder buffer = Tesselator.getInstance()
				.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		for (int dz = -radius; dz <= radius; dz++)
		{
			for (int dx = -radius; dx <= radius; dx++)
			{
				final int near = dx * dx + dz * dz;
				if (near > radius * radius || (sheltered && near <= 4))
				{
					continue;
				}
				final int x = cx - lean + dx;
				final int z = cz + dz;
				final int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
				if (sheltered && ground > cy + 1)
				{
					continue;
				}
				final int y0 = Math.max(ground, cy - radius);
				final int y1 = Math.max(ground, cy + radius);
				if (y0 >= y1)
				{
					continue;
				}
				column(buffer, x, z, ground, y0, y1, cam, time, amount, shade, radius, slant, 0);
				column(buffer, x, z, ground, y0, y1, cam, time * 1.3f, amount * 0.7f, shade, radius, slant * 1.15f, 0.25);
			}
		}
		final MeshData mesh = buffer.build();
		if (mesh != null)
		{
			BufferUploader.drawWithShader(mesh);
		}

		stack.popMatrix();
		RenderSystem.applyModelViewMatrix();
		RenderSystem.enableCull();
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
	}

	private static void column(BufferBuilder buffer, int x, int z, int ground, int y0, int y1, Vec3 cam,
	                           float time, float amount, float shade, int radius, float slant, double offset)
	{
		final double ox = x + 0.5 + offset - cam.x;
		final double oz = z + 0.5 - offset - cam.z;
		final double atEye = ox + slant * (cam.y - ground);
		final double len = Math.sqrt(atEye * atEye + oz * oz);
		final double ex = len < 0.01 ? 0.5 : -oz / len * 0.5;
		final double ez = len < 0.01 ? 0 : ox / len * 0.5;
		final float d = (float) (len / radius);
		final float alpha = amount * (1 - d * d) * 0.85f;
		if (alpha <= 0.01f)
		{
			return;
		}
		final int hash = x * 3121 + x * x * 45238971 + z * z * 418711 + z * 13761;
		final float scroll = -((hash & 31) + time) / 32f * SCROLL;
		final double rise = (y1 - y0) * slant;
		final double bx = ox + slant * (y0 - ground);
		final float by0 = (float) (y0 - cam.y);
		final float by1 = (float) (y1 - cam.y);
		final float v0 = y0 * 0.25f + scroll;
		final float v1 = y1 * 0.25f + scroll;
		final int colour = ((int) (alpha * 255) << 24)
				| ((int) (shade * 255) << 16)
				| ((int) (shade * 255) << 8)
				| (int) (Math.min(1f, shade * 1.1f) * 255);

		//v runs top down so drops fall
		buffer.addVertex((float) (bx - ex), by0, (float) (oz - ez)).setUv(0, v1).setColor(colour);
		buffer.addVertex((float) (bx + ex), by0, (float) (oz + ez)).setUv(1, v1).setColor(colour);
		buffer.addVertex((float) (bx + ex + rise), by1, (float) (oz + ez)).setUv(1, v0).setColor(colour);
		buffer.addVertex((float) (bx - ex + rise), by1, (float) (oz - ez)).setUv(0, v0).setColor(colour);
	}
}
