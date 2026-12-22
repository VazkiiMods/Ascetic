package org.violetmoon.ascetic.base.util;

import java.util.List;
import java.util.function.Predicate;

import org.violetmoon.zeta.event.play.loading.ZLootTableLoad;
import org.violetmoon.zeta.mixin.mixins.AccessorLootPool;
import org.violetmoon.zeta.mixin.mixins.AccessorLootTable;

import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.functions.ApplyExplosionDecay;

public class LootTableUtil {

	public static void removeItemFromLootTable(ZLootTableLoad event, Predicate<Holder<Item>> toRemove) {
		LootTable table = event.getTable();

		Predicate<LootPoolEntryContainer> keepCondition = (loot) -> {
			if(!(loot instanceof LootItem lootitem))
				return true; // keep anything that we cant even filter

			Holder<Item> item = lootitem.item;
			return !toRemove.test(item); // negated since this predicate is for keeping to be used in a filter later
		};

		for(LootPool pool : ((AccessorLootTable) table).zeta$getPools()) {
			List<LootPoolEntryContainer> entries = ((AccessorLootPool) pool).zeta$getLootPoolEntries();
			List<LootPoolEntryContainer> kept = entries.stream().filter(keepCondition).toList();

			if(kept.size() != entries.size())
				((AccessorLootPool) pool).zeta$setLootPoolEntries(kept);
		}
	}

	public static void removeItemFromLootTable(ZLootTableLoad event, Item item) {
		removeItemFromLootTable(event, (h) -> h.is(item.builtInRegistryHolder()));
	}

	public static void addMultipleItemsToLootTable(ZLootTableLoad event, List<LootPoolEntryContainer> entriesToAdd) {
		LootTable table = event.getTable();

		List<LootPool> pools = ((AccessorLootTable) table).zeta$getPools();
		if(pools != null && !pools.isEmpty()) {
			LootPool firstPool = pools.getFirst();
			LootPoolEntryContainer[] entries = ((AccessorLootPool) firstPool).zeta$getLootPoolEntries().toArray(new LootPoolEntryContainer[0]);

			LootPoolEntryContainer[] newEntries = new LootPoolEntryContainer[entries.length + entriesToAdd.size()];
			System.arraycopy(entries, 0, newEntries, 0, entries.length);

			for(int i = 0; i < entriesToAdd.size(); i++)
				newEntries[entries.length + i] = entriesToAdd.get(i);

			((AccessorLootPool) firstPool).zeta$setLootPoolEntries(List.of(newEntries));
		}
	}

	public static void makeBlockDropItself(ZLootTableLoad event, Block block) {
		LootTable table = event.getTable();

		List<LootPool> pools = ((AccessorLootTable) table).zeta$getPools();
		if(pools != null && !pools.isEmpty()) {
			LootPoolEntryContainer entry = LootItem.lootTableItem(block)
					.apply(ApplyExplosionDecay.explosionDecay())
					.build();

			((AccessorLootPool) pools.getFirst()).zeta$setLootPoolEntries(List.of(entry));
		}
	}

}
