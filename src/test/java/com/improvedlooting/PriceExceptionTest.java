package com.improvedlooting;

import com.improvedlooting.PriceException.Target;
import com.improvedlooting.rs2f.model.ItemFacts;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.TileItem;
import net.runelite.api.events.ItemDespawned;
import net.runelite.api.events.ItemSpawned;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.plugins.skillcalculator.skills.PrayerAction;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class PriceExceptionTest
{
	private final LootRuntimeTest.Fixture f = new LootRuntimeTest.Fixture("rule(true){}");
	private final Map<String, String> saved = new HashMap<>();
	private final LootPreferences prefs = LootDisplayOptionsTest.preferences(saved);

	private void rules(PriceException... rules)
	{
		f.loot.preferences = prefs;
		prefs.setPriceExceptions(prefs.revision(), List.of(rules));
		when(f.loot.config.minimumLabelValue()).thenReturn(350);
	}

	private PriceException group(Target target, int hide, int show)
	{
		return new PriceException(target, 0, null, hide, show);
	}

	private PriceException chaos(int hide, int show)
	{
		return new PriceException(Target.ITEM, ItemID.CHAOSRUNE, "Chaos rune", hide, show);
	}

	private GroundLoot.Entry pile(int id, long quantity, long ge)
	{
		TileItem item = f.item(id, 1, 250);
		GroundLoot.Entry e = new GroundLoot.Entry(f.tile, item);
		e.facts = ItemFacts.builder().name("Item").id(id).quantity(1).tradeable(true).gePrice(ge).haPrice(1).build();
		e.display = f.loot.filters.snapshot().program.evaluate(e.facts);
		e.renderQuantity = quantity;
		return e;
	}

	@Test
	public void inclusiveStackBoundariesUseSelectedPriceInTheGap()
	{
		rules(chaos(3, 6));
		assertTrue(f.loot.labelHidden(pile(ItemID.CHAOSRUNE, 3, 1000)));
		assertFalse(f.loot.labelHidden(pile(ItemID.CHAOSRUNE, 5, 70)));
		assertTrue(f.loot.labelHidden(pile(ItemID.CHAOSRUNE, 5, 69)));
		when(f.loot.config.priceSource()).thenReturn(ImprovedLootingConfig.PriceSource.HIGH_ALCHEMY);
		assertTrue(f.loot.labelHidden(pile(ItemID.CHAOSRUNE, 5, 1000)));
		assertFalse(f.loot.labelHidden(pile(ItemID.CHAOSRUNE, 6, 0)));
		assertFalse(f.loot.locallyHidden(pile(ItemID.CHAOSRUNE, 6, 0)));
		when(f.loot.config.minimumLabelValue()).thenReturn(0);
		assertTrue(f.loot.labelHidden(pile(ItemID.CHAOSRUNE, 1, 1000)));
	}

	@Test
	public void specificItemsWinOverGroupRulesInEitherOrder()
	{
		PriceException exact = chaos(3, 4);
		PriceException runes = group(Target.RUNES, 0, 2);
		for (boolean first : new boolean[] { true, false })
		{
			rules(first ? exact : runes, first ? runes : exact);
			assertTrue(f.loot.labelHidden(pile(ItemID.CHAOSRUNE, 3, 999)));
			assertFalse(f.loot.labelHidden(pile(ItemID.CHAOSRUNE, 4, 1)));
			assertFalse(f.loot.labelHidden(pile(ItemID.LAVARUNE, 2, 1)));
			assertFalse(f.loot.labelHidden(pile(ItemID.AIRRUNE, 2, 1)));
			assertTrue(f.loot.labelHidden(pile(ItemID.AIRRUNE, 1, 1)));
			assertTrue(f.loot.labelHidden(pile(ItemID.NAILS_RUNE, 50, 1)));
			assertTrue(f.loot.labelHidden(pile(ItemID.BLANKRUNE, 50, 1)));
		}
	}

	@Test
	public void prayerGroupsIncludeEqualXpAndNeverCrossOver()
	{
		rules(group(Target.BIG, 0, 1), group(Target.VILE, 0, 1));
		assertTrue(f.loot.labelHidden(pile(ItemID.BONES, 10, 1)));
		assertTrue(f.loot.labelHidden(pile(ItemID.FIENDISH_ASHES, 1, 1)));
		assertFalse(f.loot.labelHidden(pile(ItemID.BIG_BONES, 1, 1)));
		assertFalse(f.loot.labelHidden(pile(ItemID.TBWT_JOGRE_BONES, 1, 1)));
		assertFalse(f.loot.labelHidden(pile(ItemID.VILE_ASHES, 1, 1)));
		assertFalse(f.loot.labelHidden(pile(ItemID.INFERNAL_ASHES, 1, 1)));
		assertFalse(f.loot.labelHidden(pile(ItemID.DRAGON_BONES_SUPERIOR, 1, 1)));
		rules(group(Target.DRAGON, 1, 0), group(Target.BIG, 0, 1));
		assertTrue(f.loot.labelHidden(pile(ItemID.WYVERN_BONES, 1, 9999)));
		assertFalse(f.loot.labelHidden(pile(ItemID.BIG_BONES, 1, 1)));
		assertTrue(f.loot.labelHidden(pile(ItemID.INFERNAL_ASHES, 1, 1)));
	}

	@Test
	public void everyPrayerTierAgreesWithRuneLiteBaseExperience()
	{
		Map<Integer, Float> xp = new HashMap<>();
		for (PrayerAction action : PrayerAction.values())
			xp.put(action.getItemId(), action.getXp());
		for (Target from : Target.values())
		{
			if (from.group != PriceException.Group.BONES && from.group != PriceException.Group.ASHES)
				continue;
			Map<Integer, PriceException> index = PriceException.index(List.of(group(from, 0, 1)));
			for (Target tier : Target.values())
				if (tier.group == from.group)
					for (int id : tier.ids)
						assertEquals(from + " / " + id, xp.get(id) >= xp.get(from.ids[0]), index.containsKey(id));
		}
	}

	@Test
	public void manualHidesFilterRulesAndOwnershipRemainAuthoritative()
	{
		rules(chaos(1, 2));
		GroundLoot.Entry e = pile(ItemID.CHAOSRUNE, 2, 1);
		e.display = e.display.toBuilder().hideOverlay(true).build();
		assertTrue(f.loot.labelHidden(e));
		e.display = e.display.toBuilder().hideOverlay(false).build();
		prefs.labelHidden(ItemID.CHAOSRUNE, true);
		assertTrue(f.loot.labelHidden(e));
		prefs.labelHidden(ItemID.CHAOSRUNE, false);
		e.renderQuantity = 1;
		assertFalse(f.loot.labelHidden(e));
		when(f.loot.config.onlyShowOwnedDrops()).thenReturn(true);
		when(e.item.getOwnership()).thenReturn(TileItem.OWNERSHIP_OTHER);
		assertTrue(f.loot.labelHidden(e));
		prefs.labelHidden(ItemID.CHAOSRUNE, null);
		e.renderQuantity = 2;
		assertTrue(f.loot.labelHidden(e));
		when(e.item.getOwnership()).thenReturn(TileItem.OWNERSHIP_GROUP);
		assertFalse(f.loot.labelHidden(e));
	}

	@Test
	public void unownedGroupExceptionKeepsExplicitHidesAndBeamOwnership()
	{
		rules(group(Target.BIG, 0, 1));
		when(f.loot.config.onlyShowOwnedDrops()).thenReturn(true);
		GroundLoot.Entry e = pile(ItemID.BIG_BONES, 1, 1);
		when(e.item.getOwnership()).thenReturn(TileItem.OWNERSHIP_NONE);
		assertFalse(f.loot.labelHidden(e));
		assertTrue(f.loot.locallyHidden(e));
		prefs.labelHidden(ItemID.BIG_BONES, true);
		assertTrue(f.loot.labelHidden(e));
		prefs.labelHidden(ItemID.BIG_BONES, null);
		e.display = e.display.toBuilder().hideOverlay(true).build();
		assertTrue(f.loot.labelHidden(e));
	}

	@Test
	public void otherPlayersRunesCannotCountTowardsAnUnownedStack()
	{
		rules(group(Target.RUNES, 0, 3));
		when(f.loot.config.onlyShowOwnedDrops()).thenReturn(true);
		TileItem two = f.item(ItemID.CHAOSRUNE, 2, 300);
		TileItem other = f.item(ItemID.CHAOSRUNE, 20, 300);
		when(two.getOwnership()).thenReturn(TileItem.OWNERSHIP_NONE);
		when(other.getOwnership()).thenReturn(TileItem.OWNERSHIP_OTHER);
		f.items.add(two);
		f.items.add(other);
		f.tick(100);
		assertEquals(2, f.loot.entries().stream().filter(e -> !e.grouped).count());
		assertTrue(f.loot.entries().stream().allMatch(f.loot::labelHidden));

		TileItem one = f.item(ItemID.CHAOSRUNE, 1, 300);
		when(one.getOwnership()).thenReturn(TileItem.OWNERSHIP_NONE);
		f.items.add(one);
		f.loot.onItemSpawned(new ItemSpawned(f.tile, one));
		f.tick(101);
		GroundLoot.Entry visible = f.loot.entries().stream().filter(e -> !f.loot.labelHidden(e)).findFirst().get();
		assertEquals(3, visible.renderQuantity);
		assertEquals(TileItem.OWNERSHIP_NONE, visible.item.getOwnership());
		f.items.remove(one);
		f.loot.onItemDespawned(new ItemDespawned(f.tile, one));
		f.tick(102);
		assertTrue(f.loot.entries().stream().allMatch(f.loot::labelHidden));
	}

	@Test
	public void groupedStacksCrossTheThresholdAndReturnWhenPickedUp()
	{
		rules(chaos(0, 3));
		when(f.loot.config.minimumLabelValue()).thenReturn(100000);
		TileItem one = f.item(ItemID.CHAOSRUNE, 1, 300);
		TileItem two = f.item(ItemID.CHAOSRUNE, 2, 300);
		f.items.add(one);
		f.tick(100);
		assertTrue(f.loot.labelHidden(f.loot.entries().iterator().next()));
		f.items.add(two);
		f.loot.onItemSpawned(new ItemSpawned(f.tile, two));
		f.tick(101);
		GroundLoot.Entry lead = f.loot.entries().stream().filter(e -> !e.grouped).findFirst().get();
		assertEquals(3, lead.renderQuantity);
		assertFalse(f.loot.labelHidden(lead));
		when(f.loot.config.groupStacks()).thenReturn(false);
		f.tick(102);
		assertTrue(f.loot.entries().stream().allMatch(f.loot::labelHidden));
		when(f.loot.config.groupStacks()).thenReturn(true);
		f.items.remove(two);
		f.loot.onItemDespawned(new ItemDespawned(f.tile, two));
		f.tick(103);
		assertTrue(f.loot.labelHidden(f.loot.entries().iterator().next()));
	}

	@Test
	public void notedBonesAndMenuSettingsRespectTheSameQuantityRule()
	{
		rules(group(Target.BIG, 2, 3));
		GroundLoot.Entry note = pile(ItemID.Cert.BIG_BONES, 2, 1000);
		note.facts = ItemFacts.builder().id(note.item.getId()).unnotedId(ItemID.BIG_BONES)
				.noted(true).quantity(2).tradeable(true).gePrice(1000).build();
		when(f.loot.config.hideHiddenMenuItems()).thenReturn(false);
		assertTrue(f.loot.labelHidden(note));
		assertTrue(f.loot.locallyHidden(note));
		assertFalse(f.loot.menuHidden(note));
		when(f.loot.config.hideHiddenMenuItems()).thenReturn(true);
		assertTrue(f.loot.menuHidden(note));
		note.renderQuantity = 3;
		when(f.loot.config.minimumLabelValue()).thenReturn(50000);
		assertFalse(f.loot.menuHidden(note));
		assertFalse(f.loot.labelHidden(note));
	}

	@Test
	public void backupsPreserveExistingOverridesAndNewThresholds()
	{
		saved.put(LootPreferences.KEY, "{\"version\":1,\"items\":{\"526\":{\"action\":\"HIDE\"}},\"sources\":{}}");
		assertTrue(prefs.snapshot().pricesById.isEmpty());
		rules(chaos(2, 3), group(Target.VILE, 0, 1));
		prefs.hideMenu(111, false);
		LootProfiles profiles = LootProfilesTest.profiles();
		LootProfiles.Setup setup = new LootProfiles.Setup();
		setup.settings.put(LootPreferences.KEY, saved.get(LootPreferences.KEY));
		LootPreferences.Data loaded = prefs.parse(profiles.parse(profiles.encode(setup)).settings.get(LootPreferences.KEY));
		assertEquals(LootPreferences.Action.HIDE, loaded.items.get(526).action);
		assertEquals(Boolean.FALSE, loaded.items.get(111).hideMenu);
		assertEquals(3, loaded.pricesById.get(ItemID.CHAOSRUNE).showAtLeast);
		assertTrue(loaded.pricesById.containsKey(ItemID.MALICIOUS_ASHES));
		assertFalse(saved.get(LootPreferences.KEY).contains("pricesById"));
	}
}
