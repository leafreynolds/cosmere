package leaf.cosmere.aviar.common.entity;

import leaf.cosmere.aviar.mixin.PlayerAccessor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

//aviar only leave a shoulder when the player can't carry them
public final class AviarShoulders
{
	private AviarShoulders()
	{
	}

	//vanilla only catches gliding through fall distance, which no longer counts
	public static boolean shouldDropAviar(Player player)
	{
		return player.isSleeping()
				|| player.getAbilities().flying
				|| player.isFallFlying();
	}

	public record Shoulder(CompoundTag tag, Consumer<CompoundTag> set)
	{
	}

	//right first, so the last bird picked up is the first one set down
	@Nullable
	public static Shoulder findAviar(Player player)
	{
		final PlayerAccessor accessor = (PlayerAccessor) player;
		final CompoundTag right = player.getShoulderEntityRight();
		if (AviarBirdTags.isAviar(right))
		{
			return new Shoulder(right, accessor::cosmere$setShoulderEntityRight);
		}

		final CompoundTag left = player.getShoulderEntityLeft();
		if (AviarBirdTags.isAviar(left))
		{
			return new Shoulder(left, accessor::cosmere$setShoulderEntityLeft);
		}

		return null;
	}

	//the off hand may hold a torch or shield, it is never used by these clicks
	public static boolean hasEmptyMainHand(Player player)
	{
		return player.getMainHandItem().isEmpty();
	}

	public static boolean hasFreeShoulder(Player player)
	{
		return player.getShoulderEntityLeft().isEmpty()
				|| player.getShoulderEntityRight().isEmpty();
	}

	//left first, the same order vanilla fills shoulders in
	public static boolean putOnFreeShoulder(Player player, CompoundTag tag)
	{
		final PlayerAccessor accessor = (PlayerAccessor) player;
		if (player.getShoulderEntityLeft().isEmpty())
		{
			accessor.cosmere$setShoulderEntityLeft(tag);
			return true;
		}
		if (player.getShoulderEntityRight().isEmpty())
		{
			accessor.cosmere$setShoulderEntityRight(tag);
			return true;
		}
		return false;
	}

	public static void removeNonAviar(Player player)
	{
		//shoulders sync from the server, so the client never drops anything itself
		if (player.level().isClientSide)
		{
			return;
		}

		final PlayerAccessor accessor = (PlayerAccessor) player;
		//same short grace vanilla gives a bird that just hopped on
		final long sat = accessor.cosmere$getTimeEntitySatOnShoulder();
		if (sat + 20L >= player.level().getGameTime())
		{
			return;
		}

		dropIfNotAviar(accessor, player.getShoulderEntityLeft(),
				accessor::cosmere$setShoulderEntityLeft);
		dropIfNotAviar(accessor, player.getShoulderEntityRight(),
				accessor::cosmere$setShoulderEntityRight);
	}

	private static void dropIfNotAviar(
			PlayerAccessor accessor, CompoundTag tag, Consumer<CompoundTag> set)
	{
		if (tag.isEmpty() || AviarBirdTags.isAviar(tag))
		{
			return;
		}

		accessor.cosmere$respawnEntityOnShoulder(tag);
		set.accept(new CompoundTag());
	}
}
