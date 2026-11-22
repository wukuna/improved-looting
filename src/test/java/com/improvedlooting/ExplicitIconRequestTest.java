package com.improvedlooting;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.util.AsyncBufferedImage;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ExplicitIconRequestTest
{
	@Test
	public void explicitIconsWorkWithoutLegacySharingAndCannotApplyMenuEffects()
	{
		MenuProviderTest.Fixture fixture = new MenuProviderTest.Fixture();
		when(fixture.provider.config.shareMenuIcons()).thenReturn(false);
		when(fixture.provider.config.prioritizeLoot()).thenReturn(true);
		fixture.filter("rule(true){icon=CurrentItem();menuSort=25;menuTextColor=\"#ff0000\";}");
		AsyncBufferedImage image = new AsyncBufferedImage(fixture.provider.thread, 16, 16, BufferedImage.TYPE_INT_ARGB);
		image.loaded();
		when(fixture.provider.icons.items.getImage(385)).thenReturn(image);
		Map<String, Object> status = new HashMap<>();
		fixture.provider.onPluginMessage(new PluginMessage("improved-looting", "provider-status-v1", status));
		assertEquals(false, status.get("enabled"));
		status.put("iconsOnly", true);
		fixture.provider.onPluginMessage(new PluginMessage("improved-looting", "provider-status-v1", status));
		assertEquals(true, status.get("enabled"));
		assertEquals("unavailable", fixture.request().get("status"));
		Map<String, Object> data = request(fixture);
		assertEquals("ok", data.get("status"));
		Map<?, ?> display = (Map<?, ?>) data.get("display");
		assertEquals(0, display.get("menuSort"));
		assertNull(display.get("menuTextColor"));
		assertNotNull(fixture.supplier(data).get().join());
		assertFalse(fixture.provider.config.shareMenuIcons());
		verify(fixture.provider.client, never()).getMenu();
	}

	@Test
	public void explicitIconLoadsStillCancelOnReload()
	{
		MenuProviderTest.Fixture fixture = new MenuProviderTest.Fixture();
		when(fixture.provider.config.shareMenuIcons()).thenReturn(false);
		AsyncBufferedImage image = new AsyncBufferedImage(fixture.provider.thread, 16, 16, BufferedImage.TYPE_INT_ARGB);
		when(fixture.provider.icons.items.getImage(385)).thenReturn(image);
		CompletableFuture<BufferedImage> future = fixture.supplier(request(fixture)).get();
		assertFalse(future.isDone());
		fixture.provider.clear();
		assertNull(future.join());
		image.loaded();
		assertNull(future.join());
	}

	private Map<String, Object> request(MenuProviderTest.Fixture fixture)
	{
		Map<String, Object> data = new HashMap<>();
		data.put("worldViewId", 0);
		data.put("x", 0);
		data.put("y", 0);
		data.put("z", 0);
		data.put("itemId", 385);
		data.put("iconsOnly", true);
		fixture.provider.onPluginMessage(new PluginMessage("improved-looting", "resolved-display-request-v1", data));
		return data;
	}
}
