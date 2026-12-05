package leaf.cosmere.surgebinding.common.entity.bridge;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.entity.PartEntity;

public class BridgeSegment extends PartEntity<BridgeEntity>
{
	private final EntityDimensions size;

	public BridgeSegment(BridgeEntity bridge, float width, float height)
	{
		super(bridge);
		size = EntityDimensions.fixed(width, height);
		refreshDimensions();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder)
	{
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag)
	{
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag)
	{
	}

	@Override
	public EntityDimensions getDimensions(Pose pose)
	{
		return size;
	}

	//carried decks are one way from below
	@Override
	public boolean canBeCollidedWith()
	{
		return true;
	}

	@Override
	public boolean isPickable()
	{
		return true;
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand)
	{
		return getParent().interact(player, hand);
	}

	@Override
	public boolean hurt(DamageSource source, float amount)
	{
		return !isInvulnerableTo(source) && getParent().hurt(source, amount);
	}

	@Override
	public boolean skipAttackInteraction(Entity attacker)
	{
		return getParent().skipAttackInteraction(attacker);
	}

	@Override
	public ItemStack getPickResult()
	{
		return getParent().getPickResult();
	}

	@Override
	public boolean is(Entity entity)
	{
		return this == entity || getParent() == entity;
	}

	@Override
	public boolean shouldBeSaved()
	{
		return false;
	}
}
