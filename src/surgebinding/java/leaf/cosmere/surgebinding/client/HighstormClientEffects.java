package leaf.cosmere.surgebinding.client;

import leaf.cosmere.surgebinding.client.render.StormGradeRenderer;
import leaf.cosmere.surgebinding.client.render.RosharSkyEffects;
import leaf.cosmere.surgebinding.client.render.StormHazeRenderer;
import leaf.cosmere.surgebinding.client.render.StormRainRenderer;
import leaf.cosmere.surgebinding.client.render.StormSheetRenderer;
import leaf.cosmere.surgebinding.client.render.StormwallRenderer;
import leaf.cosmere.surgebinding.client.sound.StormWindSound;
import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.capabilities.world.IRoshar;
import leaf.cosmere.surgebinding.common.capabilities.world.RosharCapability;
import leaf.cosmere.surgebinding.common.highstorm.HighstormExposure;
import leaf.cosmere.surgebinding.common.highstorm.HighstormSchedule;
import leaf.cosmere.surgebinding.common.highstorm.Lap;
import leaf.cosmere.surgebinding.common.highstorm.RosharTime;
import leaf.cosmere.surgebinding.common.highstorm.StormPhase;
import leaf.cosmere.surgebinding.common.highstorm.StormSample;
import leaf.cosmere.surgebinding.common.highstorm.StormShelter;
import leaf.cosmere.surgebinding.common.highstorm.StormSites;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDamageTypes;
import leaf.cosmere.surgebinding.common.registries.SurgebindingParticles;
import leaf.cosmere.surgebinding.common.registries.SurgebindingSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.OptionalDouble;

//storm weather, sound and signs
@EventBusSubscriber(modid = Surgebinding.MODID, value = Dist.CLIENT)
public final class HighstormClientEffects
{
	private static final double SHELF_REACH = 320;
	private static final double STILL_SECONDS = 60;
	private static final double THUNDER_SECONDS = 3.0 * RosharTime.TICKS_PER_HOUR / 20;
	private static final double THUNDER_REACH = 4096;
	private static final float STORM_FOG = 32;
	//speed of sound
	private static final double SOUND_PER_TICK = 17;
	private static final double FLASH_RADIUS = 220;
	private static final float GRIT_PER_TICK = 32;
	private static final float CHUNKS_PER_TICK = 6;
	private static final int HIT_CHUNKS = 10;
	private static final float SECONDS_PER_DAY = RosharTime.TICKS_PER_DAY / 20f;
	//small server corrections hold instead of rewinding
	private static final double HOLD_DAYS = 400.0 / RosharTime.TICKS_PER_DAY;

	//akinah's storm is weaker than a highstorm
	private static final float AKINAH_DARK = 0.45f;
	private static final float AKINAH_FOG = 0.35f;
	private static final float AKINAH_RAIN = 0.55f;
	private static final double AKINAH_PUSH = 0.02;
	private static final int AKINAH_FLASH_ODDS = 120;

	private static final RandomSource RANDOM = RandomSource.create();

	private static float darkness;
	private static float grade;
	private static float prevGrade;
	private static float openness;
	private static float prevOpenness;
	private static float prevDarkness;
	private static float fog;
	private static float prevFog;
	private static float rain;
	private static float prevRain;
	private static float flash;
	private static float prevFlash;
	private static float windTarget;
	private static float windPitch = 1;
	private static boolean exposed;
	private static boolean storming;
	//none in the riddens
	private static float gale;
	private static float prevGale;
	private static int lastRoarLap = -1;
	private static long lastDayTime = Long.MIN_VALUE;
	private static boolean clockRunning;
	private static StormWindSound wind;
	private static double shownDay = Double.NaN;
	private static int thunderIn = -1;
	private static float thunderVolume;
	private static double flashX;
	private static double flashY;
	private static double flashZ;
	private static int lastHurtTime;
	private static int topY = 400;

	private HighstormClientEffects()
	{
	}

	public static double renderDay(ClientLevel level, IRoshar roshar, float partialTick)
	{
		final double ticks = level.getDayTime() + (clockRunning ? partialTick * RosharTime.VANILLA_PER_TICK : 0);
		final double day = ticks / RosharTime.VANILLA_TICKS_PER_DAY + roshar.stormOffsetDays();
		if (day < shownDay && shownDay - day < HOLD_DAYS)
		{
			return shownDay;
		}
		shownDay = day;
		return day;
	}

	public static float fog(float partialTick)
	{
		return Mth.lerp(partialTick, prevFog, fog);
	}

	public static int topY()
	{
		return topY;
	}

	public static float darkness(float partialTick)
	{
		return Mth.lerp(partialTick, prevDarkness, darkness);
	}

	public static float rain(float partialTick)
	{
		return Mth.lerp(partialTick, prevRain, rain);
	}

	public static float grade(float partialTick)
	{
		return Mth.lerp(partialTick, prevGrade, grade);
	}

	//1 out in the open
	public static float openness(float partialTick)
	{
		return Mth.lerp(partialTick, prevOpenness, openness);
	}

	public static float flash(float partialTick)
	{
		return Mth.lerp(partialTick, prevFlash, flash);
	}

	public static float flashGlow(double x, double y, double z, float flash)
	{
		if (flash <= 0.001f)
		{
			return 0;
		}
		final double dx = (x - flashX) * 0.5;
		final double dy = y - flashY;
		final double dz = z - flashZ;
		final double d = (dx * dx + dy * dy + dz * dz) / (FLASH_RADIUS * FLASH_RADIUS);
		return flash * (0.1f + 1.4f * (float) Math.exp(-d));
	}

	public static float gale(float partialTick)
	{
		return Mth.lerp(partialTick, prevGale, gale);
	}

	public static boolean exposed()
	{
		return exposed;
	}

	public static float windTarget()
	{
		return windTarget;
	}

	public static float windPitch()
	{
		return windPitch;
	}

	//client never loads the region map
	public static float visualStrength(double blockX, double blockZ, Lap lap)
	{
		final int x = Mth.floor(blockX);
		final int z = Mth.floor(blockZ);
		final double strength = Math.sqrt(HighstormSchedule.ramp(x) * StormShelter.lee(x, z));
		return (float) Math.min(1.2, (0.65 + 0.35 * strength) * lap.power());
	}

	private static float phaseProfile(StormSample sample)
	{
		final double p = sample.progress();
		return switch (sample.phase())
		{
			case STORMWALL -> 1f;
			case INSIDE -> (float) (1 - 0.35 * (p - 0.03) / (2.0 / 3.0 - 0.03));
			case RIDDENS -> (float) (0.65 * (1 - (p - 2.0 / 3.0) * 3));
			case NONE -> 0f;
		};
	}

	@SubscribeEvent
	public static void onClientTick(ClientTickEvent.Post event)
	{
		final Minecraft mc = Minecraft.getInstance();
		prevDarkness = darkness;
		prevGrade = grade;
		prevOpenness = openness;
		prevFog = fog;
		prevRain = rain;
		prevGale = gale;
		prevFlash = flash;
		flash *= 0.55f;
		if (mc.isPaused())
		{
			return;
		}

		final ClientLevel level = mc.level;
		final LocalPlayer player = mc.player;
		final IRoshar roshar = level == null ? null : RosharCapability.get(level).orElse(null);
		final HighstormSchedule schedule = roshar == null ? null : roshar.schedule();
		if (player == null || schedule == null)
		{
			fadeOut();
			return;
		}

		final long dayTime = level.getDayTime();
		clockRunning = dayTime != lastDayTime;
		lastDayTime = dayTime;

		final Vec3 eye = player.getEyePosition();
		final BlockPos pos = BlockPos.containing(eye);
		final double t = roshar.rosharDay();
		final StormSample sample = roshar.stormAt(pos);
		topY = StormShelter.topAt(pos.getX(), pos.getZ(), schedule.settings().topY());
		final boolean calmTop = roshar.inCalmTop(pos);
		final boolean aboveStorm = pos.getY() >= topY;
		storming = sample.inStorm();
		gale = approach(gale, sample.phase() == StormPhase.RIDDENS ? 0f : 1f, 0.2f, 0.03f);

		if ((player.tickCount & 3) == 0)
		{
			exposed = HighstormExposure.isExposed(level, eye);
		}

		float stormLevel = 0;
		if (storming)
		{
			stormLevel = phaseProfile(sample) * visualStrength(eye.x, eye.z, sample.lap());
		}

		float shelf = 0;
		final double wallX = schedule.wallX(t);
		final Lap lap = schedule.lapAt(t);
		final double ahead = wallX - eye.x;
		if (!Double.isNaN(wallX) && ahead > 0 && ahead < SHELF_REACH && !aboveStorm)
		{
			final double near = 1 - ahead / SHELF_REACH;
			shelf = (float) (near * near * 0.7) * visualStrength(eye.x, eye.z, lap);
		}

		float darkTarget = Math.max(stormLevel, shelf);
		float fogTarget = stormLevel + shelf * 0.15f;
		if (!exposed)
		{
			fogTarget *= 0.1f;
		}
		float rainTarget = stormLevel;
		final float akinah = aboveStorm ? 0 : StormShelter.akinahStorm(eye.x, eye.z);
		if (akinah > 0)
		{
			darkTarget = Math.max(darkTarget, AKINAH_DARK * akinah);
			fogTarget = Math.max(fogTarget, AKINAH_FOG * akinah * (exposed ? 1f : 0.1f));
			rainTarget = Math.max(rainTarget, AKINAH_RAIN * akinah);
			tickAkinah(player, eye, akinah);
		}
		if (aboveStorm)
		{
			darkTarget = 0;
			fogTarget = 0;
			rainTarget = 0;
		}
		else if (calmTop)
		{
			darkTarget *= 0.5f;
			fogTarget *= 0.3f;
			rainTarget = 0;
		}

		darkness = approach(darkness, darkTarget, 0.25f, 0.02f);
		grade = approach(grade, darkTarget * (exposed ? 1f : 0.35f), 0.1f, 0.02f);
		openness = approach(openness, exposed ? 1f : 0f, 0.2f, 0.2f);
		fog = approach(fog, fogTarget, 0.2f, 0.015f);
		rain = approach(rain, rainTarget, 0.2f, 0.05f);

		final double secondsAhead = storming ? -1 : secondsToArrival(schedule, t, pos.getX());
		final boolean still = secondsAhead >= 0 && secondsAhead < STILL_SECONDS && !aboveStorm;

		tickSounds(mc, schedule, t, eye, sample, secondsAhead, still, calmTop || aboveStorm);
		tickParticles(mc, level, eye, still, aboveStorm);
		tickHits(mc, level, player);

		//above the top still counts
		final double[] span = schedule.span(t);
		final boolean overStorm = span != null && eye.x >= span[0] && eye.x <= span[1];
		if (!Double.isNaN(wallX)
				&& (Math.abs(ahead) < StormwallRenderer.REACH || overStorm)
				&& RANDOM.nextInt(storming || overStorm ? 50 : 90) == 0)
		{
			flash = 0.6f + RANDOM.nextFloat() * 0.4f;
			flashX = storming || overStorm
			         ? eye.x + (RANDOM.nextDouble() - 0.5) * 400
			         : wallX + RANDOM.nextDouble() * 200;
			flashY = Mth.lerp(RANDOM.nextFloat(), level.getSeaLevel(), topY - 40);
			flashZ = eye.z + (RANDOM.nextDouble() - 0.5) * 1200;
			if (!calmTop && !aboveStorm)
			{
				final double dist = eye.distanceTo(new Vec3(flashX, flashY, flashZ));
				final float far = (float) Mth.clamp(1 - dist / 3000, 0.15, 1);
				thunderIn = (int) Math.min(200, dist / SOUND_PER_TICK);
				thunderVolume = (exposed ? 0.35f : 0.12f) * far;
				if (storming && exposed)
				{
					level.setSkyFlashTime(2);
				}
			}
		}
		if (thunderIn >= 0 && thunderIn-- == 0)
		{
			mc.getSoundManager().play(new SimpleSoundInstance(
					SoundEvents.LIGHTNING_BOLT_THUNDER.getLocation(), SoundSource.WEATHER,
					thunderVolume, 0.6f + RANDOM.nextFloat() * 0.25f,
					SoundInstance.createUnseededRandom(), false, 0,
					SoundInstance.Attenuation.NONE, 0, 0, 0, true));
		}
	}

	//winds keep boats away from akinah
	private static void tickAkinah(LocalPlayer player, Vec3 eye, float akinah)
	{
		final Entity mover = player.getVehicle() != null ? player.getVehicle() : player;
		final BlockPos site = StormSites.akinah();
		if (site != null && exposed && (mover instanceof Boat || mover.isInWater()))
		{
			final double dx = eye.x - site.getX();
			final double dz = eye.z - site.getZ();
			final double d = Math.max(1, Math.sqrt(dx * dx + dz * dz));
			final double push = AKINAH_PUSH * akinah / d;
			mover.setDeltaMovement(mover.getDeltaMovement().add(dx * push, 0, dz * push));
		}
		if (RANDOM.nextInt(AKINAH_FLASH_ODDS) == 0)
		{
			flash = Math.max(flash, (0.4f + RANDOM.nextFloat() * 0.3f) * akinah);
			flashX = eye.x + (RANDOM.nextDouble() - 0.5) * 300;
			flashY = eye.y + 60 + RANDOM.nextDouble() * 60;
			flashZ = eye.z + (RANDOM.nextDouble() - 0.5) * 300;
		}
	}

	private static double secondsToArrival(HighstormSchedule schedule, double t, int blockX)
	{
		final OptionalDouble next = schedule.nextArrival(t, blockX);
		return next.isPresent() ? (next.getAsDouble() - t) * SECONDS_PER_DAY : -1;
	}

	private static float approach(float value, float target, float up, float down)
	{
		return value + (target - value) * (target > value ? up : down);
	}

	private static void fadeOut()
	{
		darkness = approach(darkness, 0, 0, 0.1f);
		grade = approach(grade, 0, 0, 0.1f);
		openness = approach(openness, 0, 0, 0.2f);
		fog = approach(fog, 0, 0, 0.1f);
		rain = approach(rain, 0, 0, 0.2f);
		windTarget = 0;
		storming = false;
		lastDayTime = Long.MIN_VALUE;
		shownDay = Double.NaN;
	}

	private static void tickSounds(Minecraft mc, HighstormSchedule schedule, double t, Vec3 eye,
	                               StormSample sample, double secondsAhead, boolean still, boolean calm)
	{
		final float muffle = exposed ? 1f : 0.35f;

		float target = exposed ? 0.12f : 0;
		float pitch = 0.8f;
		if (still)
		{
			target = 0;
		}
		if (storming)
		{
			final float level = phaseProfile(sample) * visualStrength(eye.x, eye.z, sample.lap());
			target = (0.25f + 0.75f * level) * muffle * (calm ? 0.4f : 1f);
			pitch = exposed ? 0.7f + 0.3f * level : 0.55f;
		}
		windTarget = target;
		windPitch = pitch;
		if (target > 0.01f && (wind == null || wind.isStopped() || !mc.getSoundManager().isActive(wind)))
		{
			wind = new StormWindSound();
			mc.getSoundManager().play(wind);
		}

		final boolean arriving = storming
		                         ? sample.phase() == StormPhase.STORMWALL
		                         : secondsAhead >= 0 && secondsAhead < 2;
		if (arriving)
		{
			final Lap lap = storming ? sample.lap() : schedule.lapAt(t + secondsAhead / SECONDS_PER_DAY);
			if (lap.index() != lastRoarLap)
			{
				lastRoarLap = lap.index();
				final float strength = visualStrength(eye.x, eye.z, lap);
				playAt(mc, SurgebindingSounds.HIGHSTORM_ROAR.get(), eye.add(24, 6, 0),
						(0.6f + 0.6f * strength) * muffle, exposed ? 0.9f : 0.7f);
			}
		}

		final double wallX = schedule.wallX(t);
		if (!storming
				&& secondsAhead > STILL_SECONDS
				&& secondsAhead < THUNDER_SECONDS
				&& !Double.isNaN(wallX)
				&& wallX > eye.x
				&& wallX - eye.x < THUNDER_REACH
				&& RANDOM.nextInt(160) == 0)
		{
			final float near = (float) (1 - (wallX - eye.x) / THUNDER_REACH);
			final Vec3 from = eye.add(32, 10, (RANDOM.nextFloat() - 0.5f) * 48);
			playAt(mc, SurgebindingSounds.HIGHSTORM_DISTANT_THUNDER.get(), from, 0.4f + 0.6f * near, 1f);
		}

		if (storming && !calm && (mc.player.tickCount % 5) == 0)
		{
			final float level = phaseProfile(sample) * visualStrength(eye.x, eye.z, sample.lap());
			if (level > 0.05f)
			{
				final SoundEvent drum = exposed ? SoundEvents.WEATHER_RAIN : SoundEvents.WEATHER_RAIN_ABOVE;
				final Vec3 from = eye.add((RANDOM.nextFloat() - 0.5f) * 8, exposed ? -1 : 3, (RANDOM.nextFloat() - 0.5f) * 8);
				playAt(mc, drum, from, 0.25f + 0.5f * level * muffle, exposed ? 1f : 0.6f);
			}
		}
	}

	private static void playAt(Minecraft mc, SoundEvent sound, Vec3 at, float volume, float pitch)
	{
		mc.getSoundManager().play(new SimpleSoundInstance(
				sound, SoundSource.WEATHER, volume, pitch,
				SoundInstance.createUnseededRandom(), at.x, at.y, at.z));
	}

	private static int roll(float amount)
	{
		final int whole = (int) amount;
		return whole + (RANDOM.nextFloat() < amount - whole ? 1 : 0);
	}

	private static void tickHits(Minecraft mc, ClientLevel level, LocalPlayer player)
	{
		final int hurt = player.hurtTime;
		final boolean struck = hurt > lastHurtTime;
		lastHurtTime = hurt;
		final DamageSource source = player.getLastDamageSource();
		if (!struck || source == null || !source.is(SurgebindingDamageTypes.HIGHSTORM))
		{
			return;
		}
		final Vec3 eye = player.getEyePosition();
		for (int i = 0; i < HIT_CHUNKS; i++)
		{
			final double x = eye.x + 2 + RANDOM.nextDouble() * 2;
			final double y = eye.y - 0.6 + RANDOM.nextDouble() * 1.0;
			final double z = eye.z + (RANDOM.nextDouble() - 0.5) * 1.5;
			level.addParticle(SurgebindingParticles.STORM_CHUNK.get(), x, y, z,
					-1.2 - RANDOM.nextDouble() * 0.6, (RANDOM.nextDouble() - 0.5) * 0.2,
					(RANDOM.nextDouble() - 0.5) * 0.3);
		}
		level.playLocalSound(eye.x + 1, eye.y, eye.z, SoundEvents.GRAVEL_BREAK, SoundSource.WEATHER,
				1.0f, 0.7f + RANDOM.nextFloat() * 0.3f, false);
	}

	private static void tickParticles(Minecraft mc, ClientLevel level, Vec3 eye, boolean still, boolean aboveStorm)
	{
		final ParticleStatus status = mc.options.particles().get();
		if (status == ParticleStatus.MINIMAL || !exposed || aboveStorm)
		{
			return;
		}
		final float share = status == ParticleStatus.DECREASED ? 0.4f : 1f;

		final float r = rain * gale;
		final int grit = roll(r * GRIT_PER_TICK * share);
		for (int i = 0; i < grit; i++)
		{
			final double x = eye.x + 4 + RANDOM.nextDouble() * 18;
			final double y = eye.y - 2.5 + RANDOM.nextDouble() * 7;
			final double z = eye.z + (RANDOM.nextDouble() - 0.5) * 28;
			final double speed = 0.9 + 0.8 * r + RANDOM.nextDouble() * 0.4;
			level.addParticle(SurgebindingParticles.STORM_DEBRIS.get(), x, y, z,
					-speed, (RANDOM.nextDouble() - 0.4) * 0.1, (RANDOM.nextDouble() - 0.5) * 0.15);
		}
		final int chunks = roll(r * CHUNKS_PER_TICK * share);
		for (int i = 0; i < chunks; i++)
		{
			final double x = eye.x + 8 + RANDOM.nextDouble() * 20;
			final double y = eye.y - 2 + RANDOM.nextDouble() * 6;
			final double z = eye.z + (RANDOM.nextDouble() - 0.5) * 30;
			final double speed = 1.0 + 0.9 * r + RANDOM.nextDouble() * 0.5;
			level.addParticle(SurgebindingParticles.STORM_CHUNK.get(), x, y, z,
					-speed, (RANDOM.nextDouble() - 0.3) * 0.15, (RANDOM.nextDouble() - 0.5) * 0.2);
		}

		if (!storming && !still && RANDOM.nextInt(status == ParticleStatus.DECREASED ? 12 : 5) == 0)
		{
			final double x = eye.x + 4 + RANDOM.nextDouble() * 10;
			final double y = eye.y - 1 + RANDOM.nextDouble() * 4;
			final double z = eye.z + (RANDOM.nextDouble() - 0.5) * 16;
			level.addParticle(SurgebindingParticles.STORM_DEBRIS.get(), x, y, z,
					-0.08 - RANDOM.nextDouble() * 0.06, 0.005, (RANDOM.nextDouble() - 0.5) * 0.02);
		}
	}

	@SubscribeEvent
	public static void onRenderFog(ViewportEvent.RenderFog event)
	{
		final float f = Mth.lerp((float) event.getPartialTick(), prevFog, fog);
		//the haze pass knows rooms, plain fog doesn't
		if (f < 0.002f
				|| StormHazeRenderer.available()
				|| event.getMode() != FogRenderer.FogMode.FOG_TERRAIN
				|| event.getType() != FogType.NONE
				|| !RosharCapability.isRoshar(Minecraft.getInstance().level))
		{
			return;
		}
		final float far = Math.min(event.getFarPlaneDistance(), Mth.lerp(f, event.getFarPlaneDistance(), STORM_FOG));
		event.setNearPlaneDistance(Mth.lerp(f, event.getNearPlaneDistance(), -8));
		event.setFarPlaneDistance(far);
		event.setCanceled(true);
	}

	@SubscribeEvent
	public static void onFogColor(ViewportEvent.ComputeFogColor event)
	{
		final float d = darkness((float) event.getPartialTick());
		if (d < 0.002f || !RosharCapability.isRoshar(Minecraft.getInstance().level))
		{
			return;
		}
		final float mix = d * 0.85f;
		final float lum = (event.getRed() * 0.3f + event.getGreen() * 0.59f + event.getBlue() * 0.11f) * 0.45f;
		event.setRed(Mth.lerp(mix, event.getRed(), lum));
		event.setGreen(Mth.lerp(mix, event.getGreen(), lum * 1.03f));
		event.setBlue(Mth.lerp(mix, event.getBlue(), lum * 1.12f));
	}

	@SubscribeEvent
	public static void onRenderStage(RenderLevelStageEvent event)
	{
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER)
		{
			return;
		}
		final Minecraft mc = Minecraft.getInstance();
		if (!RosharCapability.isRoshar(mc.level))
		{
			return;
		}
		final IRoshar roshar = RosharCapability.get(mc.level).orElse(null);
		final boolean storm = roshar != null && roshar.schedule() != null;
		mc.getProfiler().push("cosmere_highstorm");
		if (storm)
		{
			StormHazeRenderer.render(event, mc, roshar);
			StormwallRenderer.render(event, mc, roshar);
			StormSheetRenderer.render(event, mc);
		}
		//near rain in front of the far storm
		final Vec3 cam = event.getCamera().getPosition();
		RosharSkyEffects.renderHeldRain(mc, event.getModelViewMatrix(),
				event.getPartialTick().getGameTimeDeltaPartialTick(false), cam.x, cam.y, cam.z);
		if (storm)
		{
			StormRainRenderer.render(event, mc);
			StormGradeRenderer.render(event, mc);
		}
		mc.getProfiler().pop();
	}
}
