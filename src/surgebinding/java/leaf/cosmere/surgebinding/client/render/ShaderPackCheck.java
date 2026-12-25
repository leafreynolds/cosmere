package leaf.cosmere.surgebinding.client.render;

import leaf.cosmere.api.CosmereAPI;

import java.lang.reflect.Method;

//iris lookup by reflection
public final class ShaderPackCheck
{
	private static final String API = "net.irisshaders.iris.api.v0.IrisApi";

	private static boolean looked;
	private static Object api;
	private static Method inUse;

	private ShaderPackCheck()
	{
	}

	public static boolean active()
	{
		if (!looked)
		{
			looked = true;
			find();
		}
		if (inUse == null)
		{
			return false;
		}
		try
		{
			return (boolean) inUse.invoke(api);
		}
		catch (ReflectiveOperationException | RuntimeException e)
		{
			CosmereAPI.logger.warn("Iris api call failed, storm haze assumes no shaderpack", e);
			inUse = null;
			return false;
		}
	}

	private static void find()
	{
		try
		{
			final Class<?> type = Class.forName(API);
			api = type.getMethod("getInstance").invoke(null);
			inUse = type.getMethod("isShaderPackInUse");
		}
		catch (ClassNotFoundException e)
		{
			inUse = null;
		}
		catch (ReflectiveOperationException | RuntimeException e)
		{
			CosmereAPI.logger.warn("Iris found but its api could not be read?", e);
			inUse = null;
		}
	}
}
