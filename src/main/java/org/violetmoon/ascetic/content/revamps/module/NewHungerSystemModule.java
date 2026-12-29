package org.violetmoon.ascetic.content.revamps.module;

import org.violetmoon.ascetic.base.Ascetic;
import org.violetmoon.zeta.config.Config;
import org.violetmoon.zeta.event.bus.LoadEvent;
import org.violetmoon.zeta.event.load.ZConfigChanged;
import org.violetmoon.zeta.module.ZetaLoadModule;
import org.violetmoon.zeta.module.ZetaModule;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;

@ZetaLoadModule(category = Ascetic.MODULE_REVAMPS)
public class NewHungerSystemModule extends ZetaModule {

	private static final String TAG_LAST_DAMAGE_TIMESTAMP = Ascetic.asResource("last_damage_timestamp").toString();
	private static final String TAG_HEALTH_BANKED = Ascetic.asResource("health_banked").toString();
	private static final String TAG_LAST_HEALTH = Ascetic.asResource("last_health").toString();

	private static boolean staticEnabled;
	
	@Config(description = "How many ticks does it take for one bit of food to be consumed and turned into pending HP") 
	private static int foodConsumptionDelay = 10;
	
	@Config(description = "How many ticks does it take for one bit of pending HP to be converted into real HP") 
	private static int pendingConversionDelay = 10;
	
	@Config(description = "How many ticks should a player have to wait after getting hit before they can begin healing?") 
	private static int adrenalineTimer = 100;
	
	@Config(description = "When Hunger is in effect, the Exhaustion mechanic from vanilla is restored and managed by this module. How much exhaustion is needed to drain a food bit?") 
	private static float hungerDrainThreshold = 2.5F;
	
	@LoadEvent
	public final void configChanged(ZConfigChanged event) {
		staticEnabled = isEnabled();
	}
	
	public static boolean tickHungerSystem(Player player, FoodData data) {
		if(!staticEnabled)
			return false;
		
		boolean hasHunger = player.hasEffect(MobEffects.HUNGER) && player.level().getDifficulty() != Difficulty.PEACEFUL;
		float targetExhaustion = 0F;
		float targetSaturation = 10F;
		
		CompoundTag tags = player.getPersistentData();
		int food = data.getFoodLevel();
		float hp = player.getHealth();
		float maxHp = player.getMaxHealth();
		int timestamp = player.tickCount;
		
		int lastDamage = tags.getInt(TAG_LAST_DAMAGE_TIMESTAMP);
		float lastHp = tags.getFloat(TAG_LAST_HEALTH);
		int banked = tags.getInt(TAG_HEALTH_BANKED);
		
		if(hasHunger) {
			float exhaustion = data.getExhaustionLevel();
			if(exhaustion >= hungerDrainThreshold) {
				food = Math.max(food - 1, 0);
				targetExhaustion = exhaustion - hungerDrainThreshold;
			}
			else targetExhaustion = -1F; // -1 disables the force-set at the end here
		}
		
		if(lastHp == 0)
			lastHp = maxHp;

		if(hp < lastHp) {
			tags.putInt(TAG_LAST_DAMAGE_TIMESTAMP, timestamp);
			tags.putFloat(TAG_LAST_HEALTH, hp);
			lastDamage = timestamp;
		}
		
		if(hp < maxHp) {
			float effectiveHp = hp + banked;
			int adrenaline = timestamp - lastDamage;
			boolean underAdrenaline = adrenaline < adrenalineTimer;
			
			if(banked > 0 && underAdrenaline)
				targetSaturation = 0F; // food bar moves to signify healing hasn't started but will soon
			
			if(effectiveHp < maxHp) { // if the player is starving, no healing can happen
				if(data.tickTimer % foodConsumptionDelay == 0 && food >= 1) {
					tags.putInt(TAG_HEALTH_BANKED, banked + 1);
					food = Math.max(food - 1, 0);
				}
			} else {
				if(!underAdrenaline && banked > 0 && data.tickTimer % pendingConversionDelay == 0) {
					tags.putInt(TAG_HEALTH_BANKED, banked - 1);
					player.heal(1F);
				}
			}
			
		} else if(lastDamage != 0) {
			tags.putInt(TAG_LAST_DAMAGE_TIMESTAMP, 0);
			tags.putInt(TAG_HEALTH_BANKED, 0);
			tags.putFloat(TAG_LAST_HEALTH, maxHp);
		}
		
		if(food == 0) // always animate pips when food is at 0
			targetSaturation = 0F;
		
		data.tickTimer++;
		
		if(targetExhaustion >= 0)
			data.setExhaustion(targetExhaustion);
		data.setSaturation(targetSaturation);
		data.setFoodLevel(food);
		
		return true;
	}
	
}
