package leaf.cosmere.common.registration.impl;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

//liquid blocks get no item, so they can't use the block register
public class FluidDeferredRegister
{
	private final DeferredRegister<FluidType> types;
	private final DeferredRegister<Fluid> fluids;
	private final DeferredRegister<Block> blocks;

	public FluidDeferredRegister(String modid)
	{
		types = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, modid);
		fluids = DeferredRegister.create(Registries.FLUID, modid);
		blocks = DeferredRegister.create(Registries.BLOCK, modid);
	}

	public <TYPE extends FluidType, SOURCE extends BaseFlowingFluid.Source, FLOWING extends BaseFlowingFluid.Flowing,
			BLOCK extends LiquidBlock> FluidRegistryObject<TYPE, SOURCE, FLOWING, BLOCK> register(String name,
			Supplier<TYPE> type, Function<BaseFlowingFluid.Properties, SOURCE> source,
			Function<BaseFlowingFluid.Properties, FLOWING> flowing, Function<SOURCE, BLOCK> block,
			UnaryOperator<BaseFlowingFluid.Properties> properties)
	{
		//fluids and their properties point at each other
		BaseFlowingFluid.Properties[] made = new BaseFlowingFluid.Properties[1];
		DeferredHolder<FluidType, TYPE> typeHolder = types.register(name, type);
		DeferredHolder<Fluid, SOURCE> sourceHolder = fluids.register(name, () -> source.apply(made[0]));
		DeferredHolder<Fluid, FLOWING> flowingHolder = fluids.register("flowing_" + name, () -> flowing.apply(made[0]));
		DeferredHolder<Block, BLOCK> blockHolder = blocks.register(name, () -> block.apply(sourceHolder.get()));
		made[0] = properties.apply(new BaseFlowingFluid.Properties(typeHolder, sourceHolder, flowingHolder)
				.block(blockHolder));
		return new FluidRegistryObject<>(typeHolder, sourceHolder, flowingHolder, blockHolder);
	}

	public void register(IEventBus bus)
	{
		types.register(bus);
		fluids.register(bus);
		blocks.register(bus);
	}
}
