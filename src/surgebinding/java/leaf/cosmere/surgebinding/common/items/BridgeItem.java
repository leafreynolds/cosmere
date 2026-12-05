package leaf.cosmere.surgebinding.common.items;

import leaf.cosmere.surgebinding.common.entity.bridge.BridgeEntity;
import leaf.cosmere.surgebinding.common.registries.SurgebindingEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class BridgeItem extends Item
{
	public BridgeItem(Properties properties)
	{
		super(properties.stacksTo(1));
	}

	@Override
	public InteractionResult useOn(UseOnContext context)
	{
		Level level = context.getLevel();
		Player player = context.getPlayer();
		BlockPos ground = context.getClickedPos();
		double y = context.getClickedFace() == Direction.UP
				? context.getClickLocation().y
				: ground.getY() + 1;

		BridgeEntity bridge = SurgebindingEntityTypes.BRIDGE.get().create(level);
		if (bridge == null)
		{
			return InteractionResult.FAIL;
		}
		float yaw = player != null ? player.getYRot() : context.getRotation();
		bridge.setYRot(yaw);
		bridge.yRotO = yaw;
		//near end starts where the player clicked
		Vec3 ahead = bridge.axis().scale(BridgeEntity.LENGTH / 2);
		Vec3 click = context.getClickLocation();
		bridge.setPos(click.x + ahead.x, y, click.z + ahead.z);

		if (!fits(level, bridge))
		{
			return InteractionResult.FAIL;
		}
		if (!level.isClientSide)
		{
			level.addFreshEntity(bridge);
			level.gameEvent(player, GameEvent.ENTITY_PLACE, ground);
			context.getItemInHand().consume(1, player);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	private static boolean fits(Level level, BridgeEntity bridge)
	{
		for (var segment : bridge.getSegments())
		{
			AABB box = segment.getBoundingBox().deflate(1e-3);
			if (level.getBlockCollisions(null, box).iterator().hasNext())
			{
				return false;
			}
		}
		return true;
	}
}
