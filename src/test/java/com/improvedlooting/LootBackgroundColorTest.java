package com.improvedlooting;

import java.awt.Color;
import net.runelite.client.config.RuneLiteConfig;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class LootBackgroundColorTest
{
	@Test
	public void nativeBackgroundFollowsRuneLiteAndPreservesCustomAndOsrsThemes()
	{
		ImprovedLootingConfig config = mock(ImprovedLootingConfig.class, CALLS_REAL_METHODS);
		RuneLiteConfig runeLite = mock(RuneLiteConfig.class);
		when(runeLite.overlayBackgroundColor()).thenReturn(Color.BLUE, Color.GREEN);
		assertEquals(Color.BLUE, LootCardPainter.background(config, runeLite));
		assertEquals(Color.GREEN, LootCardPainter.background(config, runeLite));
		when(config.cardTheme()).thenReturn(ImprovedLootingConfig.CardTheme.OSRS);
		assertEquals(new Color(55, 44, 28), LootCardPainter.background(config, runeLite));
		when(config.cardBackgroundColor()).thenReturn(Color.RED);
		assertEquals(Color.RED, LootCardPainter.background(config, runeLite));
	}
}
