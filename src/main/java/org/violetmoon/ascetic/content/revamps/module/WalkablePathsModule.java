package org.violetmoon.ascetic.content.revamps.module;

import org.violetmoon.ascetic.base.Ascetic;
import org.violetmoon.zeta.client.event.play.ZGatherTooltipComponents;
import org.violetmoon.zeta.config.Config;
import org.violetmoon.zeta.event.bus.LoadEvent;
import org.violetmoon.zeta.event.bus.PlayEvent;
import org.violetmoon.zeta.event.load.ZCommonSetup;
import org.violetmoon.zeta.event.load.ZConfigChanged;
import org.violetmoon.zeta.event.play.entity.living.ZLivingTick;
import org.violetmoon.zeta.module.ZetaLoadModule;
import org.violetmoon.zeta.module.ZetaModule;

import com.mojang.datafixers.util.Either;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

@ZetaLoadModule(category = Ascetic.MODULE_REVAMPS)
public class WalkablePathsModule extends ZetaModule {

	private static final ResourceLocation ATTRIBUTE_ID = Ascetic.asResource("path_movement_modifier");
	private static final String TAG_IS_ON_PATH = Ascetic.asResource("is_on_path").toString();
	
	@Config(description = "The range at which blocks horizontally adjacent to paths also become paths") 
	public static int bufferZone = 1;
	
	@Config public static double speedBoost = 0.02;
	@Config public static boolean showOnTooltip = true;
	
	private static boolean staticEnabled;
	public static TagKey<Block> pathBlocksTag;
	
	@LoadEvent
	public final void setup(ZCommonSetup event) {
		pathBlocksTag = BlockTags.create(Ascetic.asResource("path_blocks"));
	}
	
	@LoadEvent
	public final void configChanged(ZConfigChanged event) {
		staticEnabled = isEnabled();
	}
	
	@PlayEvent
	public void livingTickEvent(ZLivingTick event) {		
		Entity e = event.getEntity();
		if(!(e instanceof LivingEntity) || e.level().isClientSide)
			return;
		
		LivingEntity living = (LivingEntity) e;
		boolean path = false;
		
		// remember whether a player was on a path when they jumped so it doesnt keep changing their speed 
		if(living.onGround())
			path = isEntityOnPath(living);
		else living.getPersistentData().getBoolean(TAG_IS_ON_PATH);
		
		applyPathModifier(living, path);
	}
	
	private static boolean isEntityOnPath(LivingEntity living) {
		BlockPos pos = living.getBlockPosBelowThatAffectsMyMovement();
		MutableBlockPos mutable = pos.mutable();
		Level level = living.level();
		boolean path = false;

		check: for(int x = -bufferZone; x <= bufferZone; x++)
			for(int z = -bufferZone; z <= bufferZone; z++) {
				mutable.set(pos.getX() + x, pos.getY(), pos.getZ() + z);
				if(isBlockPath(level.getBlockState(mutable))) {
					path = true;
					break check;
				}
			}
		
		return path;
	}
	
	private static void applyPathModifier(LivingEntity living, boolean onPath) {
		CompoundTag data = living.getPersistentData();
		boolean wasOnPath = data.getBoolean(TAG_IS_ON_PATH);
		boolean changed = (wasOnPath != onPath);
		
		if(changed) {
			double modifier = (onPath ? speedBoost : 0);
			living.getAttribute(Attributes.MOVEMENT_SPEED).addOrReplacePermanentModifier(new AttributeModifier(ATTRIBUTE_ID, modifier, Operation.ADD_VALUE));
			data.putBoolean(TAG_IS_ON_PATH, onPath);
		}
	}
	
	private static boolean isBlockPath(BlockState state) {
		return state.is(pathBlocksTag);
	}
	
	// use LivingEntity instead of AbstractClientEntity to prevent classloading it
	public static double adjustFov(LivingEntity player, double og) {
		if(!staticEnabled)
			return og;
		
		AttributeInstance attr = player.getAttribute(Attributes.MOVEMENT_SPEED);
		AttributeModifier mod = attr.getModifier(ATTRIBUTE_ID);
		if(mod == null)
			return og;

		double amount = mod.amount();
		double multipliedBase = 1.0;
		double multipliedTotal = 1.0;
		
		for(AttributeModifier m : attr.getModifiers()) {
			if(m.operation() == Operation.ADD_MULTIPLIED_BASE)
				multipliedBase += m.amount();
			
			else if(m.operation() == Operation.ADD_MULTIPLIED_TOTAL)
				multipliedTotal += m.amount();
		}
		
		return og - (amount * multipliedBase * multipliedTotal);
	}
	
	@ZetaLoadModule(clientReplacement = true)
	public static class Client extends WalkablePathsModule {
		
		@PlayEvent
		public void onTooltip(ZGatherTooltipComponents event) {
			if(!showOnTooltip)
				return;
			
			ItemStack stack = event.getItemStack();
			Item item = stack.getItem();
			
			if(item instanceof BlockItem bi) {
				Block block = bi.getBlock();
				if(block.defaultBlockState().is(pathBlocksTag))
					event.getTooltipElements().add(1, Either.left(Component.translatable("ascetic.tooltip.path").withStyle(ChatFormatting.GRAY)));
			}
		}
		
	}
	
}
