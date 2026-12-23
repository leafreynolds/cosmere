package leaf.cosmere.allomancy.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import leaf.cosmere.allomancy.client.metalScanning.BlockScanResult;
import leaf.cosmere.allomancy.client.metalScanning.IronSteelLinesThread;
import leaf.cosmere.allomancy.client.metalScanning.ScanResult;
import leaf.cosmere.allomancy.client.mists.MistIris;
import leaf.cosmere.allomancy.client.mists.MistRenderer;
import leaf.cosmere.allomancy.client.mists.MistVolumes;
import leaf.cosmere.allomancy.common.Allomancy;
import leaf.cosmere.allomancy.common.config.AllomancyConfigs;
import leaf.cosmere.allomancy.common.manifestation.AllomancyIronSteel;
import leaf.cosmere.allomancy.common.registries.AllomancyManifestations;
import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.Metals;
import leaf.cosmere.api.helpers.LashPose;
import leaf.cosmere.api.helpers.RotationHelper;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.registry.CosmereAttachmentsRegistry;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ARBInstancedArrays;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryStack;

import java.io.IOException;
import java.io.Reader;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.DoubleBuffer;
import java.nio.FloatBuffer;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

//shader passes for Iron/Steel metal lines and model-accurate block/entity highlights
@EventBusSubscriber(modid = Allomancy.MODID, value = Dist.CLIENT)
public final class IronSteelRenderer
{
	private static final String LINE_SHADER = "metal_lines";
	private static final String BLOCK_SHADER = "metal_blocks";
	private static final String ENTITY_MASK_SHADER = "metal_entity_mask";
	private static final String ENTITY_SHADER = "metal_entities";
	private static final float DEFAULT_LINE_WIDTH = 2.5F;
	private static final float BLOCK_BASE_ALPHA = 0.15F;
	private static final float ENTITY_BASE_ALPHA = 0.35F;

	//line instance: TargetPos (vec3) + LineMeta (highlighted, weight)
	private static final int FLOATS_PER_LINE = 5;
	private static final int LINE_STRIDE_BYTES = FLOATS_PER_LINE * Float.BYTES;

	//mask/block vertex: Position (vec3) + UV0 (vec2) + EntityMeta (highlighted, distRatio, baseAlpha)
	private static final int FLOATS_PER_ENTITY_VERTEX = 8;
	private static final int ENTITY_VERTEX_STRIDE_BYTES = FLOATS_PER_ENTITY_VERTEX * Float.BYTES;

	private static final int INITIAL_CAPACITY = 128;
	private static final long START = Util.getMillis();

	private static final int UNIT_MIST = 1;
	private static final int UNIT_DEPTH = 2;
	private static final int SAVED_2D_UNITS = 10;
	private static final int[] SAVED_3D_UNITS = {
			MistVolumes.UNIT_OPENNESS,
			MistVolumes.UNIT_BLOCK_LIGHT,
			MistVolumes.UNIT_NOISE
	};

	private static int lineProgram;
	private static int blockProgram;
	private static int entityMaskProgram;
	private static int entityProgram;
	private static final Object2IntOpenHashMap<String> LINE_LOCS = createLocMap();
	private static final Object2IntOpenHashMap<String> BLOCK_LOCS = createLocMap();
	private static final Object2IntOpenHashMap<String> ENTITY_MASK_LOCS = createLocMap();
	private static final Object2IntOpenHashMap<String> ENTITY_LOCS = createLocMap();

	private static int lineVao;
	private static int lineQuadVbo;
	private static int lineInstanceVbo;
	private static FloatBuffer lineInstanceBuffer;

	private static int entityMeshVao;
	private static int entityMeshVbo;
	private static int fsQuadVao;
	private static int fsQuadVbo;
	private static EntityMaskTarget entityMaskTarget;

	private static final EntityMeshCollector BLOCK_COLLECTOR = new EntityMeshCollector();
	private static final EntityMeshCollector ENTITY_COLLECTOR = new EntityMeshCollector();
	private static final MultiBufferSource NOOP_BUFFER_SOURCE = rt -> EntityMeshCollector.NOOP;
	private static final Int2ObjectOpenHashMap<EquipmentTarget> ACTIVE_EQUIPMENT_TARGETS = new Int2ObjectOpenHashMap<>();
	private static final IntOpenHashSet CAPTURED_EQUIPMENT_IDS = new IntOpenHashSet();
	private static boolean captureEquipmentActive;
	private static boolean framePrepared;

	private static final Map<RenderType, ResourceLocation> TEXTURE_CACHE = new IdentityHashMap<>();
	private static boolean textureReflectInit;
	private static Field compositeStateField;
	private static Field textureStateField;
	private static Method cutoutTextureMethod;

	private static boolean instancingUnsupported;
	private static boolean loggedGlError;
	private static boolean loggedEntityRenderError;
	private static boolean loggedBlockRenderError;

	private IronSteelRenderer()
	{
	}

	private static Object2IntOpenHashMap<String> createLocMap()
	{
		Object2IntOpenHashMap<String> map = new Object2IntOpenHashMap<>();
		map.defaultReturnValue(Integer.MIN_VALUE);
		return map;
	}

	//loaded on every resource reload using raw GL programs so Iris does not block custom ShaderInstances
	public static void registerShaders(RegisterShadersEvent event)
	{
		deletePrograms();
		free();
		instancingUnsupported = false;
		loggedGlError = false;
		loggedEntityRenderError = false;
		loggedBlockRenderError = false;
		ResourceProvider provider = event.getResourceProvider();

		try
		{
			lineProgram = loadProgram(provider, LINE_SHADER, "Corner", "TargetPos", "LineMeta");
		}
		catch (Exception e)
		{
			CosmereAPI.logger.error("Metal lines shader failed to load", e);
		}

		try
		{
			blockProgram = loadProgram(provider, BLOCK_SHADER, "Position", "UV0", "EntityMeta");
		}
		catch (Exception e)
		{
			CosmereAPI.logger.error("Metal blocks shader failed to load", e);
		}

		try
		{
			entityMaskProgram = loadProgram(provider, ENTITY_MASK_SHADER, "Position", "UV0", "EntityMeta");
		}
		catch (Exception e)
		{
			CosmereAPI.logger.error("Metal entity mask shader failed to load", e);
		}

		try
		{
			entityProgram = loadProgram(provider, ENTITY_SHADER, "Position");
		}
		catch (Exception e)
		{
			CosmereAPI.logger.error("Metal entities shader failed to load", e);
		}
	}

	private static void deletePrograms()
	{
		if (lineProgram != 0)
		{
			GL20.glDeleteProgram(lineProgram);
			lineProgram = 0;
		}
		if (blockProgram != 0)
		{
			GL20.glDeleteProgram(blockProgram);
			blockProgram = 0;
		}
		if (entityMaskProgram != 0)
		{
			GL20.glDeleteProgram(entityMaskProgram);
			entityMaskProgram = 0;
		}
		if (entityProgram != 0)
		{
			GL20.glDeleteProgram(entityProgram);
			entityProgram = 0;
		}
		LINE_LOCS.clear();
		BLOCK_LOCS.clear();
		ENTITY_MASK_LOCS.clear();
		ENTITY_LOCS.clear();
	}

	private static int loadProgram(ResourceProvider provider, String name, String... attribs) throws IOException
	{
		String vertSrc = readShader(provider, Allomancy.rl("shaders/core/" + name + ".vsh"));
		String fragSrc = readShader(provider, Allomancy.rl("shaders/core/" + name + ".fsh"));
		return linkProgram(name, vertSrc, fragSrc, attribs);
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

	private static int linkProgram(String name, String vertexSrc, String fragmentSrc, String... attribs)
	{
		int vert = 0;
		int frag = 0;
		int prog = 0;
		try
		{
			vert = compileShader(name + ".vsh", GL20.GL_VERTEX_SHADER, vertexSrc);
			frag = compileShader(name + ".fsh", GL20.GL_FRAGMENT_SHADER, fragmentSrc);
			prog = GL20.glCreateProgram();
			if (prog == 0)
			{
				throw new IllegalStateException("glCreateProgram returned 0 for " + name);
			}
			GL20.glAttachShader(prog, vert);
			GL20.glAttachShader(prog, frag);
			for (int i = 0; i < attribs.length; i++)
			{
				GL20.glBindAttribLocation(prog, i, attribs[i]);
			}
			GL20.glLinkProgram(prog);
			if (GL20.glGetProgrami(prog, GL20.GL_LINK_STATUS) == GL11.GL_FALSE)
			{
				String log = GL20.glGetProgramInfoLog(prog, 8192);
				throw new IllegalStateException("Failed to link " + name + ":\n" + log);
			}
			GL20.glDetachShader(prog, vert);
			GL20.glDetachShader(prog, frag);
			int linked = prog;
			prog = 0;
			return linked;
		}
		finally
		{
			if (prog != 0)
			{
				GL20.glDeleteProgram(prog);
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

	//low priority so Iron/Steel visuals composite after MistRenderer at AFTER_LEVEL
	@SubscribeEvent(priority = EventPriority.LOW)
	public static void onRenderLevelStage(RenderLevelStageEvent event)
	{
		if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY)
		{
			prepareEquipmentCapture(event);
		}
		else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL)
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

	public static void free()
	{
		if (!RenderSystem.isOnRenderThread())
		{
			RenderSystem.recordRenderCall(IronSteelRenderer::free);
			return;
		}
		if (lineVao != 0)
		{
			GL30.glDeleteVertexArrays(lineVao);
			lineVao = 0;
		}
		if (lineQuadVbo != 0)
		{
			GL15.glDeleteBuffers(lineQuadVbo);
			lineQuadVbo = 0;
		}
		if (lineInstanceVbo != 0)
		{
			GL15.glDeleteBuffers(lineInstanceVbo);
			lineInstanceVbo = 0;
		}
		lineInstanceBuffer = null;

		if (entityMeshVao != 0)
		{
			GL30.glDeleteVertexArrays(entityMeshVao);
			entityMeshVao = 0;
		}
		if (entityMeshVbo != 0)
		{
			GL15.glDeleteBuffers(entityMeshVbo);
			entityMeshVbo = 0;
		}
		if (fsQuadVao != 0)
		{
			GL30.glDeleteVertexArrays(fsQuadVao);
			fsQuadVao = 0;
		}
		if (fsQuadVbo != 0)
		{
			GL15.glDeleteBuffers(fsQuadVbo);
			fsQuadVbo = 0;
		}
		if (entityMaskTarget != null)
		{
			entityMaskTarget.close();
			entityMaskTarget = null;
		}
		BLOCK_COLLECTOR.clearAll();
		ENTITY_COLLECTOR.clearAll();
		ACTIVE_EQUIPMENT_TARGETS.clear();
		CAPTURED_EQUIPMENT_IDS.clear();
		captureEquipmentActive = false;
		framePrepared = false;
		TEXTURE_CACHE.clear();
	}

	//called from client mixins on ItemInHandRenderer, HumanoidArmorLayer, and HorseArmorLayer
	public static MultiBufferSource wrapEquipmentBuffer(LivingEntity entity, ItemStack stack, MultiBufferSource original)
	{
		if (!captureEquipmentActive
				|| MistIris.renderingShadowPass()
				|| entity == null
				|| stack == null
				|| stack.isEmpty())
		{
			return original;
		}

		EquipmentTarget target = ACTIVE_EQUIPMENT_TARGETS.get(entity.getId());
		if (target == null || !AllomancyIronSteel.containsMetal(stack))
		{
			return original;
		}

		CAPTURED_EQUIPMENT_IDS.add(entity.getId());
		return rt ->
		{
			VertexConsumer extra = ENTITY_COLLECTOR.getBuffer(rt, target.highlighted(), target.distRatio(), ENTITY_BASE_ALPHA);
			if (original == NOOP_BUFFER_SOURCE)
			{
				return extra;
			}
			VertexConsumer orig = original.getBuffer(rt);
			return extra == EntityMeshCollector.NOOP ? orig : VertexMultiConsumer.create(extra, orig);
		};
	}

	private static void prepareEquipmentCapture(RenderLevelStageEvent event)
	{
		if (MistIris.renderingShadowPass())
		{
			return;
		}

		ENTITY_COLLECTOR.reset();
		ACTIVE_EQUIPMENT_TARGETS.clear();
		CAPTURED_EQUIPMENT_IDS.clear();
		captureEquipmentActive = false;
		framePrepared = true;

		if (entityMaskProgram == 0 || entityProgram == 0 || !AllomancyConfigs.CLIENT.drawMetalEntities.get())
		{
			return;
		}

		Minecraft mc = Minecraft.getInstance();
		int range = activeRange(mc);
		if (range <= 0)
		{
			return;
		}

		IronSteelLinesThread.getInstance().setScanRange(range);
		ScanResult scanResult = IronSteelLinesThread.getInstance().requestScanResult();
		if (scanResult.foundEquipmentEntities.isEmpty())
		{
			return;
		}

		Vec3 closestMetalObject = IronSteelLinesThread.getInstance().getClosestMetalObject();
		Vec3 cam = event.getCamera().getPosition();
		float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);

		for (ScanResult.EntityScanResult entry : scanResult.foundEquipmentEntities)
		{
			Entity entity = mc.level.getEntity(entry.entityId());
			if (entity == null || !entity.isAlive())
			{
				continue;
			}
			Vec3 interp = entity.getPosition(partial);
			float distRatio = (float) (interp.distanceTo(cam) / Math.max(range, 0.001F));
			if (distRatio >= 1.0F)
			{
				continue;
			}
			float highlighted = (closestMetalObject != null && entry.scanCentre().equals(closestMetalObject)) ? 1.0F : 0.0F;
			ACTIVE_EQUIPMENT_TARGETS.put(entry.entityId(), new EquipmentTarget(highlighted, distRatio));
		}

		captureEquipmentActive = !ACTIVE_EQUIPMENT_TARGETS.isEmpty();
	}

	private static int activeRange(Minecraft mc)
	{
		if (mc.level == null || mc.player == null || !mc.player.hasData(CosmereAttachmentsRegistry.SPIRITWEB))
		{
			return 0;
		}
		ISpiritweb spiritweb = SpiritwebCapability.get(mc.player).orElse(null);
		if (spiritweb == null)
		{
			return 0;
		}
		AllomancyIronSteel ironAllomancy = (AllomancyIronSteel) AllomancyManifestations.ALLOMANCY_POWERS.get(Metals.MetalType.IRON).get();
		AllomancyIronSteel steelAllomancy = (AllomancyIronSteel) AllomancyManifestations.ALLOMANCY_POWERS.get(Metals.MetalType.STEEL).get();
		if (!spiritweb.hasManifestation(ironAllomancy) && !spiritweb.hasManifestation(steelAllomancy))
		{
			return 0;
		}
		return Math.max(ironAllomancy.getRange(spiritweb), steelAllomancy.getRange(spiritweb));
	}

	private static void render(RenderLevelStageEvent event)
	{
		if (MistIris.renderingShadowPass())
		{
			return;
		}

		captureEquipmentActive = false;

		Minecraft mc = Minecraft.getInstance();
		int range = activeRange(mc);
		if (range <= 0)
		{
			framePrepared = false;
			return;
		}
		ISpiritweb spiritweb = SpiritwebCapability.get(mc.player).orElse(null);
		if (spiritweb == null)
		{
			framePrepared = false;
			return;
		}

		//always keep scan range updated for Iron/Steel push/pull targeting even if visuals are toggled off
		IronSteelLinesThread.getInstance().setScanRange(range);

		boolean drawLines = !instancingUnsupported && lineProgram != 0 && AllomancyConfigs.CLIENT.drawMetalLines.get();
		boolean drawBlocks = blockProgram != 0 && AllomancyConfigs.CLIENT.drawMetalBoxes.get();
		boolean drawEntities = entityMaskProgram != 0 && entityProgram != 0 && AllomancyConfigs.CLIENT.drawMetalEntities.get();
		if (!drawLines && !drawBlocks && !drawEntities)
		{
			framePrepared = false;
			return;
		}

		RenderTarget main = mc.getMainRenderTarget();
		if (main == null || main.width <= 0 || main.height <= 0)
		{
			framePrepared = false;
			return;
		}

		mc.getProfiler().push("cosmere-iron-steel");
		try
		{
			BLOCK_COLLECTOR.reset();
			if (!framePrepared)
			{
				ENTITY_COLLECTOR.reset();
				ACTIVE_EQUIPMENT_TARGETS.clear();
				CAPTURED_EQUIPMENT_IDS.clear();
			}
			framePrepared = false;

			ScanResult scanResult = IronSteelLinesThread.getInstance().requestScanResult();
			Vec3 closestMetalObject = IronSteelLinesThread.getInstance().getClosestMetalObject();

			int lineCount = drawLines ? scanResult.foundEntities.size() + scanResult.clusterResults.size() : 0;
			int blockCount = drawBlocks ? scanResult.foundBlocks.size() : 0;
			int rawEntityCount = drawEntities
					? scanResult.foundFullEntities.size() + scanResult.foundEquipmentEntities.size()
					: 0;
			if (lineCount == 0 && blockCount == 0 && rawEntityCount == 0 && !ENTITY_COLLECTOR.hasPendingOrStored())
			{
				return;
			}

			Vec3 cam = event.getCamera().getPosition();
			float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);

			FloatBuffer lineInstances = lineCount > 0 ? packLineInstances(scanResult, closestMetalObject, cam, lineCount) : null;
			if (blockCount > 0)
			{
				collectBlockMeshes(mc, scanResult, closestMetalObject, cam, range, partial);
			}
			BLOCK_COLLECTOR.finish();
			boolean hasBlockMeshes = BLOCK_COLLECTOR.hasVertices();

			if (drawEntities)
			{
				collectRemainingEntityMeshes(mc, scanResult, closestMetalObject, cam, range, partial);
			}
			else
			{
				ACTIVE_EQUIPMENT_TARGETS.clear();
				CAPTURED_EQUIPMENT_IDS.clear();
			}
			ENTITY_COLLECTOR.finish();
			boolean hasEntityMeshes = ENTITY_COLLECTOR.hasVertices();
			if (lineCount == 0 && !hasBlockMeshes && !hasEntityMeshes)
			{
				return;
			}

			Vec3 originRel = null;
			if (lineCount > 0)
			{
				LivingEntity living = spiritweb.getLiving();
				//a chest point under the eyes, moved with the body when a lashed radiant flies head first
				Vec3 eyes = new Vec3(0, living.getEyeHeight(), 0);
				Vec3 chest = LashPose.posed(living, partial, eyes.add(0, -0.6, 0)).subtract(eyes);
				Vec3 originPoint = RotationHelper.bodyPoint(
						living.getLightProbePosition(partial),
						RotationHelper.bodyRotation(living, partial),
						chest.x, chest.y, chest.z);
				originRel = originPoint.subtract(cam);
			}

			RenderSystem.assertOnRenderThread();
			MistRenderer.ActiveMist activeMist = MistRenderer.activeMist(main.width, main.height);
			Vec3 eyePos = activeMist != null ? activeMist.eye() : Vec3.ZERO;

			GlSnapshot saved = GlSnapshot.take();
			boolean mistVolumesBound = false;
			try
			{
				Matrix4f modelView = event.getModelViewMatrix();
				Matrix4f projection = event.getProjectionMatrix();

				boolean meshBuffersReady = (hasBlockMeshes || hasEntityMeshes) && ensureEntityBuffers();

				boolean maskRendered = false;
				if (meshBuffersReady && hasEntityMeshes && ensureMaskTarget(main.width, main.height))
				{
					renderEntityMask(mc, modelView, projection, eyePos, saved.hasSamplers);
					maskRendered = true;
				}

				boolean instancedReady = lineCount > 0 && ensureInstancedBuffers();

				int targetFbo = saved.drawFbo != 0 ? saved.drawFbo : main.frameBufferId;
				GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, targetFbo);
				GL11.glViewport(0, 0, main.width, main.height);

				GL11.glDisable(GL11.GL_SCISSOR_TEST);
				GL11.glDisable(GL11.GL_STENCIL_TEST);
				GL11.glDisable(GL11.GL_DEPTH_TEST);
				GL11.glDepthMask(false);
				GL11.glDisable(GL11.GL_CULL_FACE);
				GL11.glColorMask(true, true, true, true);

				GL11.glEnable(GL11.GL_BLEND);
				GL20.glBlendEquationSeparate(GL14.GL_FUNC_ADD, GL14.GL_FUNC_ADD);
				GL14.glBlendFuncSeparate(
						GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
						GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);

				if (activeMist != null)
				{
					if (saved.hasSamplers)
					{
						for (int i = 0; i < SAVED_2D_UNITS; i++)
						{
							GL33.glBindSampler(i, 0);
						}
					}
					bind2d(UNIT_MIST, activeMist.mistTexture());
					bind2d(UNIT_DEPTH, activeMist.depthTexture());
					activeMist.volumes().bind();
					mistVolumesBound = true;
				}

				if (meshBuffersReady && hasBlockMeshes)
				{
					renderDirectBlocks(mc, modelView, projection, eyePos, activeMist, saved.hasSamplers);
				}

				if (maskRendered)
				{
					GL13.glActiveTexture(GL13.GL_TEXTURE0);
					GL11.glBindTexture(GL11.GL_TEXTURE_2D, entityMaskTarget.texture);
					if (saved.hasSamplers)
					{
						GL33.glBindSampler(0, 0);
					}

					GL20.glUseProgram(entityProgram);
					setInt(entityProgram, ENTITY_LOCS, "MaskSampler", 0);
					setMistUniforms(entityProgram, ENTITY_LOCS, activeMist, eyePos);

					GL30.glBindVertexArray(fsQuadVao);
					GL11.glDrawArrays(GL11.GL_TRIANGLE_STRIP, 0, 4);
				}

				if (instancedReady && lineCount > 0)
				{
					GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, lineInstanceVbo);
					GL15.glBufferData(GL15.GL_ARRAY_BUFFER, lineInstances, GL15.GL_STREAM_DRAW);

					GL20.glUseProgram(lineProgram);
					float time = (float) ((Util.getMillis() - START) % 100_000_000L / 1000D);
					setMat(lineProgram, LINE_LOCS, "ModelViewMat", modelView);
					setMat(lineProgram, LINE_LOCS, "ProjMat", projection);
					set3(lineProgram, LINE_LOCS, "Origin", originRel);
					set2(lineProgram, LINE_LOCS, "ScreenSize", main.width, main.height);
					set1(lineProgram, LINE_LOCS, "Near", GameRenderer.PROJECTION_Z_NEAR);
					set1(lineProgram, LINE_LOCS, "Range", range);
					set1(lineProgram, LINE_LOCS, "LineWidth", DEFAULT_LINE_WIDTH);
					set1(lineProgram, LINE_LOCS, "Time", time);
					setMistUniforms(lineProgram, LINE_LOCS, activeMist, eyePos);

					GL30.glBindVertexArray(lineVao);
					GL31.glDrawArraysInstanced(GL11.GL_TRIANGLE_STRIP, 0, 4, lineCount);
				}

				checkGlError("render");
			}
			finally
			{
				if (mistVolumesBound)
				{
					activeMist.volumes().unbind();
				}
				saved.restore();
			}
		}
		finally
		{
			mc.getProfiler().pop();
		}
	}

	private static void collectBlockMeshes(
			Minecraft mc,
			ScanResult scanResult,
			Vec3 closestMetalObject,
			Vec3 cam,
			float range,
			float partial)
	{
		Set<BlockPos> targetedBlocks = scanResult.hasTargetedCluster && scanResult.targetedCluster != null
				? new HashSet<>(scanResult.targetedCluster.getBlocks())
				: Collections.emptySet();

		BlockRenderDispatcher blockRenderer = mc.getBlockRenderer();
		PoseStack poseStack = new PoseStack();

		for (BlockPos blockPos : scanResult.foundBlocks)
		{
			BlockState state = mc.level.getBlockState(blockPos);
			if (state.isAir())
			{
				continue;
			}

			double cx = blockPos.getX() + 0.5D - cam.x;
			double cy = blockPos.getY() + 0.5D - cam.y;
			double cz = blockPos.getZ() + 0.5D - cam.z;
			float distRatio = (float) (Math.sqrt(cx * cx + cy * cy + cz * cz) / Math.max(range, 0.001F));
			if (distRatio >= 1.0F)
			{
				continue;
			}

			float highlighted = (closestMetalObject != null
					&& (targetedBlocks.contains(blockPos) || blockPos.getCenter().equals(closestMetalObject)))
					? 1.0F : 0.0F;

			Vec3 offset = state.getOffset(mc.level, blockPos);
			poseStack.pushPose();
			poseStack.translate(
					blockPos.getX() - cam.x + offset.x,
					blockPos.getY() - cam.y + offset.y,
					blockPos.getZ() - cam.z + offset.z);

			BLOCK_COLLECTOR.beginBlock(highlighted, distRatio);

			RenderShape shape = state.getRenderShape();
			if (shape == RenderShape.MODEL)
			{
				BakedModel model = blockRenderer.getBlockModel(state);
				ModelData modelData = mc.level.getModelData(blockPos);
				VertexConsumer consumer = BLOCK_COLLECTOR.getBuffer(RenderType.cutout());
				//renderModel skips neighbor face-culling (so buried metal blocks stay visible) and skips AO/light sampling
				blockRenderer.getModelRenderer().renderModel(
						poseStack.last(),
						consumer,
						state,
						model,
						1F, 1F, 1F,
						LightTexture.FULL_BRIGHT,
						OverlayTexture.NO_OVERLAY,
						modelData,
						null);
			}

			if (state.hasBlockEntity())
			{
				BlockEntity be = mc.level.getBlockEntity(blockPos);
				if (be != null && (shape == RenderShape.ENTITYBLOCK_ANIMATED || be instanceof BellBlockEntity))
				{
					try
					{
						mc.getBlockEntityRenderDispatcher().render(be, partial, poseStack, BLOCK_COLLECTOR);
					}
					catch (Exception e)
					{
						if (!loggedBlockRenderError)
						{
							loggedBlockRenderError = true;
							CosmereAPI.logger.warn("Failed to capture metal block entity geometry for highlight", e);
						}
					}
				}
			}

			poseStack.popPose();
		}
	}

	private static void collectRemainingEntityMeshes(
			Minecraft mc,
			ScanResult scanResult,
			Vec3 closestMetalObject,
			Vec3 cam,
			float range,
			float partial)
	{
		PoseStack poseStack = new PoseStack();

		//1. Whole-metal entities (dropped metal items, iron golems, minecarts, coins)
		captureEquipmentActive = false;
		for (ScanResult.EntityScanResult entry : scanResult.foundFullEntities)
		{
			Entity entity = mc.level.getEntity(entry.entityId());
			if (entity == null || !entity.isAlive())
			{
				continue;
			}

			Vec3 interp = entity.getPosition(partial);
			double rx = interp.x - cam.x;
			double ry = interp.y - cam.y;
			double rz = interp.z - cam.z;
			float distRatio = (float) (Math.sqrt(rx * rx + ry * ry + rz * rz) / Math.max(range, 0.001F));
			if (distRatio >= 1.0F)
			{
				continue;
			}

			float highlighted = (closestMetalObject != null && entry.scanCentre().equals(closestMetalObject)) ? 1.0F : 0.0F;
			EntityRenderer<? super Entity> renderer = mc.getEntityRenderDispatcher().getRenderer(entity);
			if (renderer == null)
			{
				continue;
			}

			float yaw = Mth.lerp(partial, entity.yRotO, entity.getYRot());
			poseStack.pushPose();
			poseStack.translate(rx, ry, rz);
			ENTITY_COLLECTOR.beginEntity(highlighted, distRatio);
			try
			{
				renderer.render(entity, yaw, partial, poseStack, ENTITY_COLLECTOR, LightTexture.FULL_BRIGHT);
			}
			catch (Exception e)
			{
				if (!loggedEntityRenderError)
				{
					loggedEntityRenderError = true;
					CosmereAPI.logger.warn("Failed to capture metal entity geometry for highlight", e);
				}
			}
			finally
			{
				poseStack.popPose();
			}
		}

		//2. Occluded/behind-wall mobs carrying metal gear that were skipped during the main entity pass
		for (ScanResult.EntityScanResult entry : scanResult.foundEquipmentEntities)
		{
			if (CAPTURED_EQUIPMENT_IDS.contains(entry.entityId()))
			{
				continue;
			}
			Entity entity = mc.level.getEntity(entry.entityId());
			if (entity == null || !entity.isAlive())
			{
				continue;
			}

			Vec3 interp = entity.getPosition(partial);
			double rx = interp.x - cam.x;
			double ry = interp.y - cam.y;
			double rz = interp.z - cam.z;
			float distRatio = (float) (Math.sqrt(rx * rx + ry * ry + rz * rz) / Math.max(range, 0.001F));
			if (distRatio >= 1.0F)
			{
				continue;
			}

			float highlighted = (closestMetalObject != null && entry.scanCentre().equals(closestMetalObject)) ? 1.0F : 0.0F;
			EntityRenderer<? super Entity> renderer = mc.getEntityRenderDispatcher().getRenderer(entity);
			if (renderer == null)
			{
				continue;
			}

			ACTIVE_EQUIPMENT_TARGETS.put(entry.entityId(), new EquipmentTarget(highlighted, distRatio));
			float yaw = Mth.lerp(partial, entity.yRotO, entity.getYRot());
			poseStack.pushPose();
			poseStack.translate(rx, ry, rz);
			captureEquipmentActive = true;
			try
			{
				//body vertices go to NOOP_BUFFER_SOURCE; mixins intercept only metal held items and armor
				renderer.render(entity, yaw, partial, poseStack, NOOP_BUFFER_SOURCE, LightTexture.FULL_BRIGHT);
			}
			catch (Exception e)
			{
				if (!loggedEntityRenderError)
				{
					loggedEntityRenderError = true;
					CosmereAPI.logger.warn("Failed to capture occluded metal equipment geometry for highlight", e);
				}
			}
			finally
			{
				captureEquipmentActive = false;
				poseStack.popPose();
			}
		}

		ACTIVE_EQUIPMENT_TARGETS.clear();
		CAPTURED_EQUIPMENT_IDS.clear();
	}

	private static void renderDirectBlocks(
			Minecraft mc,
			Matrix4f modelView,
			Matrix4f projection,
			Vec3 eyePos,
			MistRenderer.ActiveMist activeMist,
			boolean hasSamplers)
	{
		GL20.glUseProgram(blockProgram);
		setMat(blockProgram, BLOCK_LOCS, "ModelViewMat", modelView);
		setMat(blockProgram, BLOCK_LOCS, "ProjMat", projection);
		setInt(blockProgram, BLOCK_LOCS, "Sampler0", 0);
		setMistUniforms(blockProgram, BLOCK_LOCS, activeMist, eyePos);

		GL13.glActiveTexture(GL13.GL_TEXTURE0);
		if (hasSamplers)
		{
			GL33.glBindSampler(0, 0);
		}

		GL30.glBindVertexArray(entityMeshVao);
		for (Map.Entry<ResourceLocation, EntityBatch> e : BLOCK_COLLECTOR.batches.entrySet())
		{
			EntityBatch batch = e.getValue();
			if (batch.vertexCount == 0)
			{
				continue;
			}
			int texId = mc.getTextureManager().getTexture(e.getKey()).getId();
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, texId);
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, entityMeshVbo);
			GL15.glBufferData(GL15.GL_ARRAY_BUFFER, batch.buffer, GL15.GL_STREAM_DRAW);
			GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, batch.vertexCount);
		}
	}

	private static void renderEntityMask(Minecraft mc, Matrix4f modelView, Matrix4f projection, Vec3 eyePos, boolean hasSamplers)
	{
		GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, entityMaskTarget.fbo);
		GL11.glViewport(0, 0, entityMaskTarget.width, entityMaskTarget.height);

		GL11.glDisable(GL11.GL_SCISSOR_TEST);
		GL11.glDisable(GL11.GL_STENCIL_TEST);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glColorMask(true, true, true, true);
		GL11.glEnable(GL11.GL_DEPTH_TEST);
		GL11.glDepthMask(true);
		GL11.glDepthFunc(GL11.GL_LESS);

		clearMaskPreserving();

		GL20.glUseProgram(entityMaskProgram);
		setMat(entityMaskProgram, ENTITY_MASK_LOCS, "ModelViewMat", modelView);
		setMat(entityMaskProgram, ENTITY_MASK_LOCS, "ProjMat", projection);
		set3(entityMaskProgram, ENTITY_MASK_LOCS, "Eye", eyePos);
		setInt(entityMaskProgram, ENTITY_MASK_LOCS, "Sampler0", 0);

		GL13.glActiveTexture(GL13.GL_TEXTURE0);
		if (hasSamplers)
		{
			GL33.glBindSampler(0, 0);
		}

		GL30.glBindVertexArray(entityMeshVao);
		for (Map.Entry<ResourceLocation, EntityBatch> e : ENTITY_COLLECTOR.batches.entrySet())
		{
			EntityBatch batch = e.getValue();
			if (batch.vertexCount == 0)
			{
				continue;
			}
			int texId = mc.getTextureManager().getTexture(e.getKey()).getId();
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, texId);
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, entityMeshVbo);
			GL15.glBufferData(GL15.GL_ARRAY_BUFFER, batch.buffer, GL15.GL_STREAM_DRAW);
			GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, batch.vertexCount);
		}
	}

	private static void clearMaskPreserving()
	{
		try (MemoryStack stack = MemoryStack.stackPush())
		{
			FloatBuffer prevColor = stack.mallocFloat(4);
			DoubleBuffer prevDepth = stack.mallocDouble(1);
			GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, prevColor);
			GL11.glGetDoublev(GL11.GL_DEPTH_CLEAR_VALUE, prevDepth);
			GL11.glClearColor(0F, 0F, 0F, 0F);
			GL11.glClearDepth(1.0);
			GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
			GL11.glClearColor(prevColor.get(0), prevColor.get(1), prevColor.get(2), prevColor.get(3));
			GL11.glClearDepth(prevDepth.get(0));
		}
	}

	private static FloatBuffer packLineInstances(ScanResult scanResult, Vec3 closestMetalObject, Vec3 cam, int totalLines)
	{
		int requiredFloats = totalLines * FLOATS_PER_LINE;
		if (lineInstanceBuffer == null || lineInstanceBuffer.capacity() < requiredFloats)
		{
			int cap = Math.max(INITIAL_CAPACITY * FLOATS_PER_LINE, Integer.highestOneBit(requiredFloats) << 1);
			lineInstanceBuffer = BufferUtils.createFloatBuffer(cap);
		}
		lineInstanceBuffer.clear();

		for (Vec3 endPos : scanResult.foundEntities)
		{
			boolean isHighlighted = closestMetalObject != null && endPos.equals(closestMetalObject);
			lineInstanceBuffer.put((float) (endPos.x - cam.x))
					.put((float) (endPos.y - cam.y))
					.put((float) (endPos.z - cam.z))
					.put(isHighlighted ? 1F : 0F)
					.put(1F);
		}

		for (BlockScanResult cluster : scanResult.clusterResults)
		{
			Vec3 endPos = cluster.getPosition();
			boolean isHighlighted = closestMetalObject != null && endPos.equals(closestMetalObject);
			float weight = Math.max(1, cluster.getBlocks().size());
			lineInstanceBuffer.put((float) (endPos.x - cam.x))
					.put((float) (endPos.y - cam.y))
					.put((float) (endPos.z - cam.z))
					.put(isHighlighted ? 1F : 0F)
					.put(weight);
		}

		lineInstanceBuffer.flip();
		return lineInstanceBuffer;
	}

	private static boolean ensureMaskTarget(int width, int height)
	{
		if (entityMaskTarget != null && (entityMaskTarget.width != width || entityMaskTarget.height != height))
		{
			entityMaskTarget.close();
			entityMaskTarget = null;
		}
		if (entityMaskTarget == null)
		{
			entityMaskTarget = new EntityMaskTarget(width, height);
		}
		return entityMaskTarget.complete;
	}

	private static boolean ensureEntityBuffers()
	{
		if (entityMeshVao == 0)
		{
			entityMeshVao = GL30.glGenVertexArrays();
			entityMeshVbo = GL15.glGenBuffers();
			GL30.glBindVertexArray(entityMeshVao);
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, entityMeshVbo);
			GL20.glEnableVertexAttribArray(0);
			GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, ENTITY_VERTEX_STRIDE_BYTES, 0L);
			GL20.glEnableVertexAttribArray(1);
			GL20.glVertexAttribPointer(1, 2, GL11.GL_FLOAT, false, ENTITY_VERTEX_STRIDE_BYTES, 3L * Float.BYTES);
			GL20.glEnableVertexAttribArray(2);
			GL20.glVertexAttribPointer(2, 3, GL11.GL_FLOAT, false, ENTITY_VERTEX_STRIDE_BYTES, 5L * Float.BYTES);
		}

		if (fsQuadVao == 0)
		{
			fsQuadVao = GL30.glGenVertexArrays();
			fsQuadVbo = GL15.glGenBuffers();
			GL30.glBindVertexArray(fsQuadVao);
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, fsQuadVbo);
			try (MemoryStack stack = MemoryStack.stackPush())
			{
				FloatBuffer verts = stack.floats(
						0F, 0F,
						1F, 0F,
						0F, 1F,
						1F, 1F);
				GL15.glBufferData(GL15.GL_ARRAY_BUFFER, verts, GL15.GL_STATIC_DRAW);
			}
			GL20.glEnableVertexAttribArray(0);
			GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 0, 0L);
		}

		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
		GL30.glBindVertexArray(0);
		return true;
	}

	private static boolean ensureInstancedBuffers()
	{
		if (lineVao != 0)
		{
			return true;
		}
		boolean hasGl33 = GL.getCapabilities().OpenGL33;
		boolean hasArb = GL.getCapabilities().GL_ARB_instanced_arrays;
		if (!hasGl33 && !hasArb)
		{
			instancingUnsupported = true;
			CosmereAPI.logger.warn("Instanced arrays not supported by OpenGL driver; skipping instanced Iron/Steel shaders");
			return false;
		}

		initLineBuffers(hasGl33);

		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
		GL30.glBindVertexArray(0);
		return true;
	}

	private static void initLineBuffers(boolean hasGl33)
	{
		lineVao = GL30.glGenVertexArrays();
		lineQuadVbo = GL15.glGenBuffers();
		lineInstanceVbo = GL15.glGenBuffers();

		GL30.glBindVertexArray(lineVao);

		//static unit quad: (u along line, side across line)
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, lineQuadVbo);
		try (MemoryStack stack = MemoryStack.stackPush())
		{
			FloatBuffer verts = stack.floats(
					0F, -1F,
					0F, 1F,
					1F, -1F,
					1F, 1F);
			GL15.glBufferData(GL15.GL_ARRAY_BUFFER, verts, GL15.GL_STATIC_DRAW);
		}
		GL20.glEnableVertexAttribArray(0);
		GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 0, 0L);

		//dynamic per-instance buffer: TargetPos (vec3) + LineMeta (vec2)
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, lineInstanceVbo);
		GL20.glEnableVertexAttribArray(1);
		GL20.glVertexAttribPointer(1, 3, GL11.GL_FLOAT, false, LINE_STRIDE_BYTES, 0L);
		GL20.glEnableVertexAttribArray(2);
		GL20.glVertexAttribPointer(2, 2, GL11.GL_FLOAT, false, LINE_STRIDE_BYTES, 3L * Float.BYTES);

		setDivisor(hasGl33, 1, 1);
		setDivisor(hasGl33, 2, 1);
	}

	private static void setDivisor(boolean hasGl33, int index, int divisor)
	{
		if (hasGl33)
		{
			GL33.glVertexAttribDivisor(index, divisor);
		}
		else
		{
			ARBInstancedArrays.glVertexAttribDivisorARB(index, divisor);
		}
	}

	private static boolean isGlint(RenderType rt)
	{
		return rt == RenderType.glint()
				|| rt == RenderType.glintTranslucent()
				|| rt == RenderType.entityGlint()
				|| rt == RenderType.entityGlintDirect()
				|| rt == RenderType.armorEntityGlint();
	}

	private static ResourceLocation resolveTexture(RenderType rt)
	{
		ResourceLocation cached = TEXTURE_CACHE.get(rt);
		if (cached != null)
		{
			return cached;
		}

		ResourceLocation resolved = InventoryMenu.BLOCK_ATLAS;
		if (rt != Sheets.cutoutBlockSheet()
				&& rt != Sheets.solidBlockSheet()
				&& rt != Sheets.translucentCullBlockSheet()
				&& rt != Sheets.translucentItemSheet()
				&& rt != RenderType.cutout()
				&& rt != RenderType.cutoutMipped()
				&& rt != RenderType.solid()
				&& rt != RenderType.translucent())
		{
			ResourceLocation reflected = extractTextureLocation(rt);
			if (reflected != null)
			{
				resolved = reflected;
			}
		}

		TEXTURE_CACHE.put(rt, resolved);
		return resolved;
	}

	@SuppressWarnings("unchecked")
	private static ResourceLocation extractTextureLocation(RenderType rt)
	{
		try
		{
			if (!textureReflectInit)
			{
				textureReflectInit = true;
				Class<?> compositeType = Class.forName("net.minecraft.client.renderer.RenderType$CompositeRenderType");
				compositeStateField = compositeType.getDeclaredField("state");
				compositeStateField.setAccessible(true);
				textureStateField = RenderType.CompositeState.class.getDeclaredField("textureState");
				textureStateField.setAccessible(true);
				cutoutTextureMethod = RenderStateShard.EmptyTextureStateShard.class.getDeclaredMethod("cutoutTexture");
				cutoutTextureMethod.setAccessible(true);
			}
			if (compositeStateField != null && compositeStateField.getDeclaringClass().isInstance(rt))
			{
				Object state = compositeStateField.get(rt);
				Object texShard = textureStateField.get(state);
				Optional<ResourceLocation> opt = (Optional<ResourceLocation>) cutoutTextureMethod.invoke(texShard);
				if (opt != null && opt.isPresent())
				{
					return opt.get();
				}
			}
		}
		catch (ReflectiveOperationException | RuntimeException ignored)
		{
			//fall back to block atlas
		}
		return null;
	}

	private static void checkGlError(String stage)
	{
		int err = GL11.glGetError();
		if (err != GL11.GL_NO_ERROR && !loggedGlError)
		{
			loggedGlError = true;
			CosmereAPI.logger.warn("OpenGL error 0x{} during Iron/Steel {}", Integer.toHexString(err), stage);
		}
	}

	private static void bind2d(int unit, int texture)
	{
		GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
	}

	private static void setMistUniforms(
			int prog,
			Object2IntOpenHashMap<String> locs,
			MistRenderer.ActiveMist activeMist,
			Vec3 eyePos)
	{
		setInt(prog, locs, "MistActive", activeMist != null ? 1 : 0);
		set3(prog, locs, "Eye", eyePos);

		//always bind distinct texture units so 2D and 3D samplers never collide on unit 0 (GL_INVALID_OPERATION)
		setInt(prog, locs, "MistSampler", UNIT_MIST);
		setInt(prog, locs, "DepthSampler", UNIT_DEPTH);
		setInt(prog, locs, "OpenSkySampler", MistVolumes.UNIT_OPEN_SKY);
		setInt(prog, locs, "RegionalSampler", MistVolumes.UNIT_REGIONAL);
		setInt(prog, locs, "OpennessSampler", MistVolumes.UNIT_OPENNESS);
		setInt(prog, locs, "LightSampler", MistVolumes.UNIT_BLOCK_LIGHT);
		setInt(prog, locs, "NoiseSampler", MistVolumes.UNIT_NOISE);
		setInt(prog, locs, "FarSampler", MistVolumes.UNIT_FAR);

		if (activeMist != null)
		{
			setMat(prog, locs, "InvViewProj", activeMist.invViewProj());
			set3(prog, locs, "CamWorld", activeMist.camWorld());
			set2(prog, locs, "FullSize", activeMist.fullWidth(), activeMist.fullHeight());
			set2(prog, locs, "LowSize", activeMist.lowWidth(), activeMist.lowHeight());
			set1(prog, locs, "Scale", activeMist.scale());

			set2(prog, locs, "SkyOrigin", activeMist.skyOriginX(), activeMist.skyOriginZ());
			set2(prog, locs, "FarOrigin", activeMist.farOriginX(), activeMist.farOriginZ());
			set3(prog, locs, "OpenOrigin", activeMist.openOrigin());
			set3(prog, locs, "LightOrigin", activeMist.lightOrigin());
			set3(prog, locs, "OpenRing", activeMist.openRing());
			set3(prog, locs, "LightRing", activeMist.lightRing());

			set1(prog, locs, "MistTime", activeMist.time());
			set1(prog, locs, "Sigma", activeMist.sigma());
			set1(prog, locs, "MaxEnd", activeMist.maxEnd());
			set1(prog, locs, "Rise", activeMist.rise());
			set1(prog, locs, "Amount", activeMist.amount());
			set1(prog, locs, "GroundFade", activeMist.groundFade());
			set1(prog, locs, "Tin", activeMist.tin());
			set1(prog, locs, "Bright", activeMist.bright());

			int swirlLoc = loc(prog, locs, "Swirl");
			if (swirlLoc >= 0)
			{
				GL20.glUniform4fv(swirlLoc, activeMist.swirl().duplicate());
			}
			setInt(prog, locs, "SwirlCount", activeMist.swirlCount());

			int shunLoc = loc(prog, locs, "Shun");
			if (shunLoc >= 0)
			{
				GL20.glUniform4fv(shunLoc, activeMist.shun().duplicate());
			}
			setInt(prog, locs, "ShunCount", activeMist.shunCount());
		}
	}

	private static int loc(int prog, Object2IntOpenHashMap<String> cache, String name)
	{
		int l = cache.getInt(name);
		if (l == Integer.MIN_VALUE)
		{
			l = GL20.glGetUniformLocation(prog, name);
			cache.put(name, l);
		}
		return l;
	}

	private static void setInt(int prog, Object2IntOpenHashMap<String> c, String name, int v)
	{
		int l = loc(prog, c, name);
		if (l >= 0)
		{
			GL20.glUniform1i(l, v);
		}
	}

	private static void set1(int prog, Object2IntOpenHashMap<String> c, String name, float v)
	{
		int l = loc(prog, c, name);
		if (l >= 0)
		{
			GL20.glUniform1f(l, v);
		}
	}

	private static void set2(int prog, Object2IntOpenHashMap<String> c, String name, float x, float y)
	{
		int l = loc(prog, c, name);
		if (l >= 0)
		{
			GL20.glUniform2f(l, x, y);
		}
	}

	private static void set3(int prog, Object2IntOpenHashMap<String> c, String name, Vec3 v)
	{
		int l = loc(prog, c, name);
		if (l >= 0)
		{
			GL20.glUniform3f(l, (float) v.x, (float) v.y, (float) v.z);
		}
	}

	private static void setMat(int prog, Object2IntOpenHashMap<String> c, String name, Matrix4f m)
	{
		int l = loc(prog, c, name);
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

	private record EquipmentTarget(float highlighted, float distRatio)
	{
	}

	//offscreen RGBA16F mask (R=baseAlpha, G=highlighted, B=distRatio, A=fragDist) + depth renderbuffer for exact entity silhouettes
	private static final class EntityMaskTarget
	{
		final int width;
		final int height;
		final int texture;
		final int depthRbo;
		final int fbo;
		final boolean complete;

		EntityMaskTarget(int width, int height)
		{
			this.width = width;
			this.height = height;

			GL13.glActiveTexture(GL13.GL_TEXTURE0);
			texture = GL11.glGenTextures();
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
			GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F,
					width, height, 0, GL11.GL_RGBA, GL11.GL_FLOAT, (FloatBuffer) null);
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);

			depthRbo = GL30.glGenRenderbuffers();
			GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, depthRbo);
			GL30.glRenderbufferStorage(GL30.GL_RENDERBUFFER, GL14.GL_DEPTH_COMPONENT24, width, height);
			GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, 0);

			fbo = GL30.glGenFramebuffers();
			GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, fbo);
			GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER,
					GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
			GL30.glFramebufferRenderbuffer(GL30.GL_DRAW_FRAMEBUFFER,
					GL30.GL_DEPTH_ATTACHMENT, GL30.GL_RENDERBUFFER, depthRbo);
			GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
			int status = GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER);
			complete = status == GL30.GL_FRAMEBUFFER_COMPLETE;
			if (!complete)
			{
				CosmereAPI.logger.error("Metal entity mask target incomplete, status 0x{}", Integer.toHexString(status));
			}
		}

		void close()
		{
			GL30.glDeleteFramebuffers(fbo);
			GL30.glDeleteRenderbuffers(depthRbo);
			GL11.glDeleteTextures(texture);
		}
	}

	//captures item/entity triangles grouped by texture without touching vanilla RenderType state
	private static final class EntityMeshCollector implements MultiBufferSource
	{
		private static final VertexConsumer NOOP = new VertexConsumer()
		{
			@Override
			public VertexConsumer addVertex(float x, float y, float z)
			{
				return this;
			}

			@Override
			public VertexConsumer setColor(int r, int g, int b, int a)
			{
				return this;
			}

			@Override
			public VertexConsumer setUv(float u, float v)
			{
				return this;
			}

			@Override
			public VertexConsumer setUv1(int u, int v)
			{
				return this;
			}

			@Override
			public VertexConsumer setUv2(int u, int v)
			{
				return this;
			}

			@Override
			public VertexConsumer setNormal(float nx, float ny, float nz)
			{
				return this;
			}
		};

		final Map<ResourceLocation, EntityBatch> batches = new HashMap<>();
		private float curHighlighted;
		private float curDistRatio;
		private float curBaseAlpha = ENTITY_BASE_ALPHA;
		private int totalVertices;

		void reset()
		{
			totalVertices = 0;
			for (EntityBatch batch : batches.values())
			{
				batch.reset();
			}
		}

		void clearAll()
		{
			batches.clear();
			totalVertices = 0;
		}

		void beginBlock(float highlighted, float distRatio)
		{
			curHighlighted = highlighted;
			curDistRatio = distRatio;
			curBaseAlpha = BLOCK_BASE_ALPHA;
		}

		void beginEntity(float highlighted, float distRatio)
		{
			curHighlighted = highlighted;
			curDistRatio = distRatio;
			curBaseAlpha = ENTITY_BASE_ALPHA;
		}

		void finish()
		{
			totalVertices = 0;
			for (EntityBatch batch : batches.values())
			{
				batch.finish();
				totalVertices += batch.vertexCount;
			}
		}

		boolean hasVertices()
		{
			return totalVertices > 0;
		}

		boolean hasPendingOrStored()
		{
			for (EntityBatch batch : batches.values())
			{
				if (batch.vertexCount > 0 || batch.hasPending || batch.staged > 0)
				{
					return true;
				}
			}
			return false;
		}

		@Override
		public VertexConsumer getBuffer(RenderType rt)
		{
			return getBuffer(rt, curHighlighted, curDistRatio, curBaseAlpha);
		}

		VertexConsumer getBuffer(RenderType rt, float highlighted, float distRatio, float baseAlpha)
		{
			VertexFormat.Mode mode = rt.mode();
			if (isGlint(rt) || (mode != VertexFormat.Mode.QUADS && mode != VertexFormat.Mode.TRIANGLES))
			{
				return NOOP;
			}
			ResourceLocation tex = resolveTexture(rt);
			EntityBatch batch = batches.computeIfAbsent(tex, k -> new EntityBatch());
			batch.prepare(mode == VertexFormat.Mode.QUADS, highlighted, distRatio, baseAlpha);
			return batch;
		}
	}

	private static final class EntityBatch implements VertexConsumer
	{
		private static final int INITIAL_VERTS = 256;

		FloatBuffer buffer = BufferUtils.createFloatBuffer(INITIAL_VERTS * FLOATS_PER_ENTITY_VERTEX);
		int vertexCount;

		private boolean isQuads = true;
		private float curHighlighted;
		private float curDistRatio;
		private float curBaseAlpha = ENTITY_BASE_ALPHA;

		private boolean hasPending;
		private float px, py, pz, pu, pv, ph, pd, pa;

		private final float[] qx = new float[4];
		private final float[] qy = new float[4];
		private final float[] qz = new float[4];
		private final float[] qu = new float[4];
		private final float[] qv = new float[4];
		private final float[] qh = new float[4];
		private final float[] qd = new float[4];
		private final float[] qa = new float[4];
		private int staged;

		void reset()
		{
			buffer.clear();
			vertexCount = 0;
			hasPending = false;
			staged = 0;
		}

		void prepare(boolean quads, float highlighted, float distRatio, float baseAlpha)
		{
			if (hasPending)
			{
				commitPending();
			}
			if (this.isQuads != quads)
			{
				staged = 0;
				this.isQuads = quads;
			}
			this.curHighlighted = highlighted;
			this.curDistRatio = distRatio;
			this.curBaseAlpha = baseAlpha;
		}

		void finish()
		{
			if (hasPending)
			{
				commitPending();
			}
			staged = 0;
			buffer.flip();
		}

		@Override
		public VertexConsumer addVertex(float x, float y, float z)
		{
			if (hasPending)
			{
				commitPending();
			}
			px = x;
			py = y;
			pz = z;
			pu = 0F;
			pv = 0F;
			ph = curHighlighted;
			pd = curDistRatio;
			pa = curBaseAlpha;
			hasPending = true;
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a)
		{
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v)
		{
			pu = u;
			pv = v;
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v)
		{
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v)
		{
			return this;
		}

		@Override
		public VertexConsumer setNormal(float nx, float ny, float nz)
		{
			return this;
		}

		private void commitPending()
		{
			hasPending = false;
			int i = staged++;
			qx[i] = px;
			qy[i] = py;
			qz[i] = pz;
			qu[i] = pu;
			qv[i] = pv;
			qh[i] = ph;
			qd[i] = pd;
			qa[i] = pa;

			if (isQuads && staged == 4)
			{
				emitTriangle(0, 1, 2);
				emitTriangle(0, 2, 3);
				staged = 0;
			}
			else if (!isQuads && staged == 3)
			{
				emitTriangle(0, 1, 2);
				staged = 0;
			}
		}

		private void emitTriangle(int a, int b, int c)
		{
			ensureCapacity(3 * FLOATS_PER_ENTITY_VERTEX);
			putStaged(a);
			putStaged(b);
			putStaged(c);
			vertexCount += 3;
		}

		private void putStaged(int idx)
		{
			buffer.put(qx[idx]).put(qy[idx]).put(qz[idx])
					.put(qu[idx]).put(qv[idx])
					.put(qh[idx]).put(qd[idx]).put(qa[idx]);
		}

		private void ensureCapacity(int additionalFloats)
		{
			if (buffer.remaining() >= additionalFloats)
			{
				return;
			}
			int needed = buffer.position() + additionalFloats;
			int newCap = Math.max(buffer.capacity() * 2, Integer.highestOneBit(needed) << 1);
			FloatBuffer grown = BufferUtils.createFloatBuffer(newCap);
			buffer.flip();
			grown.put(buffer);
			buffer = grown;
		}
	}

	//save and restore touched GL state so GlStateManager and Iris caches remain consistent
	private record GlSnapshot(
			boolean blend, int srcRgb, int dstRgb, int srcAlpha, int dstAlpha, int blendEqRgb, int blendEqAlpha,
			boolean depthTest, boolean depthMask, int depthFunc,
			boolean cull, boolean scissor, boolean stencil,
			boolean colorMaskR, boolean colorMaskG, boolean colorMaskB, boolean colorMaskA,
			int[] viewport, int drawFbo,
			int program, int vao, int vbo,
			int activeTexture, int[] tex2d, int[] tex3d, boolean hasSamplers, int[] samplers)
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
					GL11.glGetInteger(GL11.GL_DEPTH_FUNC),
					GL11.glIsEnabled(GL11.GL_CULL_FACE),
					GL11.glIsEnabled(GL11.GL_SCISSOR_TEST),
					GL11.glIsEnabled(GL11.GL_STENCIL_TEST),
					maskR, maskG, maskB, maskA,
					viewport,
					GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING),
					GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM),
					GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING),
					GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING),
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
			GL11.glDepthFunc(depthFunc);
			setEnabled(GL11.GL_CULL_FACE, cull);
			setEnabled(GL11.GL_SCISSOR_TEST, scissor);
			setEnabled(GL11.GL_STENCIL_TEST, stencil);
			GL11.glColorMask(colorMaskR, colorMaskG, colorMaskB, colorMaskA);
			GL11.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
			GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFbo);
			GL20.glUseProgram(program);
			GL30.glBindVertexArray(vao);
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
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
