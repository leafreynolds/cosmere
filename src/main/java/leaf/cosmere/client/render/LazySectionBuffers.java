package leaf.cosmere.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;

import java.util.concurrent.ConcurrentHashMap;

//section buffers made on first need, empty sections cost nothing
public final class LazySectionBuffers extends ConcurrentHashMap<RenderType, VertexBuffer>
{
	@Override
	public VertexBuffer get(Object key)
	{
		final VertexBuffer buffer = super.get(key);
		if (buffer != null || !(key instanceof RenderType type))
		{
			return buffer;
		}
		if (RenderSystem.isOnRenderThreadOrInit())
		{
			return computeIfAbsent(type, t -> new VertexBuffer(VertexBuffer.Usage.STATIC));
		}
		//gl only on the render thread
		return Minecraft.getInstance().submit(() -> get(type)).join();
	}

	//before a section with blocks compiles
	public void ensureAll()
	{
		for (RenderType type : RenderType.chunkBufferLayers())
		{
			get(type);
		}
	}
}
