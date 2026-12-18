package leaf.cosmere.surgebinding.client.render;

import org.joml.Matrix4f;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.blaze3d.platform.GlStateManager;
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
import leaf.cosmere.surgebinding.common.capabilities.world.IRoshar;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.joml.Matrix4fStack;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.stream.IntStream;

//layered cloud sheets along the front
@EventBusSubscriber(modid = Surgebinding.MODID, value = Dist.CLIENT)
public final class StormwallRenderer
{
	public static final double REACH = StormHazeRenderer.SKY_FAR;
	private static final double HALF_WIDTH = REACH;
	//fades out with the haze
	public static final double FADE_FROM = 0.7;
	private static final double SEGMENT = 128;
	private static final double FINE_REACH = 4096;
	private static final double FAR_SEGMENT = 512;
	private static final int FACE_ROWS = 24;
	private static final int CURL_ROWS = 8;
	private static final int ROWS = FACE_ROWS + CURL_ROWS;
	private static final int BASE_BELOW_SEA = 32;
	private static final double BEHIND_FADE = 320;
	//thins out close up, more under cover
	private static final double NEAR_FADE = 64;
	private static final double SHELTERED_FADE = 160;
	private static final double BILLOW = 70;
	private static final int BANDS = 5;
	private static final double BAND_DEPTH = 24;
	private static final double CURL_RADIUS = 75;
	private static final double CURL_SWEEP = Math.PI * 1.3;
	private static final double CURL_LEAD = 0.4;
	//ragged texture edge only at the lip tip
	private static final float LIP_V = 0.35f;
	private static final double BREATHE = 6;

	private static final ResourceLocation BODY =
			Surgebinding.rl("textures/environment/stormwall_body.png");

	private record Layer(
			double behind,
			double lean,
			double height,
			double tile,
			float alpha,
			float shade,
			double drift,
			int seed)
	{
	}

	//rain curtains read as lines so the haze does the base
	private static final Layer[] LAYERS = {
			new Layer(0, 260, 1.0, 320, 0.9f, 0.62f, 0.8, 0),
			new Layer(80, 200, 0.96, 384, 0.85f, 0.5f, -0.6, 2),
			new Layer(170, 150, 0.9, 288, 0.8f, 0.42f, 0.4, 3),
			new Layer(280, 110, 0.85, 448, 0.75f, 0.36f, -0.3, 5),
	};

	private static final int COLUMNS = (int) Math.ceil((2 * FINE_REACH + 2 * FAR_SEGMENT) / SEGMENT) + 2
			+ 2 * ((int) Math.ceil((HALF_WIDTH - FINE_REACH) / FAR_SEGMENT) + 3);

	private static final double[] COLUMN_Z = new double[COLUMNS];
	private static int columnCount;
	private static final int POINTS = COLUMNS * (ROWS + 1);
	private static final float[] PX = new float[POINTS];
	private static final float[] PY = new float[POINTS];
	private static final float[] PZ = new float[POINTS];
	private static final float[] PU = new float[POINTS];
	private static final float[] PV = new float[POINTS];
	private static final int[] PC = new int[POINTS];
	private static final Integer[] ORDER = new Integer[LAYERS.length];
	//row 0 is the skirt
	private static final double[] ROW_HEIGHT = IntStream.rangeClosed(0, FACE_ROWS)
			.mapToDouble(r -> Math.max(0, r - 1) / (double) (FACE_ROWS - 1))
			.toArray();
	private static final double[] LEAN_CURVE = Arrays.stream(ROW_HEIGHT)
			.map(f -> Math.pow(f, 1.6))
			.toArray();

	//null falls back to the plain texture
	@Nullable
	private static ShaderInstance shader;

	private StormwallRenderer()
	{
	}

	@SubscribeEvent
	public static void registerShaders(RegisterShadersEvent event)
	{
		shader = null;
		try
		{
			event.registerShader(new ShaderInstance(event.getResourceProvider(),
					Surgebinding.rl("stormwall"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> shader = s);
		}
		catch (Exception e)
		{
			CosmereAPI.logger.error("Stormwall shader failed to load, using the plain texture", e);
		}
	}

	private static int layerCount(Minecraft mc)
	{
		if (mc.options.getCloudsType() == CloudStatus.OFF)
		{
			return 0;
		}
		final GraphicsStatus graphics = mc.options.graphicsMode().get();
		return switch (graphics)
		{
			case FAST -> 2;
			case FANCY -> 3;
			case FABULOUS -> LAYERS.length;
		};
	}

	public static void render(RenderLevelStageEvent event, Minecraft mc, IRoshar roshar)
	{
		final int count = layerCount(mc);
		final ClientLevel level = mc.level;
		final HighstormSchedule schedule = roshar.schedule();
		if (count == 0 || level == null || schedule == null)
		{
			return;
		}
		final float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
		final double t = HighstormClientEffects.renderDay(level, roshar, pt);
		final double wallX = schedule.wallX(t);
		final Vec3 cam = event.getCamera().getPosition();
		final double toWall = wallX - cam.x;
		if (Double.isNaN(wallX) || toWall > REACH || toWall < -BEHIND_FADE)
		{
			return;
		}

		final float behind = toWall >= 0 ? 1f : (float) (1 + toWall / BEHIND_FADE);
		final float strength = HighstormClientEffects.visualStrength(wallX, cam.z, schedule.lapAt(t));
		final float fade = behind * (0.35f + 0.65f * Math.min(1f, strength));
		final float sky = Mth.clamp((level.getSkyDarken(pt) - 0.2f) / 0.8f, 0f, 1f);
		final float light = 0.12f + 0.88f * sky;
		final float flash = HighstormClientEffects.flash(pt);
		final float[] fogColor = RenderSystem.getShaderFogColor();
		final ShaderInstance wall = ShaderPackCheck.active() ? null : shader;
		final TextureTarget sceneDepth = StormHazeRenderer.copiedDepth();
		//shader depth test lets the wall sit past the far plane
		final boolean trueDistance = wall != null && sceneDepth != null;
		//stops far points curving in front of land
		final double sphere = trueDistance
		                      ? Double.MAX_VALUE
		                      : Math.clamp(
									  RenderSystem.getShaderFogStart(),
				                      64,
				                      mc.gameRenderer.getDepthFar() * 0.5
		                      );
		//storm passes under urithiru
		final int top = HighstormClientEffects.topY();
		final float overTop = 1 - smooth(top - 80, top + 20, cam.y);
		if (overTop <= 0)
		{
			return;
		}
		final int base = level.getSeaLevel() - BASE_BELOW_SEA;
		final double terrainEdge = mc.options.getEffectiveRenderDistance() * 16.0;
		final double time = level.getGameTime() + pt;
		final double nearFade = HighstormClientEffects.exposed() ? NEAR_FADE : SHELTERED_FADE;

		layColumns(cam.z);

		for (int i = 0; i < count; i++)
		{
			ORDER[i] = i;
		}
		Arrays.sort(ORDER, 0, count, (a, b) -> Double.compare(
				Math.abs(layerX(LAYERS[b], wallX) - cam.x),
				Math.abs(layerX(LAYERS[a], wallX) - cam.x)));

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.disableCull();
		final Matrix4f oldProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
		final VertexSorting oldSorting = RenderSystem.getVertexSorting();
		if (wall != null)
		{
			RenderSystem.setShader(() -> wall);
			wall.safeGetUniform("Time").set((float) (level.getGameTime() % 24000L) + pt);
			wall.safeGetUniform("Detail").set(
					mc.options.graphicsMode().get() == GraphicsStatus.FAST ? 0f : 1f);
			wall.safeGetUniform("DepthTest").set(trueDistance ? 1f : 0f);
		}
		if (trueDistance)
		{
			//bobbing
			final float near = GameRenderer.PROJECTION_Z_NEAR;
			final float far = mc.gameRenderer.getDepthFar();
			final float wallFar = (float) (REACH * 1.5);
			//remap in clip space to keep the bob
			final float a = (far + near) / (near - far);
			final float b = 2 * far * near / (near - far);
			final float wa = (wallFar + near) / (near - wallFar);
			final float wb = 2 * wallFar * near / (near - wallFar);
			final Matrix4f remap = new Matrix4f().m22(wb / b).m32(a * wb / b - wa);
			final Matrix4f projection = remap.mul(event.getProjectionMatrix());
			RenderSystem.setProjectionMatrix(projection, oldSorting);
			RenderSystem.disableDepthTest();
			wall.setSampler("SceneDepth", sceneDepth.getDepthTextureId());
			wall.safeGetUniform("ScreenSize").set((float) mc.getMainRenderTarget().width,
					(float) mc.getMainRenderTarget().height);
			wall.safeGetUniform("SceneRange").set(near, far);
			wall.safeGetUniform("WallRange").set(near, wallFar);
			wall.safeGetUniform("FogRange").set(RenderSystem.getShaderFogStart(), RenderSystem.getShaderFogEnd());
		}
		else
		{
			RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		}
		final Matrix4fStack stack = RenderSystem.getModelViewStack();
		stack.pushMatrix();
		stack.set(event.getModelViewMatrix());
		RenderSystem.applyModelViewMatrix();

		for (int i = 0; i < count; i++)
		{
			final Layer layer = LAYERS[ORDER[i]];
			RenderSystem.setShaderTexture(0, BODY);
			//skirt reads the solid bottom row, not the wrapped top
			mc.getTextureManager().getTexture(BODY).bind();
			GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
			final BufferBuilder buffer = Tesselator.getInstance()
					.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
			buildLayer(buffer, layer, wallX, cam, base, terrainEdge, nearFade, top, time,
					fade * overTop, light, flash, fogColor, sphere);
			final MeshData mesh = buffer.build();
			if (mesh != null)
			{
				BufferUploader.drawWithShader(mesh);
			}
		}

		stack.popMatrix();
		RenderSystem.applyModelViewMatrix();
		RenderSystem.setProjectionMatrix(oldProjection, oldSorting);
		RenderSystem.enableDepthTest();
		RenderSystem.enableCull();
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
	}

	private static void layColumns(double camZ)
	{
		final double fineLo = Math.floor((camZ - FINE_REACH) / FAR_SEGMENT) * FAR_SEGMENT;
		final double fineHi = Math.ceil((camZ + FINE_REACH) / FAR_SEGMENT) * FAR_SEGMENT;
		int n = 0;
		for (double z = Math.floor((camZ - HALF_WIDTH) / FAR_SEGMENT) * FAR_SEGMENT; z < fineLo && n < COLUMNS; z += FAR_SEGMENT)
		{
			COLUMN_Z[n++] = z;
		}
		for (double z = fineLo; z < fineHi && n < COLUMNS; z += SEGMENT)
		{
			COLUMN_Z[n++] = z;
		}
		for (double z = fineHi; z <= camZ + HALF_WIDTH + FAR_SEGMENT && n < COLUMNS; z += FAR_SEGMENT)
		{
			COLUMN_Z[n++] = z;
		}
		columnCount = n;
	}

	private static double layerX(Layer layer, double wallX)
	{
		return wallX + layer.behind() - layer.lean() * 0.35;
	}

	private static double wave(double z, int seed)
	{
		return 0.6 * Math.sin(z / 173.0 + seed * 1.31)
				+ 0.4 * Math.sin(z / 71.0 + seed * 2.17);
	}

	private static double billow(double z, double y, double time, int seed)
	{
		final double roll = time * 0.004;
		return 0.55 * Math.sin(z / 90.0 + y / 40.0 + roll + seed * 1.9)
				+ 0.45 * Math.sin(z / 57.0 - y / 28.0 - roll * 1.3 + seed * 0.7);
	}

	private static float smooth(double edge0, double edge1, double x)
	{
		final double s = Mth.clamp((x - edge0) / (edge1 - edge0), 0, 1);
		return (float) (s * s * (3 - 2 * s));
	}

	private static void buildLayer(BufferBuilder buffer, Layer layer, double wallX, Vec3 cam,
	                               int base, double terrainEdge, double nearFade, int top, double time, float fade, float light,
	                               float flash, float[] fogColor, double sphere)
	{
		final double z0 = COLUMN_Z[0];
		//whole tiles back keeps u small
		final double zOrigin = Math.floor(z0 / layer.tile()) * layer.tile();
		final double uDrift = time * layer.drift() * 0.02 / layer.tile() + layer.seed() * 0.37;
		final double layerTop = base + (top - base) * layer.height();
		final double fadeStart = REACH * FADE_FROM;
		final double fadeEnd = REACH;

		for (int c = 0; c < columnCount; c++)
		{
			final double z = COLUMN_Z[c];
			final double dz = z - cam.z;
			final double crest = base + (layerTop - base) * (0.86 + 0.14 * wave(z, layer.seed()));
			final double leanScale = 0.85 + 0.15 * wave(z * 1.7, layer.seed() + 7);
			final double sway = 18 * wave(z * 0.6, layer.seed() + 3);
			final float edge = 1 - smooth(HALF_WIDTH * FADE_FROM, HALF_WIDTH, Math.abs(dz));
			final double eddy = 0.04 * Math.sin(time * 0.008 + layer.seed() * 2.3)
					+ 0.02 * Math.sin(time * 0.021 + z / 150.0);
			final float u = (float) ((z - zOrigin) / layer.tile() + uDrift + eddy);
			final float vShift = 0.03f * (float) Math.sin(time * 0.011 + layer.seed() + z / 200.0);
			final double footX = wallX + layer.behind() + sway - cam.x;
			final double footDist = Math.sqrt(footX * footX + dz * dz);
			//twice the drop so no haze gap shows under the wall
			final double foot = Math.min(base,
					cam.y - 2 * Math.max(8, cam.y - base) * Math.max(1, footDist / terrainEdge));

			final double bandShift = 0.35 * wave(z * 0.45, layer.seed() + 11);
			double crestX = 0;
			for (int r = 0; r <= FACE_ROWS; r++)
			{
				final double f = ROW_HEIGHT[r];
				final double y = r == 0 ? foot : base + (crest - base) * f;
				final double lobe = billow(z, base + (crest - base) * f, time, layer.seed());
				final double lumps = smooth(0, 0.15, f) * (1 - 0.75 * smooth(0.3, 0.6, f));
				final double ledge = ledge(f, bandShift);
				final double breathe = BREATHE * smooth(0, 0.2, f)
						* Math.sin(time * 0.03 + z / 60.0 + f * 4 + layer.seed());
				final double x = wallX + layer.behind() - layer.lean() * LEAN_CURVE[r] * leanScale + sway
						- BILLOW * lumps * lobe - BAND_DEPTH * ledge - breathe;
				final float shade = layer.shade() * (0.7f + 0.3f * (float) f)
						* (0.8f + 0.25f * (float) (lobe * lumps)) * (0.78f + 0.32f * (float) ledge);
				//a flat v on the skirt smears into lines
				final double fv = r == 0 ? (foot - base) / Math.max(1, crest - base) : f;
				final float v = LIP_V + (1 - LIP_V - 0.04f) * (float) (1 - fv) + vShift * (float) Math.max(0, fv);
				point(c * (ROWS + 1) + r, x, y, cam, dz, u, v, layer.alpha() * fade * edge, shade,
						light, flash, fogColor, sphere, nearFade, fadeStart, fadeEnd);
				crestX = x;
			}
			final double radius = CURL_RADIUS * layer.height();
			final double start = Math.PI + CURL_LEAD;
			final double cx = crestX - radius * Math.cos(start);
			final double cy = crest - 0.7 * radius * Math.sin(start);
			for (int k = 1; k <= CURL_ROWS; k++)
			{
				final double angle = start - CURL_SWEEP * k / CURL_ROWS;
				final double x = cx + radius * Math.cos(angle);
				final double y = cy + 0.7 * radius * Math.sin(angle);
				final float under = smooth(0.6, -0.4, angle);
				final float shade = layer.shade() * (1.1f - 0.5f * under);
				final float tip = 1 - 0.4f * smooth(CURL_ROWS - 2, CURL_ROWS, k);
				final float v = LIP_V * (1 - (float) k / CURL_ROWS) + 0.002f;
				point(c * (ROWS + 1) + FACE_ROWS + k, x, y, cam, dz, u, v,
						layer.alpha() * fade * edge * tip, shade,
						light, flash, fogColor, sphere, nearFade, fadeStart, fadeEnd);
			}
		}

		final int rows = ROWS;
		for (int c = 0; c < columnCount - 1; c++)
		{
			for (int r = 0; r < rows; r++)
			{
				final int a = c * (ROWS + 1) + r;
				final int b = a + ROWS + 1;
				vertex(buffer, a);
				vertex(buffer, b);
				vertex(buffer, b + 1);
				vertex(buffer, a + 1);
			}
		}
	}

	private static double ledge(double f, double shift)
	{
		final double phase = f * BANDS + shift;
		final double s = phase - Math.floor(phase);
		final double bulge = Math.pow(0.5 + 0.5 * Math.cos(2 * Math.PI * (s - 0.2)), 1.5);
		return bulge * smooth(0.12, 0.3, f);
	}

	private static void point(int i, double x, double y, Vec3 cam, double dz, float u, float v,
	                          float baseAlpha, float shade, float light, float flash,
	                          float[] fogColor, double sphere, double nearFade, double fadeStart, double fadeEnd)
	{
		double dx = x - cam.x;
		double dy = y - cam.y;
		double ddz = dz;
		final double horiz = Math.sqrt(dx * dx + ddz * ddz);
		final double dist = Math.sqrt(horiz * horiz + dy * dy);
		final float alpha = baseAlpha
				* (1 - smooth(fadeStart, fadeEnd, horiz))
				* smooth(nearFade * 0.25, nearFade, dist);
		final float lit = shade * light + HighstormClientEffects.flashGlow(x, y, cam.z + dz, flash);
		final float haze = smooth(REACH * 0.45, fadeStart * 0.97, horiz);
		final float red = Mth.lerp(haze, lit, fogColor[0]);
		final float green = Mth.lerp(haze, lit * 1.02f, fogColor[1]);
		final float blue = Mth.lerp(haze, lit * 1.1f, fogColor[2]);

		if (dist > sphere)
		{
			final double s = sphere / dist;
			dx *= s;
			dy *= s;
			ddz *= s;
		}
		PX[i] = (float) dx;
		PY[i] = (float) dy;
		PZ[i] = (float) ddz;
		PU[i] = u;
		PV[i] = v;
		PC[i] = argb(alpha, red, green, blue);
	}

	private static void vertex(BufferBuilder buffer, int i)
	{
		buffer.addVertex(PX[i], PY[i], PZ[i]).setUv(PU[i], PV[i]).setColor(PC[i]);
	}

	private static int argb(float a, float r, float g, float b)
	{
		return ((int) (Mth.clamp(a, 0f, 1f) * 255) << 24)
				| ((int) (Mth.clamp(r, 0f, 1f) * 255) << 16)
				| ((int) (Mth.clamp(g, 0f, 1f) * 255) << 8)
				| (int) (Mth.clamp(b, 0f, 1f) * 255);
	}
}
