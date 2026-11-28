/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.aviar.common.blocks.entities;

import leaf.cosmere.api.CosmereAPI;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.aviar.common.blocks.AviarPerchBlock;
import leaf.cosmere.aviar.common.config.AviarConfigs;
import leaf.cosmere.aviar.common.entity.AviarBird;
import leaf.cosmere.aviar.common.entity.AviarBirdTags;
import leaf.cosmere.aviar.common.registries.AviarBlockEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

//a perched bird is only nbt, so nothing can hurt it
public class AviarPerchBlockEntity extends BlockEntity
{
	private static final String TAG_BIRD = "Bird";
	private static final float HEAL_PER_SECOND = 1f;

	private CompoundTag bird = new CompoundTag();

	public AviarPerchBlockEntity(BlockPos pos, BlockState state)
	{
		super(AviarBlockEntityTypes.PERCH.get(), pos, state);
	}

	public boolean hasBird()
	{
		return !bird.isEmpty();
	}

	public CompoundTag getBird()
	{
		return bird.copy();
	}

	//cheap enough for the renderer to ask every frame
	public Optional<Parrot.Variant> getBirdVariant()
	{
		return hasBird()
		       ? Optional.of(Parrot.Variant.byId(bird.getInt("Variant")))
		       : Optional.empty();
	}

	public boolean isOwnedBy(Player player)
	{
		return bird.hasUUID("Owner") && bird.getUUID("Owner").equals(player.getUUID());
	}

	//vanilla parrots never perch, only aviar
	//todo - should vanilla parrots also get saved?
	public boolean tryStoreBird(CompoundTag birdTag)
	{
		if (hasBird() || !AviarBirdTags.isAviar(birdTag))
		{
			return false;
		}

		bird = birdTag.copy();
		if (level != null)
		{
			AviarBirdTags.setHome(bird, GlobalPos.of(level.dimension(), worldPosition));
		}
		changed();
		return true;
	}

	public CompoundTag takeBird()
	{
		final CompoundTag taken = bird;
		bird = new CompoundTag();
		if (!taken.isEmpty())
		{
			changed();
		}
		return taken;
	}

	//called while the block is being removed, so no update is sent for a perch that is gone
	public void releaseBird()
	{
		if (!hasBird() || !(level instanceof ServerLevel server))
		{
			return;
		}

		final CompoundTag tag = bird;
		bird = new CompoundTag();

		final float yaw = getBlockState().getValue(AviarPerchBlock.FACING).toYRot();
		final boolean spawned = AviarBirdTags.spawnSitting(
				server, tag, Vec3.atBottomCenterOf(worldPosition), yaw);

		if (!spawned)
		{
			//pls no break
			CosmereAPI.logger.error(
					"Aviar perch at {} could not release its bird: {}",
					worldPosition,
					tag);
		}
	}

	public static void serverTick(
			Level level, BlockPos pos, BlockState state, AviarPerchBlockEntity perch)
	{
		//once a second, offset so the suite's mods don't all tick together
		final int tickOffset = Manifestations.ManifestationTypes.AVIAR.getID();
		if (!perch.hasBird() || (level.getGameTime() + tickOffset) % 20 != 0)
		{
			return;
		}

		if (AviarBirdTags.isKnockedOut(perch.bird))
		{
			final float rate = 1f / AviarConfigs.SERVER.RECOVERY_SECONDS_PERCH.get();
			if (AviarBirdTags.addRecovery(perch.bird, rate))
			{
				perch.changed();
			}
			else
			{
				perch.setChanged();
			}
			//a knocked out bird gives no bond
			return;
		}

		if (AviarBirdTags.heal(perch.bird, HEAL_PER_SECOND))
		{
			perch.setChanged();
		}
		perch.tickOwnerBond(level);
	}

	//getPlayerByUUID only looks in this level, which covers the dimension check
	private void tickOwnerBond(Level level)
	{
		if (!bird.hasUUID("Owner") || !bird.hasUUID("UUID"))
		{
			return;
		}

		final Player owner = level.getPlayerByUUID(bird.getUUID("Owner"));
		final double range = AviarConfigs.SERVER.AVIAR_BONUS_RANGE.get();
		if (owner == null
				|| owner.distanceToSqr(Vec3.atCenterOf(worldPosition)) > range * range)
		{
			return;
		}

		final Parrot.Variant variant = Parrot.Variant.byId(bird.getInt("Variant"));
		AviarBird.tickBond(owner, variant, bird.getUUID("UUID").toString());
	}

	private void changed()
	{
		setChanged();
		if (level != null)
		{
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(),
					Block.UPDATE_CLIENTS);
		}
	}

	//a perch item carrying block entity data would place a copy of a real bird
	@Override
	public boolean onlyOpCanSetNbt()
	{
		return true;
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
	{
		super.saveAdditional(tag, registries);
		tag.put(TAG_BIRD, bird.copy());
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
	{
		super.loadAdditional(tag, registries);
		bird = tag.getCompound(TAG_BIRD);
	}

	//always holds the bird key, even when empty, since clients skip an empty update tag
	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries)
	{
		return saveWithoutMetadata(registries);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket()
	{
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
