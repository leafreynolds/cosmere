/*
 * File updated ~ 8 - 11 - 2023 ~ Leaf
 */

package leaf.cosmere.allomancy.common.capabilities.world;

import leaf.cosmere.allomancy.common.mists.MistOverride;
import leaf.cosmere.allomancy.common.mists.MistSchedule;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

import javax.annotation.Nullable;

public interface IScadrial extends INBTSerializable<CompoundTag>
{
	//null on client before MistStateMessage
	@Nullable
	MistSchedule schedule();

	MistOverride override();

	//server side, syncs the overworld
	void setOverride(MistOverride override);

	//0 when disabled or unscheduled
	float strengthNow();
}
