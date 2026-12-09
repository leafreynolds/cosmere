package leaf.cosmere.allomancy.common.mists;

import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import leaf.cosmere.allomancy.common.capabilities.world.IScadrial;
import leaf.cosmere.allomancy.common.capabilities.world.ScadrialCapability;
import leaf.cosmere.allomancy.common.config.AllomancyConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.lang.ref.WeakReference;

//gameplay mist density
public final class MistField
{
	//constants from the preview
	private static final double HUG_FALLOFF = 32D;
	private static final double TOP_PER_RISE = 12D;
	private static final double ABOVE_TOP_FALLOFF = 6D;

	//9 x 9 columns 4 apart
	private static final int REGION_HALF = 4;
	private static final int REGION_STEP = 4;

	//rebuild past this size
	private static final int CACHE_TRIM = 4096;

	//one per thread
	private static final ThreadLocal<Cache> CACHE = ThreadLocal.withInitial(Cache::new);

	private MistField()
	{
	}

	public static float densityAtEyes(LivingEntity e)
	{
		return densityAt(e.level(), e.getEyePosition());
	}

	//sampled at the block centre
	public static float densityAt(Level level, Vec3 pos)
	{
		IScadrial scadrial = ScadrialCapability.get(level).orElse(null);
		if (scadrial == null)
		{
			return 0F;
		}
		float strength = scadrial.strengthNow();
		if (strength <= 0F)
		{
			return 0F;
		}
		boolean follows = AllomancyConfigs.SERVER.GAMEPLAY_FOLLOWS_VISIBLE_MIST.get();

		BlockPos block = BlockPos.containing(pos);
		Cache cache = CACHE.get();
		cache.validate(level, strength, follows);
		long key = block.asLong();
		float cached = cache.values.get(key);
		if (!Float.isNaN(cached))
		{
			return cached;
		}
		float density = follows
				? visible(level, block, strength)
				: openSky(level, block) ? strength : 0F;
		cache.values.put(key, density);
		return density;
	}

	private static boolean openSky(Level level, BlockPos block)
	{
		int sky = Openness.skyHeightAt(level, block.getX(), block.getZ());
		return sky != Openness.UNLOADED && block.getY() >= sky;
	}

	private static float visible(Level level, BlockPos block, float strength)
	{
		float open = Openness.at(level, block);
		if (open <= 0F)
		{
			return 0F;
		}

		float rise = MistSchedule.riseAt(level.getDayTime());
		float amount = rise;
		if (amount <= 0F)
		{
			return 0F;
		}

		int ground = Openness.skyHeightAt(level, block.getX(), block.getZ());
		double y = block.getY() + 0.5D;
		double top = regionalGround(level, block, ground) + TOP_PER_RISE * rise;
		double height = Math.exp(-Math.max(y - ground, 0D) / HUG_FALLOFF);
		if (y > top)
		{
			height *= Math.exp(-(y - top) / ABOVE_TOP_FALLOFF);
		}
		return Mth.clamp((float) (open * height * amount * strength), 0F, 1F);
	}

	//skips unloaded columns
	private static double regionalGround(Level level, BlockPos block, int fallback)
	{
		long sum = 0L;
		int count = 0;
		for (int dx = -REGION_HALF; dx <= REGION_HALF; dx++)
		{
			for (int dz = -REGION_HALF; dz <= REGION_HALF; dz++)
			{
				int h = Openness.skyHeightAt(
						level,
						block.getX() + dx * REGION_STEP,
						block.getZ() + dz * REGION_STEP);
				if (h != Openness.UNLOADED)
				{
					sum += h;
					count++;
				}
			}
		}
		return count == 0 ? fallback : sum / (double) count;
	}

	//drops the cache mid tick
	private static final class Cache
	{
		final Long2FloatOpenHashMap values = new Long2FloatOpenHashMap();
		//weak keys
		WeakReference<Level> level = new WeakReference<>(null);
		long gameTime = Long.MIN_VALUE;
		long dayTime = Long.MIN_VALUE;
		float strength = Float.NaN;
		boolean follows;

		Cache()
		{
			values.defaultReturnValue(Float.NaN);
		}

		void validate(Level level, float strength, boolean follows)
		{
			long game = level.getGameTime();
			long day = level.getDayTime();
			if (level == this.level.get() && game == gameTime && day == dayTime
					&& strength == this.strength && follows == this.follows)
			{
				return;
			}
			if (values.size() > CACHE_TRIM)
			{
				values.clear();
				values.trim();
			}
			else
			{
				values.clear();
			}
			this.level = new WeakReference<>(level);
			gameTime = game;
			dayTime = day;
			this.strength = strength;
			this.follows = follows;
		}
	}
}
