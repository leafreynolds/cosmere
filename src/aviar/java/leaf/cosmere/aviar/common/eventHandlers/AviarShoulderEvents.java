package leaf.cosmere.aviar.common.eventHandlers;

import leaf.cosmere.aviar.common.Aviar;
import leaf.cosmere.aviar.common.blocks.AviarPerchBlock;
import leaf.cosmere.aviar.common.entity.AviarBird;
import leaf.cosmere.aviar.common.entity.AviarBirdTags;
import leaf.cosmere.aviar.common.entity.AviarShoulders;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Aviar.MODID)
public class AviarShoulderEvents
{
	public static final String SHOULDERS_FULL = "aviar.shoulders_full";

	//before mobInteract so an empty handed owner doesn't toggle sitting
	@SubscribeEvent(priority = EventPriority.LOWEST)
	public static void onPickUp(PlayerInteractEvent.EntityInteract event)
	{
		final Player player = event.getEntity();
		if (!(event.getTarget() instanceof AviarBird bird)
				|| player.isSpectator()
				|| event.getHand() != InteractionHand.MAIN_HAND
				|| !bird.isTame()
				|| !bird.isOwnedBy(player)
				|| !AviarShoulders.hasEmptyMainHand(player)
				|| !player.isSecondaryUseActive())
		{
			return;
		}

		if (!AviarShoulders.hasFreeShoulder(player))
		{
			if (!player.level().isClientSide)
			{
				player.displayClientMessage(Component.translatable(SHOULDERS_FULL), true);
			}
			cancel(event, InteractionResult.CONSUME);
			return;
		}

		//the client consumes the click too, or it would go on to use the off hand
		if (!(player instanceof ServerPlayer serverPlayer))
		{
			cancel(event, InteractionResult.SUCCESS);
			return;
		}

		//a failed lift (airborne, in water) still shouldn't toggle sitting
		final boolean lifted = bird.setEntityOnShoulder(serverPlayer);
		cancel(event, lifted ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
	}

	//lowest so claim and protection mods get to cancel or deny the click first
	@SubscribeEvent(priority = EventPriority.LOWEST)
	public static void onPutDown(PlayerInteractEvent.RightClickBlock event)
	{
		final Player player = event.getEntity();
		if (player.isSpectator()
				|| event.getHand() != InteractionHand.MAIN_HAND
				|| event.getUseBlock().isFalse()
				|| !AviarShoulders.hasEmptyMainHand(player)
				|| !player.isSecondaryUseActive())
		{
			return;
		}

		final Level level = event.getLevel();
		final BlockState state = level.getBlockState(event.getPos());
		final boolean carrying = AviarShoulders.findAviar(player) != null;
		//vanilla skips block use when sneaking with a full off hand, the perch shouldn't
		if (!carrying && !(state.getBlock() instanceof AviarPerchBlock))
		{
			return;
		}

		//mirrors vanilla's order for an empty hand so any block that acts on it wins
		final BlockHitResult hit = event.getHitVec();
		final ItemInteractionResult item = state.useItemOn(
				ItemStack.EMPTY, level, player, event.getHand(), hit);
		if (item.consumesAction())
		{
			cancel(event, item.result());
			return;
		}

		if (item == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION)
		{
			final InteractionResult used = state.useWithoutItem(level, player, hit);
			if (used.consumesAction())
			{
				cancel(event, used);
				return;
			}
		}

		if (!carrying)
		{
			return;
		}

		//shoulders are synced, so the client can predict the put down
		if (!(player instanceof ServerPlayer serverPlayer))
		{
			cancel(event, InteractionResult.SUCCESS);
			return;
		}

		final BlockPos target = hit.getBlockPos().relative(hit.getDirection());
		if (putDownFromShoulder(serverPlayer, target))
		{
			cancel(event, InteractionResult.SUCCESS);
		}
	}

	//right shoulder first, the bird is left sitting where it lands
	public static boolean putDownFromShoulder(ServerPlayer player, BlockPos pos)
	{
		final AviarShoulders.Shoulder shoulder = AviarShoulders.findAviar(player);
		if (shoulder == null)
		{
			return false;
		}

		final ServerLevel level = player.serverLevel();
		final boolean placed = AviarBirdTags.spawnSitting(level, shoulder.tag().copy(),
				Vec3.atBottomCenterOf(pos), player.getYRot(), level::noCollision);
		if (placed)
		{
			shoulder.set().accept(new CompoundTag());
		}
		return placed;
	}

	private static void cancel(PlayerInteractEvent.EntityInteract event, InteractionResult result)
	{
		event.setCanceled(true);
		event.setCancellationResult(result);
	}

	private static void cancel(PlayerInteractEvent.RightClickBlock event, InteractionResult result)
	{
		event.setCanceled(true);
		event.setCancellationResult(result);
	}
}
