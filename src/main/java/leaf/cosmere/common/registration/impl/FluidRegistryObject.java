package leaf.cosmere.common.registration.impl;

import leaf.cosmere.common.registration.INamedEntry;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;

public class FluidRegistryObject<TYPE extends FluidType, SOURCE extends BaseFlowingFluid.Source,
		FLOWING extends BaseFlowingFluid.Flowing, BLOCK extends LiquidBlock> implements INamedEntry
{
	private final DeferredHolder<FluidType, TYPE> type;
	private final DeferredHolder<Fluid, SOURCE> source;
	private final DeferredHolder<Fluid, FLOWING> flowing;
	private final DeferredHolder<Block, BLOCK> block;

	public FluidRegistryObject(DeferredHolder<FluidType, TYPE> type, DeferredHolder<Fluid, SOURCE> source,
	                           DeferredHolder<Fluid, FLOWING> flowing, DeferredHolder<Block, BLOCK> block)
	{
		this.type = type;
		this.source = source;
		this.flowing = flowing;
		this.block = block;
	}

	public TYPE getType()
	{
		return type.get();
	}

	public SOURCE getSource()
	{
		return source.get();
	}

	public FLOWING getFlowing()
	{
		return flowing.get();
	}

	public BLOCK getBlock()
	{
		return block.get();
	}

	@Override
	public String getInternalRegistryName()
	{
		return source.getId().getPath();
	}
}
