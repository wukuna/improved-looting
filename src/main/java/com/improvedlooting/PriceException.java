package com.improvedlooting;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.ItemID;

final class PriceException
{
	enum Group
	{
		ITEM("Specific item"), RUNES("All runes"), BONES("Bones"), ASHES("Demonic ashes");

		private final String label;

		Group(String label)
		{
			this.label = label;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	enum Target
	{
		ITEM(Group.ITEM, "Specific item"),
		RUNES(Group.RUNES, "All runes", ItemID.AIRRUNE, ItemID.WATERRUNE, ItemID.EARTHRUNE, ItemID.FIRERUNE,
				ItemID.MINDRUNE, ItemID.BODYRUNE, ItemID.CHAOSRUNE, ItemID.DEATHRUNE, ItemID.BLOODRUNE, ItemID.SOULRUNE,
				ItemID.COSMICRUNE, ItemID.NATURERUNE, ItemID.LAWRUNE, ItemID.ASTRALRUNE, ItemID.WRATHRUNE,
				ItemID.STEAMRUNE, ItemID.MISTRUNE, ItemID.DUSTRUNE, ItemID.SMOKERUNE, ItemID.MUDRUNE, ItemID.LAVARUNE,
				ItemID.SUNFIRERUNE, ItemID.AETHERRUNE),
		BONES(Group.BONES, "All bones", ItemID.BONES, ItemID.BONES_BURNT, ItemID.WOLF_BONES),
		MONKEY(Group.BONES, "Monkey bones or better", ItemID.MM_NORMAL_MONKEY_BONES),
		BAT(Group.BONES, "Bat bones or better", ItemID.BAT_BONES),
		BIG(Group.BONES, "Big bones or better", ItemID.BIG_BONES, ItemID.TBWT_JOGRE_BONES),
		WYRMLING(Group.BONES, "Wyrmling bones or better", ItemID.BABYWYRM_BONES),
		ZOGRE(Group.BONES, "Zogre bones or better", ItemID.ZOGRE_BONES),
		SHAIKAHAN(Group.BONES, "Shaikahan bones or better", ItemID.TBWT_BEAST_BONES),
		BABYDRAGON(Group.BONES, "Babydragon bones or better", ItemID.BABYDRAGON_BONES),
		WYRM(Group.BONES, "Wyrm bones or better", ItemID.WYRM_BONES),
		STRYKEWYRM(Group.BONES, "Strykewyrm bones or better", ItemID.STRYKEWYRM_BONES),
		DRAGON(Group.BONES, "Dragon bones or better", ItemID.DRAGON_BONES, ItemID.WYVERN_BONES),
		DRAKE(Group.BONES, "Drake bones or better", ItemID.DRAKE_BONES),
		FAYRG(Group.BONES, "Fayrg bones or better", ItemID.ZOGRE_ANCESTRAL_BONES_FAYG),
		LAVA(Group.BONES, "Lava dragon bones or better", ItemID.LAVA_DRAGON_BONES),
		RAURG(Group.BONES, "Raurg bones or better", ItemID.ZOGRE_ANCESTRAL_BONES_RAURG),
		FROST(Group.BONES, "Frost dragon bones or better", ItemID.FROST_DRAGON_BONES),
		HYDRA(Group.BONES, "Hydra bones or better", ItemID.HYDRA_BONES),
		DAGANNOTH(Group.BONES, "Dagannoth bones or better", ItemID.DAGANNOTH_KING_BONES),
		OURG(Group.BONES, "Ourg bones or better", ItemID.ZOGRE_ANCESTRAL_BONES_OURG),
		SUPERIOR(Group.BONES, "Superior dragon bones", ItemID.DRAGON_BONES_SUPERIOR),
		ASHES(Group.ASHES, "All demonic ashes", ItemID.FIENDISH_ASHES),
		VILE(Group.ASHES, "Vile ashes or better", ItemID.VILE_ASHES),
		MALICIOUS(Group.ASHES, "Malicious ashes or better", ItemID.MALICIOUS_ASHES),
		ABYSSAL(Group.ASHES, "Abyssal ashes or better", ItemID.ABYSSAL_ASHES),
		INFERNAL(Group.ASHES, "Infernal ashes", ItemID.INFERNAL_ASHES);

		final Group group;
		final String label;
		final int[] ids;

		Target(Group group, String label, int... ids)
		{
			this.group = group;
			this.label = label;
			this.ids = ids;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	final Target target;
	final int itemId;
	final String name;
	final int hideUpTo;
	final int showAtLeast;

	PriceException(Target target, int itemId, String name, int hideUpTo, int showAtLeast)
	{
		this.target = target;
		this.itemId = itemId;
		this.name = name;
		this.hideUpTo = hideUpTo;
		this.showAtLeast = showAtLeast;
		validate();
	}

	private void validate()
	{
		if (target == null)
			throw new IllegalArgumentException("Select an item or group.");
		if (target == Target.ITEM)
		{
			if (itemId <= 0 || itemId > 100000 || !LootPreferences.validLabel(name, 100) || name.isBlank())
				throw new IllegalArgumentException("Choose an item from the search results.");
		}
		else if (itemId != 0 || name != null)
			throw new IllegalArgumentException("Invalid group rule.");
		if (hideUpTo < 0 || showAtLeast < 0 || hideUpTo == 0 && showAtLeast == 0)
			throw new IllegalArgumentException("Enter at least one positive quantity.");
		if (showAtLeast > 0 && hideUpTo >= showAtLeast)
			throw new IllegalArgumentException("Show at least must be higher than Hide up to.");
	}

	static Map<Integer, PriceException> index(List<PriceException> rules)
	{
		if (rules == null || rules.size() > 512)
			throw new IllegalArgumentException("Invalid price exceptions");
		Map<Integer, PriceException> result = new HashMap<>();
		Map<Target, PriceException> groups = new EnumMap<>(Target.class);
		for (PriceException rule : rules)
		{
			if (rule == null)
				throw new IllegalArgumentException("Invalid price exception");
			rule.validate();
			PriceException previous = rule.target == Target.ITEM ? result.put(rule.itemId, rule)
					: groups.put(rule.target, rule);
			if (previous != null)
				throw new IllegalArgumentException("A rule already exists for this selection. Edit it instead.");
		}
		PriceException minimum = null;
		for (Target tier : Target.values())
		{
			if (groups.containsKey(tier))
				minimum = groups.get(tier);
			if (minimum != null && minimum.target.group == tier.group)
				for (int id : tier.ids)
					result.putIfAbsent(id, minimum);
		}
		return result;
	}

	boolean hide(long quantity)
	{
		return hideUpTo > 0 && quantity <= hideUpTo;
	}

	boolean show(long quantity)
	{
		return showAtLeast > 0 && quantity >= showAtLeast;
	}

	@Override
	public String toString()
	{
		return (target == Target.ITEM ? name : target.label)
				+ (hideUpTo > 0 ? "   Hide ≤ " + hideUpTo : "")
				+ (showAtLeast > 0 ? "   Show ≥ " + showAtLeast : "");
	}
}
