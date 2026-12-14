/*
 * File updated ~ 5 - 3 - 2025 ~ Leaf
 */

package leaf.cosmere.aviar.common.capabilities;

import leaf.cosmere.api.ISpiritwebSubmodule;
import leaf.cosmere.api.Manifestations;
import leaf.cosmere.api.spiritweb.ISpiritweb;
import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.config.AviarConfigs;
import leaf.cosmere.aviar.common.entity.AviarBird;
import leaf.cosmere.aviar.common.entity.AviarBirdTags;
import leaf.cosmere.aviar.mixin.PlayerAccessor;
import leaf.cosmere.aviar.common.network.packets.SyncHostileTargetsMessage;
import leaf.cosmere.aviar.common.registries.AviarAttributes;
import leaf.cosmere.aviar.common.registries.AviarEntityTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.player.Player;

import java.util.List;

public class AviarSpiritwebSubmodule implements ISpiritwebSubmodule
{
	//null so a fresh submodule always sends once, clearing stale client glow
	private List<Integer> sentHostileTargets = null;

	@Override
	public void tickServer(ISpiritweb spiritweb)
	{
		if (spiritweb.getLiving() instanceof Player player)
		{
			final int tickOffset = Manifestations.ManifestationTypes.AVIAR.getID();
			if ((player.tickCount + tickOffset) % 10 == 0
					&& player instanceof ServerPlayer serverPlayer)
			{
				syncHostileTargets(serverPlayer);
			}

			if ((player.tickCount + tickOffset) % 20 != 0)
			{
				return;
			}

			//tick any aviar bonds from being on shoulder
			final CompoundTag shoulderEntityLeft = player.getShoulderEntityLeft();
			if (!shoulderEntityLeft.isEmpty())
			{
				tickAviar(player, shoulderEntityLeft, true);
			}

			final CompoundTag shoulderEntityRight = player.getShoulderEntityRight();
			if (!shoulderEntityRight.isEmpty())
			{
				tickAviar(player, shoulderEntityRight, false);
			}

		}
	}

	@Override
	public void drainInvestiture(ISpiritweb data, double strength)
	{
		//todo should this disrupt the bond?
	}

	//mob targets are server only, so the grey aviar glow needs them sent over
	private void syncHostileTargets(ServerPlayer player)
	{
		final double sense = player.getAttributeValue(
				AviarAttributes.HOSTILE_LIFE_SENSE.getHolder());

		final List<Integer> targets = sense < 1
				? List.of()
				: player.level().getEntitiesOfClass(
						Mob.class,
						player.getBoundingBox().inflate(
								AviarConfigs.SERVER.HOSTILE_SENSE_RANGE.get()),
						mob -> mob.getTarget() == player)
				.stream()
				.map(Mob::getId)
				.sorted()
				.toList();

		if (!targets.equals(sentHostileTargets))
		{
			sentHostileTargets = targets;
			Aviar.packetHandler().sendTo(
					new SyncHostileTargetsMessage(targets), player);
		}
	}

	private void tickAviar(Player player, CompoundTag compoundtag, boolean left)
	{
		EntityType.byString(compoundtag.getString("id"))
				.filter((entityType) -> entityType == AviarEntityTypes.AVIAR_ENTITY.get())
				.ifPresent((entityType) ->
				{
					if (AviarBirdTags.isKnockedOut(compoundtag))
					{
						//ticks run once a second, and a knocked out bird gives no bond
						final float rate = 1f / AviarConfigs.SERVER.RECOVERY_SECONDS_SHOULDER.get();
						//synced data skips a value equal to the old one, so the tag can't be edited in place
						final CompoundTag updated = compoundtag.copy();
						AviarBirdTags.addRecovery(updated, rate);
						final PlayerAccessor accessor = (PlayerAccessor) player;
						if (left)
						{
							accessor.cosmere$setShoulderEntityLeft(updated);
						}
						else
						{
							accessor.cosmere$setShoulderEntityRight(updated);
						}
						return;
					}

					final Parrot.Variant variant = Parrot.Variant.byId(compoundtag.getInt("Variant"));
					AviarBird.tickBond(player, variant, compoundtag.getUUID("UUID").toString());
				});
	}
}
