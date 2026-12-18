package org.violetmoon.ascetic.content.revamps.module;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.violetmoon.ascetic.base.Ascetic;
import org.violetmoon.zeta.event.bus.LoadEvent;
import org.violetmoon.zeta.event.bus.PlayEvent;
import org.violetmoon.zeta.event.load.ZRegister;
import org.violetmoon.zeta.event.play.ZAnvilRepair;
import org.violetmoon.zeta.event.play.ZAnvilUpdate;
import org.violetmoon.zeta.item.ZetaItem;
import org.violetmoon.zeta.module.ZetaLoadModule;
import org.violetmoon.zeta.module.ZetaModule;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Lists;
import com.google.common.collect.Multimap;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

@ZetaLoadModule(category = Ascetic.MODULE_REVAMPS)
public class BetterRepairMaterialsModule extends ZetaModule {

	public static ZetaItem diamondBit;
	
	private static Multimap<Item, Item> acceptedRepairItems = HashMultimap.create();
	private static Multimap<Item, Item> nonAcceptedRepairItems = HashMultimap.create();
	private static Map<Item, Integer> repairValues = new HashMap<>();
	
	@LoadEvent
	public void register(ZRegister event) {
		diamondBit = new ZetaItem("diamond_bit", this, new Item.Properties());
		diamondBit.setCreativeTab(CreativeModeTabs.INGREDIENTS, Items.DIAMOND, false);
	}
	
	@PlayEvent
	public void onAnvilUpdate(ZAnvilUpdate event) {
		Level level = event.getPlayer().level();
		ItemStack left = event.getLeft();
		ItemStack right = event.getRight();
		
		if(left.isEmpty() || right.isEmpty())
			return;
		
		int repairValue = getItemRepairValue(level, left, right);
		if(repairValue < 1)
			return;
		
		float repairFract = (float) repairValue / 9F; // TODO update repair fract based on tool type
		int durabilityToRestore = left.getDamageValue();
		int durabilityPerPiece = (int) Math.ceil((float) left.getMaxDamage() * repairFract);
		int durabilityRestored = durabilityPerPiece;
		
		int amountToUse = 1;
		while(amountToUse < right.getCount() && durabilityRestored < durabilityToRestore) {
			amountToUse++;
			durabilityRestored += durabilityPerPiece;
		}
		
		ItemStack out = left.copy();
		out.setDamageValue(durabilityToRestore - durabilityRestored);
		event.setMaterialCost(amountToUse);
		event.setOutput(out);
	}

	@PlayEvent
	public void onAnvilUse(ZAnvilRepair event) {
		// TODO set it so it cant break 
		// TODO give player the nugget remainder
	}
	
	private static int getItemRepairValue(Level level, ItemStack left, ItemStack right) {
		Item leftItem = left.getItem();
		if(!(leftItem instanceof TieredItem tiered))
			return 0;
		
		Item rightItem = right.getItem();
		
		if(nonAcceptedRepairItems.get(leftItem).contains(rightItem))
			return 0;
		
		if(acceptedRepairItems.get(leftItem).contains(rightItem))
			return repairValues.get(rightItem);
		
		Ingredient ingredient = tiered.getTier().getRepairIngredient();
		int derivedResult = 0;
		if(ingredient.test(right))
			derivedResult = 9;
		
		else { // by the nine im tweaking
			CraftingInput grid = CraftingInput.of(3, 3, Lists.newArrayList(right, right, right, right, right, right, right, right, right));
			List<RecipeHolder<CraftingRecipe>> recipes = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, grid, level);
			
			if(!recipes.isEmpty()) {
				RecipeHolder<CraftingRecipe> holder = recipes.get(0);
				CraftingRecipe recipe = holder.value();
				if(recipe != null) {
					ItemStack stack = recipe.getResultItem(level.registryAccess());
					if(stack.getCount() == 1) {
						int stackValue = getItemRepairValue(level, left, stack);
						
						// catch nugget type recipes
						if(stackValue == 9)
							derivedResult = 1;
					}
				}
			}
		}
		
		if(derivedResult == 0) {
			nonAcceptedRepairItems.put(leftItem, rightItem);
			return 0;
		}
		
		acceptedRepairItems.put(leftItem, rightItem);
		repairValues.put(rightItem, derivedResult);
		return derivedResult;
	}
	
}
