/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.surgebinding.common.items;

import leaf.cosmere.api.helpers.TimeHelper;
import leaf.cosmere.api.text.StringHelper;
import leaf.cosmere.api.text.TextHelper;
import leaf.cosmere.surgebinding.common.capabilities.BondableRadiantShardData;
import leaf.cosmere.surgebinding.common.capabilities.IBondData;
import leaf.cosmere.surgebinding.common.capabilities.RadiantShardData;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.UUID;

public class ShardbladeItem extends SwordItem implements IRadiantShardItem, IBondableItem, ISummonableItem
{
	protected final float attackDamage;
	protected final float attackSpeedIn;

	//every block breaks as fast as stone under a stone pickaxe
	private static final float SPEED_PER_HARDNESS = Tiers.STONE.getSpeed() / Blocks.STONE.defaultDestroyTime();

	public ShardbladeItem(Tier tier, int attackDamageIn, float attackSpeedIn, Properties builderIn)
	{
		this(tier, attackDamageIn, attackSpeedIn, builderIn, SwordItem.createAttributes(tier, attackDamageIn, attackSpeedIn));
	}

	protected ShardbladeItem(Tier tier, int attackDamageIn, float attackSpeedIn, Properties builderIn, ItemAttributeModifiers modifiers)
	{
		super(tier, builderIn.attributes(modifiers));
		this.attackDamage = attackDamageIn + tier.getAttackDamageBonus();
		this.attackSpeedIn = attackSpeedIn;
	}

	//Shards can't be enchanted
	@Override
	public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment)
	{
		return false;
	}

	@Override
	public int getEnchantmentValue(ItemStack itemStack)
	{
		return 0;
	}

	@Override
	public boolean isEnchantable(ItemStack itemStack)
	{
		return false;
	}

	@Override
	public boolean isFoil(ItemStack itemStack)
	{
		//no shiny.
		return false;
	}

	//speed grows with hardness so obsidian falls as fast as dirt
	@Override
	public float getDestroySpeed(ItemStack stack, BlockState state)
	{
		final float hardness = state.getBlock().defaultDestroyTime();
		//never zero, vanilla divides speed by hardness and 0/0 is NaN
		return hardness > 0 ? hardness * SPEED_PER_HARDNESS : 1f;
	}

	//slices cleanly, stone comes away as stone
	@Override
	public int getEnchantmentLevel(ItemStack stack, Holder<Enchantment> enchantment)
	{
		final int level = super.getEnchantmentLevel(stack, enchantment);
		return enchantment.is(Enchantments.SILK_TOUCH) ? Math.max(1, level) : level;
	}

	//loot tables test silk touch through this
	@Override
	public ItemEnchantments getAllEnchantments(ItemStack stack, HolderLookup.RegistryLookup<Enchantment> lookup)
	{
		final ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(super.getAllEnchantments(stack, lookup));
		lookup.get(Enchantments.SILK_TOUCH).ifPresent(silk ->
				enchantments.set(silk, Math.max(1, enchantments.getLevel(silk))));
		return enchantments.toImmutable();
	}

	@Override
	public boolean isCorrectToolForDrops(ItemStack stack, BlockState state)
	{
		return true;
	}

	//bond data changes shouldn't replay the equip animation
	@Override
	public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged)
	{
		return slotChanged || !oldStack.is(newStack.getItem());
	}

	@Override
	public BondableRadiantShardData getShardData(ItemStack stack)
	{
		return RadiantShardData.load(stack, createShardData(stack));
	}

	@Override
	public BondableRadiantShardData createShardData(ItemStack stack)
	{
		return new BondableRadiantShardData(stack);
	}

	@Override
	public void bond(ItemStack stack, Player entity)
	{
		BondableRadiantShardData data = getShardData(stack);
		// if bonded, then don't bond again
		if (data.isBonded())
		{
			return;
		}

		data.setBondedEntity(entity);
	}

	@Override
	public void releaseBond(ItemStack stack)
	{
		BondableRadiantShardData data = getShardData(stack);
		if (data.isBonded())
		{
			data.setEmptyBond();
		}
	}

	@Override
	public int bondTime()
	{
		return (int) TimeHelper.MinutesToSeconds(30.0) * 20;
	}

	@Override
	public boolean canSummonDismiss(LivingEntity player, ItemStack stack)
	{
		return isBondedTo(stack, player);
	}

	//a living blade comes at once, a dead one takes ten heartbeats
	public int summonHeartbeats(ItemStack stack)
	{
		return isLiving(stack) ? 0 : ShardbladeSummons.HEARTBEATS;
	}

	@Override
	public void inventoryTick(ItemStack pStack, Level pLevel, Entity pEntity, int pItemSlot, boolean pIsSelected)
	{
		//bonding and appearance are persisted on the server and reach the client through the component
		if (!pLevel.isClientSide)
		{
			seedShardData(pStack);

			BondableRadiantShardData data = getShardData(pStack);
			if (pEntity instanceof Player player)
			{
				if (!data.isBonded())
				{
					if (data.isLiving() || data.bondTicks() >= bondTime())
					{
						bond(pStack, player);
					}
					else if (pLevel.getGameTime() % IBondData.BOND_TICK_STEP == 0)
					{
						data.tickBondUp(IBondData.BOND_TICK_STEP);
					}
				}
			}
			else
			{
				data.resetBondTicks();
			}
		}
		super.inventoryTick(pStack, pLevel, pEntity, pItemSlot, pIsSelected);
	}

	@Override
	public void appendHoverText(ItemStack pStack, TooltipContext pContext, List<Component> pTooltipComponents, TooltipFlag pIsAdvanced)
	{
		final BondableRadiantShardData data = getShardData(pStack);
		String attunedPlayerName = data.getBondedName();
		UUID attunedPlayer = data.getBondedEntity();
		if (attunedPlayer != null)
		{
			pTooltipComponents.add(TextHelper.createText(attunedPlayerName));
		}

		if (data.getOrder() != null)
		{
			pTooltipComponents.add(TextHelper.createText(StringHelper.fixCapitalisation(data.getOrder().getName())));
		}
	}
}
