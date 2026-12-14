package leaf.cosmere.aviar.common.entity;

import leaf.cosmere.aviar.common.registries.AviarEntityTypes;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.function.Predicate;

//stored birds on a shoulder or perch are only nbt, so recovery works on the tag
public final class AviarBirdTags
{
	private AviarBirdTags()
	{
	}

	public static boolean isAviar(CompoundTag tag)
	{
		return EntityType.byString(tag.getString("id"))
				.filter(type -> type == AviarEntityTypes.AVIAR_ENTITY.get())
				.isPresent();
	}

	public static boolean isKnockedOut(CompoundTag tag)
	{
		return tag.getBoolean(AviarBird.TAG_KNOCKED_OUT);
	}

	//returns true once the bird has fully recovered
	public static boolean addRecovery(CompoundTag tag, float amount)
	{
		final float progress = tag.getFloat(AviarBird.TAG_RECOVERY) + amount;
		if (progress < 1f)
		{
			tag.putFloat(AviarBird.TAG_RECOVERY, progress);
			return false;
		}

		tag.putBoolean(AviarBird.TAG_KNOCKED_OUT, false);
		tag.putFloat(AviarBird.TAG_RECOVERY, 0f);
		tag.putFloat("Health", maxHealth());
		return true;
	}

	//returns true if any health was restored
	public static boolean heal(CompoundTag tag, float amount)
	{
		final float health = tag.getFloat("Health");
		final float healed = Math.min(health + amount, maxHealth());
		if (healed <= health)
		{
			return false;
		}

		tag.putFloat("Health", healed);
		return true;
	}

	public static void setHome(CompoundTag tag, GlobalPos home)
	{
		GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, home)
				.result()
				.ifPresent(encoded -> tag.put(AviarBird.TAG_HOME, encoded));
	}

	public static Optional<GlobalPos> getHome(CompoundTag tag)
	{
		if (!tag.contains(AviarBird.TAG_HOME))
		{
			return Optional.empty();
		}
		return GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get(AviarBird.TAG_HOME)).result();
	}

	//same format the player uses when a bird hops on
	public static CompoundTag save(Entity entity)
	{
		final CompoundTag tag = new CompoundTag();
		entity.saveWithoutId(tag);
		tag.putString("id", entity.getEncodeId());
		return tag;
	}

	public static boolean spawnSitting(ServerLevel level, CompoundTag tag, Vec3 pos, float yaw)
	{
		return spawnSitting(level, tag, pos, yaw, bird -> true);
	}

	//a uuid already in the level would refuse the bird, so the retry goes without one
	public static boolean spawnSitting(
			ServerLevel level, CompoundTag tag, Vec3 pos, float yaw, Predicate<AviarBird> fits)
	{
		final Optional<AviarBird> bird = createSitting(level, tag, pos, yaw);
		if (bird.isEmpty() || !fits.test(bird.get()))
		{
			return false;
		}
		if (level.addFreshEntity(bird.get()))
		{
			return true;
		}

		final CompoundTag fresh = tag.copy();
		fresh.remove("UUID");
		return createSitting(level, fresh, pos, yaw)
				.map(level::addFreshEntity)
				.orElse(false);
	}

	private static Optional<AviarBird> createSitting(
			ServerLevel level, CompoundTag tag, Vec3 pos, float yaw)
	{
		return EntityType.create(tag, level)
				.filter(entity -> entity instanceof AviarBird)
				.map(entity ->
				{
					final AviarBird bird = (AviarBird) entity;
					bird.moveTo(pos.x, pos.y, pos.z, yaw, 0);
					bird.setYHeadRot(yaw);
					bird.setOrderedToSit(true);
					bird.setInSittingPose(true);
					return bird;
				});
	}

	private static float maxHealth()
	{
		return (float) DefaultAttributes
				.getSupplier(AviarEntityTypes.AVIAR_ENTITY.get())
				.getBaseValue(Attributes.MAX_HEALTH);
	}
}
