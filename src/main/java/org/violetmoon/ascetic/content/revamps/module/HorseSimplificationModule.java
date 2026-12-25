package org.violetmoon.ascetic.content.revamps.module;

import org.violetmoon.ascetic.base.Ascetic;
import org.violetmoon.zeta.config.Config;
import org.violetmoon.zeta.event.bus.LoadEvent;
import org.violetmoon.zeta.event.load.ZConfigChanged;
import org.violetmoon.zeta.module.ZetaLoadModule;
import org.violetmoon.zeta.module.ZetaModule;

import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Donkey;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Mule;
import net.minecraft.world.entity.animal.horse.SkeletonHorse;
import net.minecraft.world.entity.animal.horse.ZombieHorse;

@ZetaLoadModule(category = Ascetic.MODULE_REVAMPS)
public class HorseSimplificationModule extends ZetaModule {

	@Config public static double standardizedHorseSpeed = 0.32;
	@Config public static double standardizedHorseJumpHeight = 0.85;
	@Config public static int standardizedHorseHealth = 20;
	
	@Config public static double standardizedDonkeySpeed = 0.20;
	@Config public static double standardizedDonkeyJumpHeight = 0.6;
	@Config public static int standardizedDonkeyHealth = 20;
	
	@Config public static double standardizedMuleSpeed = 0.26;
	@Config public static double standardizedMuleJumpHeight = 0.72;
	@Config public static int standardizedMuleHealth = 20;
	
	private static boolean staticEnabled;
	
	@LoadEvent
	public void configChanged(ZConfigChanged event) {
		staticEnabled = isEnabled();
	}
	
	public static void unrandomizeAttributes(AbstractHorse horse) {
		if(!staticEnabled)
			return;
		
		if(horse instanceof Mule)
			setStats(horse, standardizedMuleSpeed, standardizedMuleJumpHeight, standardizedMuleHealth);
		else if(horse instanceof Donkey)
			setStats(horse, standardizedDonkeySpeed, standardizedDonkeyJumpHeight, standardizedDonkeyHealth);
		else if(horse instanceof Horse || horse instanceof SkeletonHorse || horse instanceof ZombieHorse)
			setStats(horse, standardizedHorseSpeed, standardizedHorseJumpHeight, standardizedHorseHealth);
	}
	
	private static void setStats(AbstractHorse horse, double speed, double jump, int health) {
		horse.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
		horse.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(jump);
		horse.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
	}

}
