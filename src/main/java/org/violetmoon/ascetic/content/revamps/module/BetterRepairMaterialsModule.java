package org.violetmoon.ascetic.content.revamps.module;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import org.violetmoon.ascetic.base.Ascetic;
import org.violetmoon.zeta.config.Config;
import org.violetmoon.zeta.event.bus.LoadEvent;
import org.violetmoon.zeta.event.bus.PlayEvent;
import org.violetmoon.zeta.event.load.ZConfigChanged;
import org.violetmoon.zeta.event.load.ZRegister;
import org.violetmoon.zeta.event.play.ZAnvilRepair;
import org.violetmoon.zeta.event.play.ZAnvilUpdate;
import org.violetmoon.zeta.item.ZetaItem;
import org.violetmoon.zeta.module.ZetaLoadModule;
import org.violetmoon.zeta.module.ZetaModule;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Lists;
import com.google.common.collect.Multimap;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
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

	@Config(description = "These are regular expressions that are used for item IDs to determine the cost in materials needed to make them") 
	private static List<String> materialCostRegexes = Lists.newArrayList(
			"_sword$=2", "_axe$=3", "_hoe$=2", "_pickaxe$=3", "_shovel$=1", 
			"_chestplate$=8", "_leggings$=7", "_helmet$=5", "_boots$=4",
			"_spear$=1", "_knife$=1",
			"^.+[:_]shears$=2"
	);
	
	@Config public static boolean negateBreakChance = true;
	@Config public static boolean returnExcess = true;
	
	public static ZetaItem diamondBit;
	
	private static Map<Pattern, Integer> materialCostPatterns = new HashMap<>();
	private static Multimap<Item, Item> acceptedRepairItems = HashMultimap.create();
	private static Multimap<Item, Item> nonAcceptedRepairItems = HashMultimap.create();
	private static Map<Item, Integer> materialCosts = new HashMap<>();
	private static Map<Item, Integer> repairValues = new HashMap<>();
	private static Map<Item, Item> knownNuggets = new HashMap<>();
	
	@LoadEvent
	public void register(ZRegister event) {
		diamondBit = new ZetaItem("diamond_bit", this, new Item.Properties());
		diamondBit.setCreativeTab(CreativeModeTabs.INGREDIENTS, Items.DIAMOND, false);
	}
	
	@LoadEvent
	public void configChanged(ZConfigChanged event) {
		materialCostPatterns.clear();
		
		for(String costExpr : materialCostRegexes) {
			String[] toks = costExpr.split("=");
			String regex = toks[0];
			String value = toks[1];
			
			try {
				Pattern p = Pattern.compile(regex);
				int valueInt = Integer.parseInt(value);
				materialCostPatterns.put(p, valueInt);
			} catch(PatternSyntaxException e) {
				Ascetic.LOGGER.error(regex + " is not a valid regular expression");
			} catch(NumberFormatException e) {
				Ascetic.LOGGER.error(value + " is not a valid integer number");
			}
		}
	}
	
	@PlayEvent
	public void onAnvilUpdate(ZAnvilUpdate event) {
		Level level = event.getPlayer().level();
		ItemStack left = event.getLeft();
		ItemStack right = event.getRight();
		
		RepairInfo info = getRepairInfo(level, left, right);
		if(info == null)
			return;
		
		ItemStack out = left.copy();
		out.setDamageValue(info.durabilityToRestore() - info.durabilityRestored());
		event.setMaterialCost(info.amountToUse());
		event.setOutput(out);
	}
	
	@PlayEvent
	public void onAnvilUse(ZAnvilRepair event) {
		if(negateBreakChance)
			event.setBreakChance(0F);
		
		Player player = event.getPlayer();
		Level level = player.level();
		ItemStack left = event.getLeft();
		ItemStack right = event.getRight();
		
		if(!returnExcess)
			return;
		
		RepairInfo info = getRepairInfo(level, left, right);
		if(info == null)
			return;
		
		int leftover = info.nuggetLeftover();
		if(leftover < 1)
			return;
		
		Item nugget = getNuggetCounterpart(level, right.getItem());
		if(nugget == null)
			return;
		
		ItemStack nuggetStack = new ItemStack(nugget, leftover);
		if(!player.addItem(nuggetStack))
			player.drop(nuggetStack, negateBreakChance);
	}
	
	private static int getItemRepairValue(Level level, ItemStack left, ItemStack right) {
		Item leftItem = left.getItem();
		Ingredient ingredient = getItemVanillaRepairIngredient(leftItem);
		if(ingredient == null)
			return 0;
		
		Item rightItem = right.getItem();
		
		if(nonAcceptedRepairItems.get(leftItem).contains(rightItem))
			return 0;
		
		if(acceptedRepairItems.get(leftItem).contains(rightItem))
			return repairValues.get(rightItem);
		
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
	
	private static Ingredient getItemVanillaRepairIngredient(Item item) {
		if(item instanceof TieredItem tiered)
			return tiered.getTier().getRepairIngredient();
		
		if(item instanceof ArmorItem armor)
			return armor.getMaterial().value().repairIngredient().get();

		if(item == Items.SHEARS)
			return Ingredient.of(Items.IRON_INGOT);
		
		return null;
	}
	
	private static Item getNuggetCounterpart(Level level, Item item) {
		if(knownNuggets.containsKey(item))
			return knownNuggets.get(item);
		
		Item nugget = null;
		
		CraftingInput grid = CraftingInput.of(2, 2, Lists.newArrayList(new ItemStack(item), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
		List<RecipeHolder<CraftingRecipe>> recipes = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, grid, level);
		if(!recipes.isEmpty()) {
			RecipeHolder<CraftingRecipe> holder = recipes.get(0);
			CraftingRecipe recipe = holder.value();
			if(recipe != null) {
				ItemStack stack = recipe.getResultItem(level.registryAccess());
				if(stack.getCount() == 9)
					nugget = stack.getItem();
			}
		}
		
		knownNuggets.put(item, nugget);
		return nugget;
	}
	
	private static int getMaterialCost(Level level, ItemStack left) {
		Item leftItem = left.getItem();
		if(materialCosts.containsKey(leftItem))
			return materialCosts.get(leftItem);
		
		String itemName = leftItem.builtInRegistryHolder().getRegisteredName();
		
		for(Pattern p : materialCostPatterns.keySet()) {
			Matcher m = p.matcher(itemName);
			if(m.find(0)) {
				int val = materialCostPatterns.get(p);
				materialCosts.put(leftItem, val);
				return val;
			}
		}
		
		return 0;
	}
	
	private static RepairInfo getRepairInfo(Level level, ItemStack left, ItemStack right) {
		if(left.isEmpty() || right.isEmpty())
			return null;
		
		int repairValue = getItemRepairValue(level, left, right);
		if(repairValue < 1)
			return null;
		
		int materialCost = getMaterialCost(level, left);
		if(materialCost < 1)
			return null;
		
		
		float repairFract = (float) repairValue / (3F * materialCost);
		int maxDamage = left.getMaxDamage();
		int durabilityToRestore = left.getDamageValue();
		int durabilityPerPiece = (int) Math.ceil((float) maxDamage * repairFract);
		int durabilityRestored = durabilityPerPiece;
		
		int amountToUse = 1;
		while(amountToUse < right.getCount() && durabilityRestored < durabilityToRestore) {
			amountToUse++;
			durabilityRestored += durabilityPerPiece;
		}
		
		int nuggetLeftover = 0;
		if(amountToUse == 1 && repairValue == 9) {
			float fractionalDamage = (float) durabilityToRestore / (float) maxDamage;
			float leftoverFraction = repairFract - fractionalDamage;
			float nuggetFraction = repairFract / 9F;
			
			if(leftoverFraction >= nuggetFraction)
				nuggetLeftover = (int) Math.floor(leftoverFraction / nuggetFraction);
		}
		
		return new RepairInfo(durabilityToRestore, durabilityRestored, amountToUse, nuggetLeftover);
	}
	
	private static record RepairInfo(
			int durabilityToRestore, 
			int durabilityRestored,
			int amountToUse,
			int nuggetLeftover) {}

}
