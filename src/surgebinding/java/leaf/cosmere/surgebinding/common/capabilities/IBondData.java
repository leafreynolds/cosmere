package leaf.cosmere.surgebinding.common.capabilities;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.util.INBTSerializable;

import java.util.UUID;

public interface IBondData extends INBTSerializable<CompoundTag>
{
	UUID getBondedEntity();

	String getBondedName();

	boolean isBonded();

	void setBondedEntity(LivingEntity entity);

	void setEmptyBond();

	int bondTicks();

	//bond progress is saved in steps so the stack isn't rewritten every tick
	int BOND_TICK_STEP = 20;

	void tickBondUp(int ticks);

	void resetBondTicks();
}
