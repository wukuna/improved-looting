package com.improvedlooting;

import com.google.gson.Gson;
import java.util.*;
import net.runelite.api.*;
import net.runelite.client.config.ConfigManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ItemIconsTest
{
	@Test
	public void rejectsMalformedAndOversizeIconData()
	{
		ItemIcons store = new ItemIcons();
		store.gson = new Gson();
		for (String json : new String[] { "null", "[null]", "[{\"name\":\"Shark\",\"kind\":\"UNKNOWN\"}]",
				"[{\"name\":\"<img=1>\",\"kind\":\"HEART\"}]" })
		{
			try
			{
				store.parse(json);
				fail(json);
			}
			catch (IllegalArgumentException expected)
			{
			}
		}
	}

	@Test
	public void savingAndUndoOnlyWriteOurConfiguration()
	{
		ItemIcons store = new ItemIcons();
		store.gson = new Gson();
		store.configs = mock(ConfigManager.class);
		Map<String, String> data = new HashMap<>();
		when(store.configs.getConfiguration(eq(ImprovedLootingConfig.GROUP), anyString()))
				.thenAnswer(i -> data.get(i.getArgument(1)));
		doAnswer(i ->
		{
			data.put(i.getArgument(1), String.valueOf((Object) i.getArgument(2)));
			return null;
		}).when(store.configs).setConfiguration(eq(ImprovedLootingConfig.GROUP), anyString(), any());
		ItemIcons.Assignment a = new ItemIcons.Assignment();
		a.name = "Shark";
		a.kind = ItemIcons.Kind.HEART;
		store.save(Collections.singletonList(a));
		assertEquals(1, store.snapshot().size());
		store.undo();
		assertTrue(store.snapshot().isEmpty());
		store.undo();
		assertEquals(1, store.snapshot().size());
		verify(store.configs, never()).setConfiguration(eq("lootfilters"), anyString(), any());
		data.put(ItemIcons.KEY, "[]");
		assertTrue(store.snapshot().isEmpty());
	}
}
