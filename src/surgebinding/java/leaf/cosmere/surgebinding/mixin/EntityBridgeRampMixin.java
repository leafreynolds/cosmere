package leaf.cosmere.surgebinding.mixin;

import leaf.cosmere.surgebinding.common.entity.bridge.BridgeEntity;
import leaf.cosmere.surgebinding.common.entity.bridge.BridgeSegment;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//players ride a tilted deck's slope, not its row boxes
@Mixin(Entity.class)
public class EntityBridgeRampMixin
{
	//how far off the slope still counts
	@Unique
	private static final double RAMP_SNAP = 0.6;

	//a carried deck is only solid from above
	@Unique
	private static final double CARRIED_LANDING = 0.5;

	@Inject(at = @At("HEAD"), method = "canCollideWith", cancellable = true)
	private void cosmere$passBridgeSteps(Entity other, CallbackInfoReturnable<Boolean> cir)
	{
		if (!(other instanceof BridgeSegment segment))
		{
			return;
		}
		Entity self = (Entity) (Object) this;
		BridgeEntity bridge = segment.getParent();
		//its crew and itself move with it
		if (self == bridge || self.getVehicle() == bridge)
		{
			cir.setReturnValue(false);
		}
		else if (bridge.isCarried() && self.getY() < segment.getBoundingBox().maxY - CARRIED_LANDING)
		{
			cir.setReturnValue(false);
		}
		//row boxes trip feet on the ramp
		else if (self instanceof Player player && cosmere$onRamp(player, bridge))
		{
			cir.setReturnValue(false);
		}
	}

	@Inject(at = @At("RETURN"), method = "collide", cancellable = true)
	private void cosmere$rideBridgeRamp(Vec3 movement, CallbackInfoReturnable<Vec3> cir)
	{
		if (!((Object) this instanceof Player player) || !cosmere$canRide(player))
		{
			return;
		}
		Vec3 moved = cir.getReturnValue();
		//jumping off the deck isn't held down
		if (movement.y > 0)
		{
			cosmere$bumpUnderDeck(player, moved, cir);
			return;
		}
		double x = player.getX() + moved.x;
		double z = player.getZ() + moved.z;
		double before = player.getY();
		double after = before + moved.y;
		double reach = BridgeEntity.LENGTH / 2 + 1;
		AABB around = player.getBoundingBox().move(moved).inflate(reach, 1, reach);
		for (BridgeEntity bridge : player.level().getEntitiesOfClass(BridgeEntity.class, around))
		{
			double top = bridge.deckTopAt(x, z, player.getBbWidth() / 2);
			if (Double.isNaN(top))
			{
				continue;
			}
			//walking keeps feet on a slope, falling lands on it
			boolean tilted = cosmere$tilted(bridge);
			boolean walking = tilted && player.onGround() && Math.abs(top - after) <= RAMP_SNAP;
			boolean landing = tilted && before >= top - 0.1 && after <= top;
			//a deck that moved up round the feet lifts them
			boolean inside = before < top && before > top - BridgeEntity.DECK_HEIGHT - 0.05;
			if (!walking && !landing && !inside)
			{
				continue;
			}
			double dy = top - before;
			AABB onSlope = player.getBoundingBox().move(moved.x, dy, moved.z).deflate(1e-3);
			if (!player.level().noBlockCollision(player, onSlope))
			{
				continue;
			}
			player.resetFallDistance();
			cir.setReturnValue(new Vec3(moved.x, dy, moved.z));
			return;
		}
	}

	//a jump under it stops at the underside
	@Unique
	private static void cosmere$bumpUnderDeck(Player player, Vec3 moved, CallbackInfoReturnable<Vec3> cir)
	{
		double reach = BridgeEntity.LENGTH / 2 + 1;
		AABB box = player.getBoundingBox();
		for (BridgeEntity bridge : player.level().getEntitiesOfClass(BridgeEntity.class, box.inflate(reach, 3, reach)))
		{
			if (!bridge.isCarried())
			{
				continue;
			}
			double top = bridge.deckTopAt(player.getX(), player.getZ(), player.getBbWidth() / 2);
			double underside = top - BridgeEntity.DECK_HEIGHT;
			if (Double.isNaN(top) || player.getY() >= underside)
			{
				continue;
			}
			double room = Math.max(0, underside - box.maxY);
			if (moved.y > room)
			{
				cir.setReturnValue(new Vec3(moved.x, room, moved.z));
				player.setDeltaMovement(player.getDeltaMovement().multiply(1, 0, 1));
				return;
			}
		}
	}

	@Unique
	private static boolean cosmere$onRamp(Player player, BridgeEntity bridge)
	{
		if (!cosmere$canRide(player) || !cosmere$tilted(bridge))
		{
			return false;
		}
		//held until the whole body is off
		double top = bridge.deckTopAt(player.getX(), player.getZ(), player.getBbWidth() / 2);
		return !Double.isNaN(top) && player.getY() >= top - RAMP_SNAP;
	}

	@Unique
	private static boolean cosmere$canRide(Player player)
	{
		return !player.isPassenger() && !player.getAbilities().flying;
	}

	@Unique
	private static boolean cosmere$tilted(BridgeEntity bridge)
	{
		return bridge.rise() != 0;
	}
}
