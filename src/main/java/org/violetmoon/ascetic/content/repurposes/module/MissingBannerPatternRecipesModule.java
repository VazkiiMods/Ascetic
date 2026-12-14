package org.violetmoon.ascetic.content.repurposes.module;

import org.violetmoon.ascetic.base.Ascetic;
import org.violetmoon.ascetic.content.removals.module.CreativeRemovalModule;
import org.violetmoon.zeta.module.ZetaLoadModule;
import org.violetmoon.zeta.module.ZetaModule;

import net.minecraft.world.item.Items;

@ZetaLoadModule(category = Ascetic.MODULE_REPURPOSES)
public class MissingBannerPatternRecipesModule extends ZetaModule {

	public MissingBannerPatternRecipesModule() {
		CreativeRemovalModule.addModuleSafeguards(this, null, 
				Items.SKULL_BANNER_PATTERN,
				Items.MOJANG_BANNER_PATTERN,
				Items.GLOBE_BANNER_PATTERN,
				Items.PIGLIN_BANNER_PATTERN,
				Items.FLOW_BANNER_PATTERN
		);
	}
	
}
