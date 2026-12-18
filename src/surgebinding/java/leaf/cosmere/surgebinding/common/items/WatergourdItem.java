package leaf.cosmere.surgebinding.common.items;

import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

//settles a sick stomach
//invested things are just a bit better and hardier than those that aren't
public class WatergourdItem extends Item
{
	public WatergourdItem(Properties properties)
	{
		super(properties);
	}

	@Override
	public @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack)
	{
		return UseAnim.DRINK;
	}

	@Override
	public @NotNull ItemStack finishUsingItem(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity)
	{
		if (!level.isClientSide)
		{
			entity.removeEffect(MobEffects.HUNGER);
			entity.removeEffect(MobEffects.CONFUSION);
		}
		return super.finishUsingItem(stack, level, entity);
	}
}
