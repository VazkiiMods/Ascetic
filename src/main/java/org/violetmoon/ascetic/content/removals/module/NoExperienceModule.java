package org.violetmoon.ascetic.content.removals.module;

import java.util.List;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.violetmoon.ascetic.base.Ascetic;
import org.violetmoon.ascetic.base.util.LootTableUtil;
import org.violetmoon.ascetic.base.util.OreRemover;
import org.violetmoon.zeta.client.event.play.ZRenderGuiOverlay;
import org.violetmoon.zeta.config.Config;
import org.violetmoon.zeta.event.bus.LoadEvent;
import org.violetmoon.zeta.event.bus.PlayEvent;
import org.violetmoon.zeta.event.load.ZAddReloadListener;
import org.violetmoon.zeta.event.load.ZConfigChanged;
import org.violetmoon.zeta.event.play.entity.ZEntityJoinLevel;
import org.violetmoon.zeta.event.play.entity.living.ZLivingTick;
import org.violetmoon.zeta.event.play.entity.player.ZPlayerTick;
import org.violetmoon.zeta.event.play.loading.ZLootTableLoad;
import org.violetmoon.zeta.module.ZetaLoadModule;
import org.violetmoon.zeta.module.ZetaModule;

import com.google.common.collect.Lists;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.data.worldgen.features.OreFeatures;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@ZetaLoadModule(category = Ascetic.MODULE_REMOVALS)
public class NoExperienceModule extends ZetaModule {
	
	public static boolean staticEnabled;
	
	@Config public static boolean alsoDisableLapis = false;
	@Config public static boolean proactivelyRemoveEnchants = true;
	@Config public static boolean removeFromLootTables = true;
	
	@Config(description = "How harsh should the Proactively Remove Enchants option attempt to remove existing enchantments.\n"
			+ "Each level also does the previous levels.\n"
			+ "0: Disenchant worn items by entities.\n"
			+ "1: Prevent entities from enchanting items (eg: on spawn logic for enchanted armor)\n"
			+ "2: Prevent item stacks from enchanting entirely (use only if having issues with lv1, can cause issues with mods that may rely on enchantments being there)")
	@Config.Min(0)
	@Config.Max(2)
	public static int removalHarshnessLevel = 1;
	
	@Config(description = "Items that should not have their enchantments stripped out of.")
	public static List<String> proactiveRemovalBlacklist = Lists.newArrayList("quark:backpack");

	public NoExperienceModule() {
		CreativeRemovalModule.addModuleRemovals(this, null,
				Items.ENCHANTING_TABLE,
				Items.EXPERIENCE_BOTTLE
		);
		
		CreativeRemovalModule.addModuleRemovals(this, () -> alsoDisableLapis,
				Items.LAPIS_LAZULI,
				Items.LAPIS_BLOCK,
				Items.LAPIS_ORE,
				Items.DEEPSLATE_LAPIS_ORE
		);

		CreativeRemovalModule.addModuleRemovals(this, () -> removeFromLootTables,
				Items.ENCHANTED_BOOK
		);
	}
	
	@LoadEvent
	public void configChanged(ZConfigChanged event) {
		staticEnabled = isEnabled();
	}
	
	@PlayEvent
	public void onSpawn(ZEntityJoinLevel event) {
		Entity e = event.getEntity();
		if(e instanceof ExperienceOrb)
			event.cancel();
	}
	
	@PlayEvent
	public void livingTick(ZLivingTick event) {
		if(proactivelyRemoveEnchants && event.getEntity() instanceof LivingEntity living)
			for(EquipmentSlot s : EquipmentSlot.values())
				disenchant(living.getItemBySlot(s));
	}
	
	@PlayEvent
	public void onLootTableLoad(ZLootTableLoad event) {
		if(removeFromLootTables)
			LootTableUtil.removeItemFromLootTable(event, Items.BOOK); // enchanted books aren't in the loot table, it's book with a function
			
		LootTableUtil.removeItemFromLootTable(event, Items.EXPERIENCE_BOTTLE);
	}
	
	@PlayEvent
	public final void onServerReload(ZAddReloadListener e) {
		if(!alsoDisableLapis)
			return;
		
		OreRemover.removeOre(e, OreFeatures.ORE_LAPIS);
		OreRemover.removeOre(e, OreFeatures.ORE_LAPIS_BURIED);
	}
	
	private void disenchant(ItemStack stack) {
		if(stack != null && !stack.isEmpty() && stack.isEnchanted() && canNix(stack))
			EnchantmentHelper.updateEnchantments(stack, list -> list.removeIf(e -> true));
	}
	
	@PlayEvent
	public void onPlayerTick(ZPlayerTick.Start event) {
		event.getPlayer().experienceLevel = 0;
		event.getPlayer().experienceProgress= 0;
	}
	
	public static boolean canNix(ItemStack stack) {
		return !proactiveRemovalBlacklist.contains(stack.getItem().builtInRegistryHolder().getRegisteredName());
	}
	
	public static boolean canPickupFromAnvil(boolean og) {
		if(staticEnabled)
			return true;
		return og;
	}
	
	public static int getAnvilDisplayedCost(int og) {
		if(staticEnabled)
			return 0;
		return og;
	}
	
	public static void nixItemStackEnchant(ItemStack stack, CallbackInfo cbi) {
		if(staticEnabled && proactivelyRemoveEnchants && removalHarshnessLevel >= 2 && canNix(stack))
			cbi.cancel();
	}
	
	public static void enchantItemFromProvider(ItemStack stack, CallbackInfo cbi) {
		if(staticEnabled && proactivelyRemoveEnchants && removalHarshnessLevel >= 1 && canNix(stack))
			cbi.cancel();
	}
	
	public static void nixEnchantItem(ItemStack stack, CallbackInfoReturnable<ItemStack> cbi) {
		if(staticEnabled && proactivelyRemoveEnchants && removalHarshnessLevel >= 1 && canNix(stack)) {
			cbi.setReturnValue(stack);
			cbi.cancel();
		}
	}
	
	public static void nixLootEnchanting(ItemStack stack, CallbackInfoReturnable<ItemStack> cbi) {
		if(staticEnabled && removeFromLootTables && canNix(stack)) {
			cbi.setReturnValue(stack);
			cbi.cancel();
		}
	}
	
	@ZetaLoadModule(clientReplacement = true)
	public static class Client extends NoExperienceModule {
		
		public static Component GRINDSTONE_TITLE = Component.translatable("ascetic.gui.grindstone");
		
		private static List<ResourceLocation> EXP_ELEMENTS = Lists.newArrayList(
				VanillaGuiLayers.EXPERIENCE_BAR, 
				VanillaGuiLayers.EXPERIENCE_LEVEL
		);
		
		private static List<ResourceLocation> ELEMENTS_ABOVE_EXP = Lists.newArrayList(
				VanillaGuiLayers.PLAYER_HEALTH,
				VanillaGuiLayers.ARMOR_LEVEL,
				VanillaGuiLayers.FOOD_LEVEL,
				VanillaGuiLayers.VEHICLE_HEALTH,
				VanillaGuiLayers.AIR_LEVEL,
				VanillaGuiLayers.SELECTED_ITEM_NAME
		);
		
		private boolean moved = false;
		
		@PlayEvent
		public void renderGuiOverlay(ZRenderGuiOverlay.Pre event) {
			int offset = 0;
			
			ResourceLocation layer = event.getLayerName();
			
			if(EXP_ELEMENTS.contains(layer))
				offset = 100000; // hide below screen lol
			
			else if(ELEMENTS_ABOVE_EXP.contains(layer)) {
				Player player = Minecraft.getInstance().player;
				Entity vehicle = player.getVehicle();
				if(!(vehicle instanceof AbstractHorse horse && horse.isTamed() && horse.isSaddled()))
					offset = 6; // offset other elements only if not rendering jump bar
			}
			
			if(offset != 0) {
				PoseStack pose = event.getGuiGraphics().pose();
				pose.pushPose();
				pose.translate(0, offset, 0);
				
				moved = true;
			}
		}
		
		@PlayEvent
		public void renderGuiOverlay(ZRenderGuiOverlay.Post event) {
			if(moved) {
				event.getGuiGraphics().pose().popPose();
				moved = false;
			}
		}
		
		public static Component getGrindstoneTitle(Component og) {
			if(staticEnabled)
				return GRINDSTONE_TITLE;
			return og;
		}
		
	}
	
}
