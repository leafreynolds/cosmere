/*
 * File updated ~ 29 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.sandmastery.common.items;

import leaf.cosmere.api.Manifestations;
import leaf.cosmere.common.cap.entity.SpiritwebCapability;
import leaf.cosmere.common.items.BaseItem;
import leaf.cosmere.common.properties.PropTypes;
import leaf.cosmere.sandmastery.common.capabilities.SandmasterySpiritwebSubmodule;
import leaf.cosmere.sandmastery.common.config.SandmasteryConfigs;
import leaf.cosmere.sandmastery.common.registries.SandmasteryAttributes;
import leaf.cosmere.sandmastery.common.registries.SandmasteryDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nonnull;

//holds water for hydration, kept in its own component so it never counts as investiture
public class QidoItem extends BaseItem
{
	public QidoItem()
	{
		super(PropTypes.Items.ONE.get());
	}

	/**
	 * @param fillPercent ranges from 0 to 1
	 * @return ItemStack of a qido with specified fill percentage
	 */
	public ItemStack getFilledQido(float fillPercent)
	{
		ItemStack qido = new ItemStack(this);
		setWater(qido, Math.round(fillPercent * getMaxWater(qido)));
		return qido;
	}

	public void addFilled(CreativeModeTab.Output output)
	{
		output.accept(getFilledQido(1f));
	}

	public int getWater(ItemStack stack)
	{
		return stack.getOrDefault(SandmasteryDataComponents.QIDO_WATER.get(), 0);
	}

	public void setWater(ItemStack stack, int water)
	{
		final int clamped = Mth.clamp(water, 0, getMaxWater(stack));
		if (clamped == 0)
		{
			stack.remove(SandmasteryDataComponents.QIDO_WATER.get());
		}
		else
		{
			stack.set(SandmasteryDataComponents.QIDO_WATER.get(), clamped);
		}
	}

	public int getMaxWater(ItemStack stack)
	{
		return SandmasteryConfigs.SERVER.QIDO_MAX_FILL.get();
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level pLevel, Player pPlayer, InteractionHand pUsedHand)
	{
		ItemStack itemStack = pPlayer.getItemInHand(pUsedHand);

		if (pPlayer.isCrouching())
		{
			BlockPos pos = getPlayerPOVHitResult(pLevel, pPlayer, ClipContext.Fluid.WATER).getBlockPos();
			BlockState state = pLevel.getBlockState(pos);
			if (state.is(Blocks.WATER))
			{
				pLevel.playSound(pPlayer, pPlayer.getX(), pPlayer.getY(), pPlayer.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0F, 1.0F);
				setWater(itemStack, getMaxWater(itemStack));
			}
		}
		else
		{
			if (getWater(itemStack) <= 0)
			{
				return InteractionResultHolder.pass(itemStack);
			}
			SpiritwebCapability.get(pPlayer).ifPresent(spiritweb ->
			{
				SpiritwebCapability data = (SpiritwebCapability) spiritweb;

				if (data.getLiving().getAttribute(SandmasteryAttributes.RIBBONS.getHolder()).getBaseValue() < 1)
				{
					return;
				}

				pPlayer.startUsingItem(pUsedHand);
			});
		}

		return InteractionResultHolder.consume(itemStack);
	}

	@Override
	public void onUseTick(Level pLevel, LivingEntity pLivingEntity, ItemStack pStack, int pRemainingUseDuration)
	{
		if (!pLivingEntity.isCrouching())
		{
			int availableWater = getWater(pStack);
			if (availableWater == 0)
			{
				pLivingEntity.stopUsingItem();
				return;
			}
			SpiritwebCapability.get(pLivingEntity).ifPresent(spiritweb ->
			{
				SpiritwebCapability data = (SpiritwebCapability) spiritweb;
				SandmasterySpiritwebSubmodule sb = (SandmasterySpiritwebSubmodule) data.getSubmodule(Manifestations.ManifestationTypes.SANDMASTERY);

				int increasePerTick = Math.min(50, availableWater);
				int playerHydration = sb.getHydrationLevel();
				final int maxPlayerHydration = SandmasteryConfigs.SERVER.MAX_HYDRATION.get();

				if (playerHydration == maxPlayerHydration)
				{
					return;
				}
				if ((increasePerTick + playerHydration) > maxPlayerHydration)
				{
					increasePerTick = maxPlayerHydration - playerHydration;
				}

				sb.adjustHydration(increasePerTick);
				setWater(pStack, availableWater - increasePerTick);
			});
		}
		super.onUseTick(pLevel, pLivingEntity, pStack, pRemainingUseDuration);
	}

	@Nonnull
	@Override
	public UseAnim getUseAnimation(ItemStack pStack)
	{
		return UseAnim.DRINK;
	}

	@Override
	public int getUseDuration(ItemStack pStack, LivingEntity entity)
	{
		return 16000;
	}

	@Override
	public boolean isBarVisible(@NotNull ItemStack stack)
	{
		return getWater(stack) > 0;
	}

	@Override
	public int getBarWidth(@NotNull ItemStack stack)
	{
		return getBarWidth(getWater(stack), getMaxWater(stack));
	}

	@Override
	public int getBarColor(@NotNull ItemStack stack)
	{
		return getBarColour(getWater(stack), getMaxWater(stack));
	}
}
