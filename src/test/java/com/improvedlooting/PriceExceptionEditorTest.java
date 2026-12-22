package com.improvedlooting;

import com.improvedlooting.PriceException.Group;
import com.improvedlooting.PriceException.Target;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.config.ConfigProfile;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class PriceExceptionEditorTest
{
	@Test
	public void addUpdateRemoveAndReopenWithoutSavingWhenOpened() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			Map<String, String> saved = new HashMap<>();
			LootPreferences prefs = LootDisplayOptionsTest.preferences(saved);
			PriceExceptionEditor panel = new PriceExceptionEditor(new ItemSearch(), prefs);
			assertTrue(saved.isEmpty());
			assertTrue(panel.picker.isVisible());
			panel.picker.select(new ItemSearch.Choice(ItemID.CHAOSRUNE, "Chaos rune"));
			panel.hide.setText("3");
			panel.show.setText("4");
			panel.show.postActionEvent();
			assertEquals(3, prefs.snapshot().pricesById.get(ItemID.CHAOSRUNE).hideUpTo);
			panel.group.setSelectedItem(Group.BONES);
			assertFalse(panel.picker.isVisible());
			panel.minimum.setSelectedItem(Target.BIG);
			panel.show.setText("1");
			panel.save.doClick();
			panel.group.setSelectedItem(Group.ASHES);
			panel.minimum.setSelectedItem(Target.VILE);
			panel.show.setText("1");
			panel.save.doClick();
			assertEquals(3, prefs.snapshot().priceExceptions.size());
			panel.close();
			prefs = LootDisplayOptionsTest.preferences(saved);
			panel = new PriceExceptionEditor(new ItemSearch(), prefs);
			panel.rules.setSelectedIndex(0);
			assertEquals(ItemID.CHAOSRUNE, panel.picker.selected().id);
			panel.hide.setText("2");
			panel.save.doClick();
			assertEquals(2, prefs.snapshot().pricesById.get(ItemID.CHAOSRUNE).hideUpTo);
			panel.rules.setSelectedIndex(1);
			assertEquals(Target.BIG, panel.minimum.getSelectedItem());
			panel.remove.doClick();
			assertFalse(prefs.snapshot().pricesById.containsKey(ItemID.DRAGON_BONES));
			assertTrue(prefs.snapshot().pricesById.containsKey(ItemID.INFERNAL_ASHES));
			panel.close();
		});
	}

	@Test
	public void invalidQuantitiesAndStaleEditorsNeverWrite() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			Map<String, String> saved = new HashMap<>();
			LootPreferences prefs = LootDisplayOptionsTest.preferences(saved);
			PriceExceptionEditor panel = new PriceExceptionEditor(new ItemSearch(), prefs);
			panel.group.setSelectedItem(Group.RUNES);
			panel.show.setText("3");
			for (String invalid : new String[] { "3", "5", "-1", "abc", "999999999999" })
			{
				panel.hide.setText(invalid);
				panel.save.doClick();
				assertTrue(saved.isEmpty());
			}
			panel.hide.setText("1");
			prefs.labelHidden(ItemID.BONES, true);
			String previous = saved.get(LootPreferences.KEY);
			panel.save.doClick();
			assertEquals(previous, saved.get(LootPreferences.KEY));
			panel.close();
			panel = new PriceExceptionEditor(new ItemSearch(), prefs);
			panel.group.setSelectedItem(Group.RUNES);
			panel.show.setText("2");
			when(prefs.configs.getProfile()).thenReturn(mock(ConfigProfile.class));
			panel.save.doClick();
			assertEquals(previous, saved.get(LootPreferences.KEY));
			panel.close();
		});
	}

	@Test
	public void exceptionEditorFitsRuneLiteTheme() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			try
			{
				UIManager.setLookAndFeel(new net.runelite.client.ui.laf.RuneLiteLAF());
				LootPreferences prefs = LootDisplayOptionsTest.preferences(new HashMap<>());
				prefs.setPriceExceptions(prefs.revision(), java.util.List.of(
						new PriceException(Target.ITEM, ItemID.CHAOSRUNE, "Chaos rune", 3, 4),
						new PriceException(Target.RUNES, 0, null, 0, 5),
						new PriceException(Target.BIG, 0, null, 0, 1),
						new PriceException(Target.VILE, 0, null, 0, 1)));
				PriceExceptionEditor panel = new PriceExceptionEditor(new ItemSearch(), prefs);
				panel.setSize(474, 548);
				for (int i : new int[] { 0, 2 })
				{
					panel.rules.setSelectedIndex(i);
					layout(panel);
					assertTrue(panel.hide.getWidth() > 125);
					assertTrue(panel.save.getHeight() > 0);
					BufferedImage image = new BufferedImage(474, 548, BufferedImage.TYPE_INT_RGB);
					Graphics2D graphics = image.createGraphics();
					panel.printAll(graphics);
					graphics.dispose();
					ImageIO.write(image, "png", new File("build/price-exceptions-" + i + ".png"));
				}
				panel.close();
			}
			catch (Exception ex)
			{
				throw new AssertionError(ex);
			}
		});
	}

	private void layout(Container parent)
	{
		parent.doLayout();
		for (Component child : parent.getComponents())
			if (child instanceof Container)
				layout((Container) child);
	}
}
