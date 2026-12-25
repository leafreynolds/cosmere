package leaf.cosmere.surgebinding.common.items;

import leaf.cosmere.surgebinding.common.Surgebinding;
import leaf.cosmere.surgebinding.common.registries.SurgebindingDataComponents;
import leaf.cosmere.surgebinding.common.registries.SurgebindingItems;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.HoneyBottleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.List;

//antiseptic, a few drops a reed so a bottle takes a stand of them
public class KnobweedSapItem extends HoneyBottleItem
{
	private static final int REGEN_TICKS = 100;
	public static final int REEDS_PER_BOTTLE = 8;
	private static final int MILK_COLOUR = 0xEFEBD8;
	public static final ResourceLocation FILL = Surgebinding.rl("fill");
	//sap rows in a full bottle
	public static final int SAP_ROWS = 6;

	public KnobweedSapItem(Properties properties)
	{
		super(properties);
	}

	public static int fill(ItemStack stack)
	{
		return stack.getOrDefault(SurgebindingDataComponents.SAP_FILL, REEDS_PER_BOTTLE);
	}

	public static boolean isFull(ItemStack stack)
	{
		return fill(stack) >= REEDS_PER_BOTTLE;
	}

	public static ItemStack withFill(int reeds)
	{
		final ItemStack stack = SurgebindingItems.KNOBWEED_SAP.get().getDefaultInstance();
		if (reeds < REEDS_PER_BOTTLE)
		{
			stack.set(SurgebindingDataComponents.SAP_FILL, reeds);
		}
		return stack;
	}

	public static int shownRows(ItemStack stack)
	{
		return isFull(stack) ? 0 : rowsFor(fill(stack));
	}

	public static int rowsFor(int reeds)
	{
		return Mth.clamp(Math.round((float) reeds * SAP_ROWS / REEDS_PER_BOTTLE), 1, SAP_ROWS - 1);
	}

	//must be full to use
	@Override
	public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand)
	{
		final ItemStack stack = player.getItemInHand(hand);
		return isFull(stack) ? super.use(level, player, hand) : InteractionResultHolder.pass(stack);
	}

	@Override
	public @NotNull ItemStack finishUsingItem(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity)
	{
		if (!level.isClientSide)
		{
			entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, REGEN_TICKS, 0));
		}
		return super.finishUsingItem(stack, level, entity);
	}

	@Override
	public boolean isBarVisible(@NotNull ItemStack stack)
	{
		return !isFull(stack);
	}

	@Override
	public int getBarWidth(@NotNull ItemStack stack)
	{
		return Mth.ceil(13f * fill(stack) / REEDS_PER_BOTTLE);
	}

	@Override
	public int getBarColor(@NotNull ItemStack stack)
	{
		return MILK_COLOUR;
	}

	@Override
	public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context,
	                            @NotNull List<Component> tooltip, @NotNull TooltipFlag flag)
	{
		if (!isFull(stack))
		{
			tooltip.add(Component.translatable("item.surgebinding.knobweed_sap.fill", fill(stack), REEDS_PER_BOTTLE));
		}
		super.appendHoverText(stack, context, tooltip, flag);
	}
}
