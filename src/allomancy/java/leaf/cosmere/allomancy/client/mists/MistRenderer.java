package leaf.cosmere.allomancy.client.mists;

import top.theillusivec4.curios.api.CuriosApi;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import leaf.cosmere.api.CosmereTags;
import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.capabilities.world.IScadrial;
import leaf.cosmere.allomancy.common.capabilities.world.ScadrialCapability;
import leaf.cosmere.allomancy.common.config.AllomancyClientConfig.MistQuality;
import leaf.cosmere.allomancy.common.config.AllomancyConfigs;
import leaf.cosmere.allomancy.common.manifestation.AllomancyManifestation;
import leaf.cosmere.allomancy.common.mists.MistSchedule;
import leaf.cosmere.allomancy.common.registries.AllomancyManifestations;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.client.NightVisionHelper;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.registry.CosmereAttachmentsRegistry;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.core.Holder;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryStack;

import java.io.IOException;
import java.io.Reader;
import java.io.StringWriter;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.Comparator;
import java.util.List;

//world space mist pass
@EventBusSubscriber(modid = Allomancy.MODID, value = Dist.CLIENT)
public final class MistRenderer
{
	private static final int MAX_SWIRL = 8;
	private static final double SWIRL_RANGE = 32D;
	private static final int MAX_SHUN = 4;
	//shun radius per spike
	private static final float SHUN_BASE = 3.5F;
	//curios rescanned twice a second
	private static final long SHUN_REFRESH_MS = 500L;
	private static final Int2IntOpenHashMap SPIKES = new Int2IntOpenHashMap();
	private static long spikesAt;
	private static final float SHUN_PER_SPIKE = 0.25F;
	private static final int SHUN_MAX_SPIKES = 8;
	//noise coordinate wrap
	private static final double WORLD_WRAP = 25600D;
	//detailed march range, far tail after
	private static final float MAX_MARCH = 160F;
	private static final float SKY_SIGHTS = 2F;
	private static final float TIN_RATE = 4F;

	private static final int SAVED_2D_UNITS = 10;
	private static final int[] SAVED_3D_UNITS = {
			MistVolumes.UNIT_OPENNESS,
			MistVolumes.UNIT_BLOCK_LIGHT,
			MistVolumes.UNIT_NOISE
	};

	private static final String DEPTH_COPY_VERT = """
			#version 150
			in vec3 Position;
			void main() {
			    gl_Position = vec4(Position.xy * 2.0 - 1.0, 0.0, 1.0);
			}
			""";
	private static final String DEPTH_COPY_FRAG = """
			#version 150
			uniform sampler2D SourceDepth;
			out float outDepth;
			void main() {
			    ivec2 size = textureSize(SourceDepth, 0);
			    ivec2 coord = clamp(ivec2(gl_FragCoord.xy), ivec2(0), max(size - 1, ivec2(0)));
			    outDepth = texelFetch(SourceDepth, coord, 0).r;
			}
			""";

	private static int marchProgram;
	private static int compositeProgram;
	private static int resolveProgram;
	private static int depthCopyProgram;
	private static final Object2IntOpenHashMap<String> MARCH_LOCS = locs();
	private static final Object2IntOpenHashMap<String> COMPOSITE_LOCS = locs();
	private static final Object2IntOpenHashMap<String> RESOLVE_LOCS = locs();
	private static final Object2IntOpenHashMap<String> DEPTH_COPY_LOCS = locs();

	private static int quadVao;
	private static int quadVbo;
	private static boolean loggedGlError;

	private static MistVolumes volumes;
	private static DepthTarget depthCur;
	private static DepthTarget depthPrev;
	private static ColorTarget histCur;
	private static ColorTarget histPrev;
	private static ColorTarget raw;
	private static int fullW;
	private static int fullH;
	private static int scale;

	private static boolean historyValid;
	private static long lastFrame = -1L;
	private static final Matrix4f PREV_VIEW_PROJ = new Matrix4f();
	private static final Matrix4f PREV_INV = new Matrix4f();
	private static Vec3 prevCam = Vec3.ZERO;
	private static int frameIndex;

	private static final long START = Util.getMillis();
	private static long lastNanos;
	private static float tinSmooth;

	private static final FloatBuffer SWIRL = BufferUtils.createFloatBuffer(MAX_SWIRL * 4);
	private static final FloatBuffer SHUN = BufferUtils.createFloatBuffer(MAX_SHUN * 4);
	private static Int2LongOpenHashMap swirlStart = new Int2LongOpenHashMap();
	private static ActiveMist activeMist;

	//per-frame snapshot of the resolved mist pass for downstream shaders (e.g. IronSteelRenderer)
	public record ActiveMist(
			int mistTexture,
			int depthTexture,
			int fullWidth,
			int fullHeight,
			int lowWidth,
			int lowHeight,
			float scale,
			Matrix4f invViewProj,
			Vec3 eye,
			Vec3 camWorld,
			float skyOriginX,
			float skyOriginZ,
			float farOriginX,
			float farOriginZ,
			Vec3 openOrigin,
			Vec3 lightOrigin,
			Vec3 openRing,
			Vec3 lightRing,
			float time,
			float sigma,
			float maxEnd,
			float rise,
			float amount,
			float groundFade,
			float tin,
			float bright,
			FloatBuffer swirl,
			int swirlCount,
			FloatBuffer shun,
			int shunCount,
			MistVolumes volumes)
	{
	}

	public static ActiveMist activeMist(int expectedWidth, int expectedHeight)
	{
		ActiveMist mist = activeMist;
		if (mist == null
				|| mist.mistTexture <= 0
				|| mist.depthTexture <= 0
				|| mist.fullWidth != expectedWidth
				|| mist.fullHeight != expectedHeight
				|| mist.volumes == null)
		{
			return null;
		}
		return mist;
	}

	private MistRenderer()
	{
	}

	private static Object2IntOpenHashMap<String> locs()
	{
		Object2IntOpenHashMap<String> map = new Object2IntOpenHashMap<>();
		map.defaultReturnValue(Integer.MIN_VALUE);
		return map;
	}

	//current mist, null when none
	public record MistNow(float rise, float amount, float sight)
	{
	}

	public static MistNow mistNow(ClientLevel level)
	{
		IScadrial scadrial = ScadrialCapability.get(level).orElse(null);
		if (scadrial == null)
		{
			return null;
		}
		float strength = scadrial.strengthNow();
		float rise = MistSchedule.riseAt(level.getDayTime());
		if (strength <= 0F || rise <= 0F)
		{
			return null;
		}
		//sight follows the night only
		float night = Math.min(1F, strength / rise);
		float sight = MistSchedule.sightBlocks(
				night,
				AllomancyConfigs.SERVER.SIGHT_THICKEST.get(),
				AllomancyConfigs.SERVER.SIGHT_THINNEST.get());
		float amount = rise;
		return new MistNow(rise, amount, sight);
	}

	//volumetric pass unavailable
	public static boolean fallbackWanted()
	{
		return AllomancyConfigs.CLIENT.mistQuality.get() == MistQuality.OFF
				|| marchProgram == 0
				|| compositeProgram == 0
				|| resolveProgram == 0
				|| depthCopyProgram == 0;
	}

	//loaded on every resource reload using raw GL programs so Iris does not block unknown ShaderInstances
	public static void registerShaders(RegisterShadersEvent event)
	{
		deletePrograms();
		free();
		loggedGlError = false;
		ResourceProvider provider = event.getResourceProvider();
		try
		{
			marchProgram = loadProgram(provider, "mists_march");
			compositeProgram = loadProgram(provider, "mists_composite");
			resolveProgram = loadProgram(provider, "mists_resolve");
			depthCopyProgram = linkProgram("mists_depth_copy", DEPTH_COPY_VERT, DEPTH_COPY_FRAG);
		}
		catch (Exception e)
		{
			//broken shader falls back to fog
			deletePrograms();
			CosmereAPI.logger.error("Mist shaders failed to load, using fallback fog", e);
		}
	}

	private static void deletePrograms()
	{
		activeMist = null;
		if (marchProgram != 0)
		{
			GL20.glDeleteProgram(marchProgram);
			marchProgram = 0;
		}
		if (compositeProgram != 0)
		{
			GL20.glDeleteProgram(compositeProgram);
			compositeProgram = 0;
		}
		if (resolveProgram != 0)
		{
			GL20.glDeleteProgram(resolveProgram);
			resolveProgram = 0;
		}
		if (depthCopyProgram != 0)
		{
			GL20.glDeleteProgram(depthCopyProgram);
			depthCopyProgram = 0;
		}
		MARCH_LOCS.clear();
		COMPOSITE_LOCS.clear();
		RESOLVE_LOCS.clear();
		DEPTH_COPY_LOCS.clear();
	}

	private static int loadProgram(ResourceProvider provider, String name) throws IOException
	{
		String vertSrc = readShader(provider, Allomancy.rl("shaders/core/" + name + ".vsh"));
		String fragSrc = readShader(provider, Allomancy.rl("shaders/core/" + name + ".fsh"));
		return linkProgram(name, vertSrc, fragSrc);
	}

	private static String readShader(ResourceProvider provider, ResourceLocation id) throws IOException
	{
		try (Reader reader = provider.openAsReader(id))
		{
			StringWriter out = new StringWriter();
			reader.transferTo(out);
			return out.toString();
		}
	}

	private static int compileShader(String name, int type, String source)
	{
		int shader = GL20.glCreateShader(type);
		if (shader == 0)
		{
			throw new IllegalStateException("glCreateShader returned 0 for " + name);
		}
		GL20.glShaderSource(shader, source);
		GL20.glCompileShader(shader);
		if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE)
		{
			String log = GL20.glGetShaderInfoLog(shader, 8192);
			GL20.glDeleteShader(shader);
			throw new IllegalStateException("Failed to compile " + name + ":\n" + log);
		}
		return shader;
	}

	private static int linkProgram(String name, String vertexSrc, String fragmentSrc)
	{
		int vert = 0;
		int frag = 0;
		int program = 0;
		try
		{
			vert = compileShader(name + ".vsh", GL20.GL_VERTEX_SHADER, vertexSrc);
			frag = compileShader(name + ".fsh", GL20.GL_FRAGMENT_SHADER, fragmentSrc);
			program = GL20.glCreateProgram();
			if (program == 0)
			{
				throw new IllegalStateException("glCreateProgram returned 0 for " + name);
			}
			GL20.glAttachShader(program, vert);
			GL20.glAttachShader(program, frag);
			GL20.glBindAttribLocation(program, 0, "Position");
			GL20.glLinkProgram(program);
			if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE)
			{
				String log = GL20.glGetProgramInfoLog(program, 8192);
				throw new IllegalStateException("Failed to link " + name + ":\n" + log);
			}
			GL20.glDetachShader(program, vert);
			GL20.glDetachShader(program, frag);
			int linked = program;
			program = 0;
			return linked;
		}
		finally
		{
			if (program != 0)
			{
				GL20.glDeleteProgram(program);
			}
			if (vert != 0)
			{
				GL20.glDeleteShader(vert);
			}
			if (frag != 0)
			{
				GL20.glDeleteShader(frag);
			}
		}
	}

	@SubscribeEvent
	public static void onRenderLevelStage(RenderLevelStageEvent event)
	{
		if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL)
		{
			render(event);
		}
	}

	@SubscribeEvent
	public static void onLevelUnload(LevelEvent.Unload event)
	{
		if (event.getLevel().isClientSide())
		{
			free();
		}
	}

	public static void render(RenderLevelStageEvent event)
	{
		if (MistIris.renderingShadowPass())
		{
			return;
		}
		activeMist = null;

		long now = Util.getNanos();
		float dt = lastNanos == 0L ? 0F : Math.min(0.25F, (now - lastNanos) / 1.0e9F);
		lastNanos = now;

		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		Camera camera = event.getCamera();
		MistNow mist = level == null ? null : mistNow(level);
		MistQuality quality = AllomancyConfigs.CLIENT.mistQuality.get();
		if (mist == null
				|| quality == MistQuality.OFF
				|| camera.getFluidInCamera() != FogType.NONE
				|| fallbackWanted())
		{
			historyValid = false;
			return;
		}

		RenderTarget main = mc.getMainRenderTarget();
		if (main == null || main.width <= 0 || main.height <= 0)
		{
			historyValid = false;
			return;
		}
		RenderTarget depthSource = depthSource(mc, main);
		int sourceDepthTex = depthSource.getDepthTextureId();
		if (sourceDepthTex <= 0)
		{
			historyValid = false;
			return;
		}

		float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
		float tinTarget = tinAmount(mc.getCameraEntity());
		tinSmooth += (tinTarget - tinSmooth) * Math.min(1F, dt * TIN_RATE);

		int newScale = quality == MistQuality.LOW ? 4 : 2;
		int steps = quality == MistQuality.LOW ? 20 : 32;

		RenderSystem.assertOnRenderThread();
		GlSnapshot saved = GlSnapshot.take();
		try
		{
			preparePassState(saved.hasSamplers);
			ensureTargets(main.width, main.height, newScale);
			ensureQuad();
			if (!targetsComplete())
			{
				historyValid = false;
				return;
			}
			if (volumes == null)
			{
				volumes = new MistVolumes();
			}
			Vec3 cam = camera.getPosition();
			volumes.update(level, cam);

			Matrix4f viewProj = new Matrix4f(event.getProjectionMatrix())
					.mul(event.getModelViewMatrix());
			Matrix4f inv = new Matrix4f(viewProj).invert();
			boolean history = historyValid && lastFrame == frameIndex - 1L;

			depthCur.copyDepthFrom(sourceDepthTex);
			MarchParams params = march(level, mist, cam, inv, steps, partial);
			resolve(mist, cam, inv, history);
			int targetFbo = saved.drawFbo != 0 ? saved.drawFbo : main.frameBufferId;
			composite(targetFbo, main.width, main.height, inv);
			checkGlError("render");

			activeMist = new ActiveMist(
					histCur.texture,
					depthCur.texture,
					fullW,
					fullH,
					histCur.width,
					histCur.height,
					scale,
					new Matrix4f(inv),
					params.eye,
					params.camWorld,
					params.skyOriginX,
					params.skyOriginZ,
					params.farOriginX,
					params.farOriginZ,
					params.openOrigin,
					params.lightOrigin,
					params.openRing,
					params.lightRing,
					params.time,
					params.sigma,
					MAX_MARCH,
					mist.rise(),
					mist.amount(),
					params.groundFade,
					tinSmooth,
					params.bright,
					SWIRL.asReadOnlyBuffer(),
					params.swirlCount,
					SHUN.asReadOnlyBuffer(),
					params.shunCount,
					volumes);

			PREV_VIEW_PROJ.set(viewProj);
			PREV_INV.set(inv);
			prevCam = cam;
			lastFrame = frameIndex;
			historyValid = true;
			swapHistory();
			MistProfiler.frame(dt);
		}
		finally
		{
			saved.restore();
			frameIndex++;
		}
	}

	private static void preparePassState(boolean hasSamplers)
	{
		GL11.glDisable(GL11.GL_SCISSOR_TEST);
		GL11.glDisable(GL11.GL_STENCIL_TEST);
		GL11.glDisable(GL11.GL_DEPTH_TEST);
		GL11.glDepthMask(false);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glColorMask(true, true, true, true);
		GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
		if (hasSamplers)
		{
			for (int i = 0; i < SAVED_2D_UNITS; i++)
			{
				GL33.glBindSampler(i, 0);
			}
		}
	}

	//fabulous water depth source; Iris shaderpacks always render depth to main
	private static RenderTarget depthSource(Minecraft mc, RenderTarget main)
	{
		if (!MistIris.shaderpackActive() && Minecraft.useShaderTransparency())
		{
			RenderTarget translucent = mc.levelRenderer.getTranslucentTarget();
			if (translucent != null
					&& translucent.width == main.width
					&& translucent.height == main.height
					&& translucent.getDepthTextureId() > 0)
			{
				return translucent;
			}
		}
		return main;
	}

	private record MarchParams(
			Vec3 eye,
			Vec3 camWorld,
			float skyOriginX,
			float skyOriginZ,
			float farOriginX,
			float farOriginZ,
			Vec3 openOrigin,
			Vec3 lightOrigin,
			Vec3 openRing,
			Vec3 lightRing,
			float time,
			float sigma,
			float groundFade,
			float bright,
			int swirlCount,
			int shunCount)
	{
	}

	private static MarchParams march(
			ClientLevel level, MistNow mist, Vec3 cam,
			Matrix4f inv, int steps, float partial)
	{
		GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, raw.fbo);
		GL11.glViewport(0, 0, raw.width, raw.height);
		GL11.glDisable(GL11.GL_BLEND);

		int program = marchProgram;
		GL20.glUseProgram(program);
		bind2d(0, depthCur.texture);

		Object2IntOpenHashMap<String> l = MARCH_LOCS;
		setInt(program, l, "DepthSampler", 0);
		setInt(program, l, "OpenSkySampler", MistVolumes.UNIT_OPEN_SKY);
		setInt(program, l, "RegionalSampler", MistVolumes.UNIT_REGIONAL);
		setInt(program, l, "OpennessSampler", MistVolumes.UNIT_OPENNESS);
		setInt(program, l, "LightSampler", MistVolumes.UNIT_BLOCK_LIGHT);
		setInt(program, l, "NoiseSampler", MistVolumes.UNIT_NOISE);
		setInt(program, l, "FarSampler", MistVolumes.UNIT_FAR);

		Vec3 eyePos = eye(inv);
		Vec3 camWorld = new Vec3(wrap(cam.x), cam.y, wrap(cam.z));
		float skyOriginX = (float) (volumes.openSkyOriginX() - cam.x);
		float skyOriginZ = (float) (volumes.openSkyOriginZ() - cam.z);
		float farOriginX = (float) (volumes.farOriginX() - cam.x);
		float farOriginZ = (float) (volumes.farOriginZ() - cam.z);
		Vec3 openOrigin = Vec3.atLowerCornerOf(volumes.opennessOrigin()).subtract(cam);
		Vec3 lightOrigin = Vec3.atLowerCornerOf(volumes.blockLightOrigin()).subtract(cam);
		Vec3 openRing = Vec3.atLowerCornerOf(volumes.opennessRing());
		Vec3 lightRing = Vec3.atLowerCornerOf(volumes.blockLightRing());

		setMat(program, l, "InvViewProj", inv);
		set3(program, l, "Eye", eyePos);
		set3(program, l, "CamWorld", camWorld);
		set2(program, l, "FullSize", fullW, fullH);
		set1(program, l, "Scale", scale);

		set2(program, l, "SkyOrigin", skyOriginX, skyOriginZ);
		set2(program, l, "FarOrigin", farOriginX, farOriginZ);
		set3(program, l, "OpenOrigin", openOrigin);
		set3(program, l, "LightOrigin", lightOrigin);
		set3(program, l, "OpenRing", openRing);
		set3(program, l, "LightRing", lightRing);

		//tin triples sight
		float sight = mist.sight() * (1F + 2F * tinSmooth);
		float time = (float) ((Util.getMillis() - START) % 100_000_000L / 1000D);
		set1(program, l, "Time", time);
		float density = AllomancyConfigs.SERVER.MIST_DENSITY.get().floatValue();
		float sigma = density / sight;
		set1(program, l, "Sigma", sigma);
		set1(program, l, "SkyEnd", SKY_SIGHTS * sight);
		set1(program, l, "MaxEnd", MAX_MARCH);
		set1(program, l, "Steps", steps);
		set1(program, l, "Rise", mist.rise());
		set1(program, l, "Amount", mist.amount());
		//ground layer in first tenth
		float groundFade = Math.min(1F, mist.rise() / 0.1F) / Math.max(mist.amount(), 0.01F);
		set1(program, l, "GroundFade", groundFade);
		set1(program, l, "Tin", tinSmooth);
		//brightens with the lightmap
		float bright = 0.35F + 0.65F * NightVisionHelper.value(partial);
		set1(program, l, "Bright", bright);
		set1(program, l, "Frame", frameIndex & 63);
		//vanilla terrain fog range
		float fogEnd = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16F;
		set1(program, l, "TailEnd", fogEnd);
		set1(program, l, "FogStart", fogEnd - Mth.clamp(fogEnd / 10F, 4F, 64F));
		set1(program, l, "FogEnd", fogEnd);

		List<LivingEntity> near = nearby(level, cam);
		int count = collectSwirl(near, cam, partial);
		int swirlLoc = loc(program, l, "Swirl");
		if (swirlLoc >= 0)
		{
			GL20.glUniform4fv(swirlLoc, SWIRL);
		}
		setInt(program, l, "SwirlCount", count);
		int shunCount = collectShun(near, cam, partial);
		int shunLoc = loc(program, l, "Shun");
		if (shunLoc >= 0)
		{
			GL20.glUniform4fv(shunLoc, SHUN);
		}
		setInt(program, l, "ShunCount", shunCount);

		volumes.bind();
		MistProfiler.gpuBegin(MistProfiler.Gpu.MARCH);
		drawQuad();
		MistProfiler.gpuEnd();
		volumes.unbind();

		return new MarchParams(
				eyePos, camWorld,
				skyOriginX, skyOriginZ, farOriginX, farOriginZ,
				openOrigin, lightOrigin, openRing, lightRing,
				time, sigma, groundFade, bright, count, shunCount);
	}

	private static void resolve(MistNow mist, Vec3 cam, Matrix4f inv, boolean history)
	{
		GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, histCur.fbo);
		GL11.glViewport(0, 0, histCur.width, histCur.height);
		GL11.glDisable(GL11.GL_BLEND);

		int program = resolveProgram;
		GL20.glUseProgram(program);
		bind2d(0, raw.texture);
		bind2d(1, raw.dist);
		bind2d(2, histPrev.texture);
		bind2d(3, depthCur.texture);
		bind2d(4, depthPrev.texture);

		Object2IntOpenHashMap<String> l = RESOLVE_LOCS;
		setInt(program, l, "RawSampler", 0);
		setInt(program, l, "DistSampler", 1);
		setInt(program, l, "HistorySampler", 2);
		setInt(program, l, "DepthSampler", 3);
		setInt(program, l, "PrevDepthSampler", 4);

		setMat(program, l, "InvViewProj", inv);
		setMat(program, l, "PrevInvViewProj", PREV_INV);
		setMat(program, l, "PrevViewProj", PREV_VIEW_PROJ);
		set3(program, l, "CamDelta", cam.subtract(prevCam));
		set3(program, l, "Eye", eye(inv));
		set2(program, l, "FullSize", fullW, fullH);
		set2(program, l, "LowSize", histCur.width, histCur.height);
		set1(program, l, "Scale", scale);
		//sky pixels sit about one sight into the mist
		set1(program, l, "SkyMist", mist.sight());
		set1(program, l, "HistoryValid", history ? 1F : 0F);

		MistProfiler.gpuBegin(MistProfiler.Gpu.RESOLVE);
		drawQuad();
		MistProfiler.gpuEnd();
	}

	private static void composite(int targetFbo, int width, int height, Matrix4f inv)
	{
		GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, targetFbo);
		GL11.glViewport(0, 0, width, height);
		//scene x transmittance + mist light
		GL11.glEnable(GL11.GL_BLEND);
		GL20.glBlendEquationSeparate(GL14.GL_FUNC_ADD, GL14.GL_FUNC_ADD);
		GL14.glBlendFuncSeparate(
				GL11.GL_ONE, GL11.GL_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);

		int program = compositeProgram;
		GL20.glUseProgram(program);
		bind2d(0, histCur.texture);
		bind2d(1, depthCur.texture);

		Object2IntOpenHashMap<String> l = COMPOSITE_LOCS;
		setInt(program, l, "MistSampler", 0);
		setInt(program, l, "DepthSampler", 1);
		setMat(program, l, "InvViewProj", inv);
		set2(program, l, "FullSize", fullW, fullH);
		set2(program, l, "LowSize", histCur.width, histCur.height);
		set1(program, l, "Scale", scale);

		MistProfiler.gpuBegin(MistProfiler.Gpu.COMPOSITE);
		drawQuad();
		MistProfiler.gpuEnd();
	}

	private static void bind2d(int unit, int texture)
	{
		GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
	}

	private static void ensureQuad()
	{
		if (quadVao != 0)
		{
			return;
		}
		quadVao = GL30.glGenVertexArrays();
		quadVbo = GL15.glGenBuffers();
		GL30.glBindVertexArray(quadVao);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, quadVbo);
		try (MemoryStack stack = MemoryStack.stackPush())
		{
			FloatBuffer verts = stack.floats(
					0F, 0F, 0F,
					1F, 0F, 0F,
					0F, 1F, 0F,
					1F, 1F, 0F);
			GL15.glBufferData(GL15.GL_ARRAY_BUFFER, verts, GL15.GL_STATIC_DRAW);
		}
		GL20.glEnableVertexAttribArray(0);
		GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 0, 0L);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
		GL30.glBindVertexArray(0);
	}

	private static void drawQuad()
	{
		GL30.glBindVertexArray(quadVao);
		GL11.glDrawArrays(GL11.GL_TRIANGLE_STRIP, 0, 4);
	}

	private static float wrap(double v)
	{
		return (float) (v - Math.floor(v / WORLD_WRAP) * WORLD_WRAP);
	}

	//0 off, 0.5 burning, 1 flaring
	//compounding gives no senses
	private static float tinAmount(Entity viewer)
	{
		if (!(viewer instanceof LivingEntity living)
				|| !living.hasData(CosmereAttachmentsRegistry.SPIRITWEB))
		{
			return 0F;
		}
		AllomancyManifestation tin = AllomancyManifestations.ALLOMANCY_POWERS
				.get(Metals.MetalType.TIN).get();
		//read only, camera may be spectated
		return SpiritwebCapability.get(living)
				.map(sw -> Math.min(Math.max(sw.getMode(tin), 0), 2) / 2F)
				.orElse(0F);
	}

	//living things in range, nearest first
	private static List<LivingEntity> nearby(ClientLevel level, Vec3 cam)
	{
		AABB box = new AABB(cam, cam).inflate(SWIRL_RANGE);
		List<LivingEntity> found = level.getEntitiesOfClass(
				LivingEntity.class, box,
				e -> e.isAlive()
						&& e.position().distanceToSqr(cam) < SWIRL_RANGE * SWIRL_RANGE);
		found.sort(Comparator.comparingDouble(e -> e.position().distanceToSqr(cam)));
		return found;
	}

	//nearest spiked, mist shies away
	private static int collectShun(List<LivingEntity> near, Vec3 cam, float partial)
	{
		SHUN.clear();
		long now = Util.getMillis();
		if (now - spikesAt >= SHUN_REFRESH_MS)
		{
			SPIKES.clear();
			spikesAt = now;
		}
		int count = 0;
		for (LivingEntity e : near)
		{
			if (count >= MAX_SHUN)
			{
				break;
			}
			int spikes = SPIKES.computeIfAbsent(e.getId(), id -> spikeCount(e));
			if (spikes == 0)
			{
				continue;
			}
			Vec3 pos = e.getPosition(partial).subtract(cam);
			float radius = SHUN_BASE + SHUN_PER_SPIKE * Math.min(spikes, SHUN_MAX_SPIKES);
			SHUN.put((float) pos.x).put((float) pos.y).put((float) pos.z).put(radius);
			count++;
		}
		while (SHUN.position() < SHUN.capacity())
		{
			SHUN.put(0F);
		}
		SHUN.flip();
		return count;
	}

	//curios sync to tracking clients
	private static int spikeCount(LivingEntity entity)
	{
		return CuriosApi.getCuriosInventory(entity)
				.map(c -> c.findCurios(s -> s.is(CosmereTags.Items.METAL_SPIKE)).size())
				.orElse(0);
	}

	//nearest burning allomancers and swirl ages
	private static int collectSwirl(List<LivingEntity> near, Vec3 cam, float partial)
	{
		List<LivingEntity> found = near.stream()
				.filter(MistRenderer::burningAny)
				.toList();

		long now = Util.getMillis();
		Int2LongOpenHashMap next = new Int2LongOpenHashMap();
		SWIRL.clear();
		int count = Math.min(MAX_SWIRL, found.size());
		for (int i = 0; i < count; i++)
		{
			LivingEntity e = found.get(i);
			long start = swirlStart.containsKey(e.getId())
					? swirlStart.get(e.getId())
					: now;
			next.put(e.getId(), start);
			Vec3 pos = e.getPosition(partial).subtract(cam);
			SWIRL.put((float) pos.x).put((float) pos.y).put((float) pos.z)
					.put((now - start) / 1000F);
		}
		while (SWIRL.position() < SWIRL.capacity())
		{
			SWIRL.put(0F);
		}
		SWIRL.flip();
		swirlStart = next;
		return count;
	}

	//synced mode only
	private static boolean burningAny(LivingEntity entity)
	{
		//npcs burn whatever they have, as bronze sees
		if (!(entity instanceof Player))
		{
			return hasAllomancy(entity);
		}
		//avoid getData attaching spiritwebs
		if (!entity.hasData(CosmereAttachmentsRegistry.SPIRITWEB))
		{
			return false;
		}
		ISpiritweb spiritweb = SpiritwebCapability.get(entity).orElse(null);
		if (spiritweb == null)
		{
			return false;
		}
		for (var power : AllomancyManifestations.ALLOMANCY_POWERS.values())
		{
			if (spiritweb.getMode(power.get()) != 0)
			{
				return true;
			}
		}
		return false;
	}

	//attributes sync to clients
	private static boolean hasAllomancy(LivingEntity entity)
	{
		AttributeMap attributes = entity.getAttributes();
		for (var power : AllomancyManifestations.ALLOMANCY_POWERS.values())
		{
			Holder<Attribute> attribute = power.get().getAttribute();
			if (attribute != null
					&& attributes.hasAttribute(attribute)
					&& attributes.getValue(attribute) >= 1D)
			{
				return true;
			}
		}
		return false;
	}

	private static void ensureTargets(int w, int h, int newScale)
	{
		if (depthCur != null && (w != fullW || h != fullH || newScale != scale))
		{
			freeTargets();
		}
		if (depthCur == null)
		{
			fullW = w;
			fullH = h;
			scale = newScale;
			depthCur = new DepthTarget(w, h);
			depthPrev = new DepthTarget(w, h);
			int lw = (w + newScale - 1) / newScale;
			int lh = (h + newScale - 1) / newScale;
			histCur = new ColorTarget(lw, lh, false);
			histPrev = new ColorTarget(lw, lh, false);
			raw = new ColorTarget(lw, lh, true);
			historyValid = false;
		}
	}

	private static boolean targetsComplete()
	{
		return depthCur != null && depthCur.complete
				&& depthPrev != null && depthPrev.complete
				&& histCur != null && histCur.complete
				&& histPrev != null && histPrev.complete
				&& raw != null && raw.complete;
	}

	private static void swapHistory()
	{
		DepthTarget d = depthCur;
		depthCur = depthPrev;
		depthPrev = d;
		ColorTarget c = histCur;
		histCur = histPrev;
		histPrev = c;
	}

	private static void freeTargets()
	{
		activeMist = null;
		if (depthCur != null)
		{
			depthCur.close();
			depthPrev.close();
			histCur.close();
			histPrev.close();
			raw.close();
		}
		depthCur = depthPrev = null;
		histCur = histPrev = raw = null;
		historyValid = false;
	}

	//freed on level unload and reload (shader programs persist across level unloads)
	public static void free()
	{
		if (!RenderSystem.isOnRenderThread())
		{
			RenderSystem.recordRenderCall(MistRenderer::free);
			return;
		}
		freeTargets();
		if (volumes != null)
		{
			volumes.close();
			volumes = null;
		}
		if (quadVao != 0)
		{
			GL30.glDeleteVertexArrays(quadVao);
			quadVao = 0;
		}
		if (quadVbo != 0)
		{
			GL15.glDeleteBuffers(quadVbo);
			quadVbo = 0;
		}
		swirlStart.clear();
		SPIKES.clear();
	}

	private static void checkGlError(String stage)
	{
		int err = GL11.glGetError();
		if (err != GL11.GL_NO_ERROR && !loggedGlError)
		{
			loggedGlError = true;
			CosmereAPI.logger.warn("OpenGL error 0x{} during mist {}", Integer.toHexString(err), stage);
		}
	}

	private static void clearColorPreserving(float r, float g, float b, float a)
	{
		try (MemoryStack stack = MemoryStack.stackPush())
		{
			FloatBuffer prev = stack.mallocFloat(4);
			GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, prev);
			GL11.glClearColor(r, g, b, a);
			GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
			GL11.glClearColor(prev.get(0), prev.get(1), prev.get(2), prev.get(3));
		}
	}

	//uniforms set by hand

	private static int loc(int program, Object2IntOpenHashMap<String> cache, String name)
	{
		int l = cache.getInt(name);
		if (l == Integer.MIN_VALUE)
		{
			l = GL20.glGetUniformLocation(program, name);
			cache.put(name, l);
		}
		return l;
	}

	private static void setInt(int program, Object2IntOpenHashMap<String> c, String name, int v)
	{
		int l = loc(program, c, name);
		if (l >= 0)
		{
			GL20.glUniform1i(l, v);
		}
	}

	private static void set1(int program, Object2IntOpenHashMap<String> c, String name, float v)
	{
		int l = loc(program, c, name);
		if (l >= 0)
		{
			GL20.glUniform1f(l, v);
		}
	}

	private static void set2(int program, Object2IntOpenHashMap<String> c, String name, float x, float y)
	{
		int l = loc(program, c, name);
		if (l >= 0)
		{
			GL20.glUniform2f(l, x, y);
		}
	}

	//view bobbing moves the eye
	private static Vec3 eye(Matrix4f inv)
	{
		Vector4f h = inv.transform(new Vector4f(0F, 0F, 1F, 0F));
		return new Vec3(h.x / h.w, h.y / h.w, h.z / h.w);
	}

	private static void set3(int program, Object2IntOpenHashMap<String> c, String name, Vec3 v)
	{
		int l = loc(program, c, name);
		if (l >= 0)
		{
			GL20.glUniform3f(l, (float) v.x, (float) v.y, (float) v.z);
		}
	}

	private static void setMat(int program, Object2IntOpenHashMap<String> c, String name, Matrix4f m)
	{
		int l = loc(program, c, name);
		if (l < 0)
		{
			return;
		}
		try (MemoryStack stack = MemoryStack.stackPush())
		{
			FloatBuffer fb = stack.mallocFloat(16);
			m.get(fb);
			GL20.glUniformMatrix4fv(l, false, fb);
		}
	}

	//rgba16f history target
	private static final class ColorTarget
	{
		final int width;
		final int height;
		final int texture;
		//mean mist distance, 0 if none
		final int dist;
		final int fbo;
		final boolean complete;

		ColorTarget(int width, int height, boolean withDist)
		{
			this.width = width;
			this.height = height;
			texture = texture(width, height, GL30.GL_RGBA16F, GL11.GL_RGBA);
			dist = withDist ? texture(width, height, GL30.GL_R16F, GL11.GL_RED) : 0;

			fbo = GL30.glGenFramebuffers();
			GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
			GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER,
					GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
			if (withDist)
			{
				GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER,
						GL30.GL_COLOR_ATTACHMENT1, GL11.GL_TEXTURE_2D, dist, 0);
				GL20.glDrawBuffers(new int[] {GL30.GL_COLOR_ATTACHMENT0, GL30.GL_COLOR_ATTACHMENT1});
			}
			else
			{
				GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
			}
			int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
			complete = status == GL30.GL_FRAMEBUFFER_COMPLETE;
			if (!complete)
			{
				CosmereAPI.logger.error("Mist target incomplete, status 0x{}", Integer.toHexString(status));
			}
			else
			{
				//clear to no mist
				clearColorPreserving(0F, 0F, 0F, 1F);
			}
		}

		private static int texture(int width, int height, int internal, int format)
		{
			int id = GL11.glGenTextures();
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
			GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internal,
					width, height, 0, format, GL11.GL_FLOAT, (FloatBuffer) null);
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
			return id;
		}

		void close()
		{
			GL30.glDeleteFramebuffers(fbo);
			GL11.glDeleteTextures(texture);
			if (dist != 0)
			{
				GL11.glDeleteTextures(dist);
			}
		}
	}

	//r32f depth copy target; works with any source depth/stencil format (vanilla, stencil mods, Iris)
	private static final class DepthTarget
	{
		final int width;
		final int height;
		final int texture;
		final int fbo;
		final boolean complete;

		DepthTarget(int width, int height)
		{
			this.width = width;
			this.height = height;
			texture = GL11.glGenTextures();
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
			GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_R32F,
					width, height, 0, GL11.GL_RED, GL11.GL_FLOAT, (FloatBuffer) null);
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);

			fbo = GL30.glGenFramebuffers();
			GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
			GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER,
					GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
			GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
			int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
			complete = status == GL30.GL_FRAMEBUFFER_COMPLETE;
			if (!complete)
			{
				CosmereAPI.logger.error("Mist depth target incomplete, status 0x{}", Integer.toHexString(status));
			}
			else
			{
				clearColorPreserving(1F, 1F, 1F, 1F);
			}
		}

		void copyDepthFrom(int sourceDepthTex)
		{
			GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
			GL11.glViewport(0, 0, width, height);
			GL11.glDisable(GL11.GL_BLEND);

			GL20.glUseProgram(depthCopyProgram);
			bind2d(0, sourceDepthTex);
			int prevCompare = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE);
			if (prevCompare != GL11.GL_NONE)
			{
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, GL11.GL_NONE);
			}
			try
			{
				setInt(depthCopyProgram, DEPTH_COPY_LOCS, "SourceDepth", 0);
				drawQuad();
			}
			finally
			{
				if (prevCompare != GL11.GL_NONE)
				{
					bind2d(0, sourceDepthTex);
					GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, prevCompare);
				}
			}
		}

		void close()
		{
			GL30.glDeleteFramebuffers(fbo);
			GL11.glDeleteTextures(texture);
		}
	}

	//save and restore exact raw GL state so GlStateManager and Iris caches remain consistent
	private record GlSnapshot(
			boolean blend, int srcRgb, int dstRgb, int srcAlpha, int dstAlpha, int blendEqRgb, int blendEqAlpha,
			boolean depthTest, boolean depthMask, boolean cull, boolean scissor, boolean stencil,
			boolean colorMaskR, boolean colorMaskG, boolean colorMaskB, boolean colorMaskA,
			int[] viewport, int drawFbo, int readFbo,
			int program, int vao, int vbo, int unpackPbo,
			int activeTexture, int[] tex2d, int[] tex3d,
			boolean hasSamplers, int[] samplers)
	{
		static GlSnapshot take()
		{
			int[] viewport = new int[4];
			GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);

			boolean maskR;
			boolean maskG;
			boolean maskB;
			boolean maskA;
			try (MemoryStack stack = MemoryStack.stackPush())
			{
				ByteBuffer mask = stack.malloc(4);
				GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, mask);
				maskR = mask.get(0) != 0;
				maskG = mask.get(1) != 0;
				maskB = mask.get(2) != 0;
				maskA = mask.get(3) != 0;
			}

			int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
			boolean hasSamplers = GL.getCapabilities().OpenGL33;
			int[] tex2d = new int[SAVED_2D_UNITS];
			int[] samplers = hasSamplers ? new int[SAVED_2D_UNITS] : null;
			for (int i = 0; i < SAVED_2D_UNITS; i++)
			{
				GL13.glActiveTexture(GL13.GL_TEXTURE0 + i);
				tex2d[i] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
				if (hasSamplers)
				{
					samplers[i] = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
				}
			}
			int[] tex3d = new int[SAVED_3D_UNITS.length];
			for (int i = 0; i < SAVED_3D_UNITS.length; i++)
			{
				GL13.glActiveTexture(GL13.GL_TEXTURE0 + SAVED_3D_UNITS[i]);
				tex3d[i] = GL11.glGetInteger(GL12.GL_TEXTURE_BINDING_3D);
			}
			GL13.glActiveTexture(activeTexture);

			return new GlSnapshot(
					GL11.glIsEnabled(GL11.GL_BLEND),
					GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB),
					GL11.glGetInteger(GL14.GL_BLEND_DST_RGB),
					GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA),
					GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA),
					GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB),
					GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA),
					GL11.glIsEnabled(GL11.GL_DEPTH_TEST),
					GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK),
					GL11.glIsEnabled(GL11.GL_CULL_FACE),
					GL11.glIsEnabled(GL11.GL_SCISSOR_TEST),
					GL11.glIsEnabled(GL11.GL_STENCIL_TEST),
					maskR, maskG, maskB, maskA,
					viewport,
					GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING),
					GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING),
					GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM),
					GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING),
					GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING),
					GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING),
					activeTexture,
					tex2d,
					tex3d,
					hasSamplers,
					samplers);
		}

		void restore()
		{
			setEnabled(GL11.GL_BLEND, blend);
			GL14.glBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
			GL20.glBlendEquationSeparate(blendEqRgb, blendEqAlpha);
			setEnabled(GL11.GL_DEPTH_TEST, depthTest);
			GL11.glDepthMask(depthMask);
			setEnabled(GL11.GL_CULL_FACE, cull);
			setEnabled(GL11.GL_SCISSOR_TEST, scissor);
			setEnabled(GL11.GL_STENCIL_TEST, stencil);
			GL11.glColorMask(colorMaskR, colorMaskG, colorMaskB, colorMaskA);
			GL11.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
			GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFbo);
			GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFbo);
			GL20.glUseProgram(program);
			GL30.glBindVertexArray(vao);
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
			GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, unpackPbo);
			for (int i = 0; i < SAVED_2D_UNITS; i++)
			{
				GL13.glActiveTexture(GL13.GL_TEXTURE0 + i);
				GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex2d[i]);
				if (hasSamplers)
				{
					GL33.glBindSampler(i, samplers[i]);
				}
			}
			for (int i = 0; i < SAVED_3D_UNITS.length; i++)
			{
				GL13.glActiveTexture(GL13.GL_TEXTURE0 + SAVED_3D_UNITS[i]);
				GL11.glBindTexture(GL12.GL_TEXTURE_3D, tex3d[i]);
			}
			GL13.glActiveTexture(activeTexture);
		}

		private static void setEnabled(int cap, boolean on)
		{
			if (on)
			{
				GL11.glEnable(cap);
			}
			else
			{
				GL11.glDisable(cap);
			}
		}
	}
}
