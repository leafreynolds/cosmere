/*
 * File updated ~ 30 - 11 - 2026 ~ Leaf
 */

package leaf.cosmere.common.registry;

import com.mojang.serialization.Codec;
import leaf.cosmere.api.investiture.StoredInvestiture;
import leaf.cosmere.common.Cosmere;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public final class CosmereDataComponents
{
	public static final DeferredRegister.DataComponents DATA_COMPONENTS =
			DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Cosmere.MODID);

	//every kind of investiture an item holds, amounts in InvestitureUnits
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<StoredInvestiture>>> STORED_INVESTITURE =
			DATA_COMPONENTS.registerComponentType(
					"stored_investiture",
					builder -> builder
							.persistent(StoredInvestiture.LIST_CODEC)
							.networkSynchronized(StoredInvestiture.LIST_STREAM_CODEC));

	//game time the stored amounts were last written, leak/decay are worked out from here
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> INVESTITURE_SETTLED_AT =
			DATA_COMPONENTS.registerComponentType(
					"investiture_settled_at",
					builder -> builder
							.persistent(Codec.LONG)
							.networkSynchronized(ByteBufCodecs.VAR_LONG));

	private CosmereDataComponents()
	{
	}
}
