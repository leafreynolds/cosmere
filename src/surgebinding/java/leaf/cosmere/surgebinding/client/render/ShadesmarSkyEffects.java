package leaf.cosmere.surgebinding.client.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.capabilities.world.IRoshar;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.RosharTime;
import leaf.cosmere.surgebinding.common.highstorm.ShadesmarStorm;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.stream.IntStream;

// black sky, a small white sun fixed on the horizon,
// the clouds streak into the distance and change colour in a highstorm
@EventBusSubscriber(modid = Surgebinding.MODID, value = Dist.CLIENT)
public class ShadesmarSkyEffects extends DimensionSpecialEffects
{
	private static final float DIST = 100;
	//due west, a little over the horizon
	private static final Vector3f SUN = new Vector3f(-1, 0.05f, 0).normalize();
	private static final float SUN_SIZE = 3;
	private static final float GLOW_SIZE = 18;
	private static final int GLOW_SIDES = 16;

	private static final int STREAKS = 14;
	private static final int SEGMENTS = 8;
	//streaks start behind and around the viewer
	private static final float BACK = 45;
	private static final float OUT = 70;
	//and close in on the sun
	private static final float END_OUT = 2.5f;
	private static final float BASE_ALPHA = 0.32f;

	//highstorm colour pulse
	private static final float BEAT = 32;

	private record Streak(float roll, float width, float shade)
	{
	}

	//fixed for every viewer, no wind moves them
	private static final List<Streak> CLOUDS = streaks();

	public ShadesmarSkyEffects()
	{
		super(Float.NaN, false, SkyType.NONE, true, false);
	}

	@SubscribeEvent
	public static void register(RegisterDimensionSpecialEffectsEvent event)
	{
		event.register(Surgebinding.rl("shadesmar"), new ShadesmarSkyEffects());
	}

	private static List<Streak> streaks()
	{
		final RandomSource rng = RandomSource.create(0x5AADE5L);
		return IntStream.range(0, STREAKS)
				.mapToObj(i -> new Streak(
						//upper half round the sun's axis, a few low ones near the horizon
						(i + rng.nextFloat() * 0.6f - 0.3f) / (STREAKS - 1) * 200 - 100,
						3 + rng.nextFloat() * 6,
						0.6f + rng.nextFloat() * 0.4f))
				.toList();
	}

	@Override
	public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness)
	{
		return Vec3.ZERO;
	}

	@Override
	public boolean isFoggyAt(int x, int z)
	{
		return false;
	}

	@Override
	public float[] getSunriseColor(float timeOfDay, float partialTicks)
	{
		return null;
	}

	@Override
	public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix,
	                         Camera camera, Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog)
	{
		setupFog.run();
		final FogType fluid = camera.getFluidInCamera();
		if (isFoggy || fluid == FogType.LAVA || fluid == FogType.POWDER_SNOW)
		{
			return true;
		}
		final Matrix4f pose = new Matrix4f(modelViewMatrix);
		final float time = ticks + partialTick;
		final float storm = storm(level, partialTick, camera.getPosition().x);

		RenderSystem.depthMask(false);
		RenderSystem.enableBlend();
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.setShaderColor(1, 1, 1, 1);
		RenderSystem.defaultBlendFunc();
		clouds(pose, time, storm);
		//sun glow
		RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
				GlStateManager.DestFactor.ONE,
				GlStateManager.SourceFactor.ONE,
				GlStateManager.DestFactor.ZERO);
		sun(pose);
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableBlend();
		RenderSystem.depthMask(true);
		return true;
	}

	//roshar's storm over this x\
	private static float storm(ClientLevel level, float partialTick, double camX)
	{
		final IRoshar roshar = RosharCapability.sky(level).orElse(null);
		if (roshar == null)
		{
			return 0;
		}
		final double ticks = level.getDayTime() + partialTick * RosharTime.VANILLA_PER_TICK;
		final double day = ticks / RosharTime.VANILLA_TICKS_PER_DAY + roshar.stormOffsetDays();
		return ShadesmarStorm.shimmer(roshar.schedule(), day, camX);
	}

	private static void sun(Matrix4f pose)
	{
		final Vector3f c = new Vector3f(SUN).mul(DIST);
		final Vector3f side = new Vector3f(SUN).cross(0, 1, 0).normalize();
		final Vector3f up = new Vector3f(side).cross(SUN).normalize();

		final Tesselator tess = Tesselator.getInstance();
		BufferBuilder fan = tess.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
		fan.addVertex(pose, c.x, c.y, c.z).setColor(0.9f, 0.92f, 1f, 0.35f);
		for (int i = 0; i <= GLOW_SIDES; i++)
		{
			final float a = i * Mth.TWO_PI / GLOW_SIDES;
			final float s = Mth.sin(a) * GLOW_SIZE;
			final float u = Mth.cos(a) * GLOW_SIZE;
			fan.addVertex(pose, c.x + side.x * s + up.x * u, c.y + side.y * s + up.y * u, c.z + side.z * s + up.z * u)
					.setColor(0.9f, 0.92f, 1f, 0f);
		}
		BufferUploader.drawWithShader(fan.buildOrThrow());

		BufferBuilder disc = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		corner(disc, pose, c, side, up, -SUN_SIZE, -SUN_SIZE);
		corner(disc, pose, c, side, up, SUN_SIZE, -SUN_SIZE);
		corner(disc, pose, c, side, up, SUN_SIZE, SUN_SIZE);
		corner(disc, pose, c, side, up, -SUN_SIZE, SUN_SIZE);
		BufferUploader.drawWithShader(disc.buildOrThrow());
	}

	private static void corner(BufferBuilder b, Matrix4f pose, Vector3f c, Vector3f side, Vector3f up, float s, float u)
	{
		b.addVertex(pose, c.x + side.x * s + up.x * u, c.y + side.y * s + up.y * u, c.z + side.z * s + up.z * u)
				.setColor(1f, 1f, 1f, 1f);
	}

	//straight flat bands from behind the viewer into the sun
	private static void clouds(Matrix4f pose, float time, float storm)
	{
		final Vector3f side0 = new Vector3f(SUN).cross(0, 1, 0).normalize();
		final Vector3f up0 = new Vector3f(side0).cross(SUN).normalize();
		final BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		final Vector3f out = new Vector3f();
		final Vector3f across = new Vector3f();
		final Vector3f p = new Vector3f();
		for (int i = 0; i < CLOUDS.size(); i++)
		{
			final Streak streak = CLOUDS.get(i);
			final float roll = streak.roll() * Mth.DEG_TO_RAD;
			//faces the sun's axis, a tunnel wall
			up0.mul(Mth.cos(roll), out).add(side0.x * Mth.sin(roll), side0.y * Mth.sin(roll), side0.z * Mth.sin(roll));
			out.cross(SUN, across).normalize();
			for (int s = 0; s < SEGMENTS; s++)
			{
				final float t0 = s / (float) SEGMENTS;
				final float t1 = (s + 1) / (float) SEGMENTS;
				band(b, pose, p, out, across, streak, i, t0, time, storm, false);
				band(b, pose, p, out, across, streak, i, t0, time, storm, true);
				band(b, pose, p, out, across, streak, i, t1, time, storm, true);
				band(b, pose, p, out, across, streak, i, t1, time, storm, false);
			}
		}
		BufferUploader.drawWithShader(b.buildOrThrow());
	}

	private static void band(BufferBuilder b, Matrix4f pose, Vector3f p, Vector3f out, Vector3f across,
	                         Streak streak, int index, float t, float time, float storm, boolean far)
	{
		//straight line from behind the viewer to just off the sun
		final float along = Mth.lerp(t, -BACK, DIST);
		final float radial = Mth.lerp(t, OUT, END_OUT);
		final float half = Mth.lerp(t, streak.width(), streak.width() * 0.15f) * (far ? 0.5f : -0.5f);
		p.set(SUN).mul(along)
				.add(out.x * radial, out.y * radial, out.z * radial)
				.add(across.x * half, across.y * half, across.z * half);

		//fades in behind, stays thin and visible into the sun
		float alpha = BASE_ALPHA * streak.shade() * Mth.clamp(t * 4, 0, 1) * (1 - 0.4f * t);
		float r = 0.62f;
		float g = 0.64f;
		float bl = 0.7f;
		if (storm > 0)
		{
			//ripples run sunward, the whole sky pulses to a beat
			final float ripple = 0.5f + 0.5f * Mth.sin(t * 14 - time * 0.2f + index);
			final float beat = (float) Math.pow(0.5f + 0.5f * Mth.sin(time * Mth.TWO_PI / BEAT), 6);
			final int pearl = Mth.hsvToRgb((time * 0.004f + t * 0.5f + index * 0.13f) % 1, 0.45f, 1);
			r = Mth.lerp(storm, r, (pearl >> 16 & 255) / 255f);
			g = Mth.lerp(storm, g, (pearl >> 8 & 255) / 255f);
			bl = Mth.lerp(storm, bl, (pearl & 255) / 255f);
			alpha = Math.min(1, alpha * (1 + storm * (0.8f + 0.8f * ripple + 1.2f * beat)));
		}
		b.addVertex(pose, p.x, p.y, p.z).setColor(r, g, bl, alpha);
	}
}
