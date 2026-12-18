package leaf.cosmere.mixin;

import leaf.cosmere.client.render.LazySectionBuffers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.mojang.blaze3d.vertex.VertexBuffer;

import java.util.Map;
import java.util.stream.Collector;
import java.util.stream.Stream;

//vanilla makes every buffer up front, tall worlds stall on join
@Mixin(SectionRenderDispatcher.RenderSection.class)
public class RenderSectionMixin
{
	@Shadow
	@Final
	private Map<RenderType, VertexBuffer> buffers;

	@Redirect(
			method = "<init>",
			at = @At(
					value = "INVOKE",
					target = "Ljava/util/stream/Stream;collect(Ljava/util/stream/Collector;)Ljava/lang/Object;"))
	private Object cosmere$lazyBuffers(Stream<?> stream, Collector<?, ?, ?> collector)
	{
		return new LazySectionBuffers();
	}

	//only sections with blocks get buffers
	@ModifyVariable(method = "createCompileTask", at = @At("STORE"))
	private RenderChunkRegion cosmere$buffersForBlocks(RenderChunkRegion region)
	{
		if (region != null && buffers instanceof LazySectionBuffers lazy)
		{
			lazy.ensureAll();
		}
		return region;
	}
}
