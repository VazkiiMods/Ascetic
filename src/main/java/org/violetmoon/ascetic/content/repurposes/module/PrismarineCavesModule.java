package org.violetmoon.ascetic.content.repurposes.module;

import java.util.Collections;
import java.util.List;

import org.violetmoon.ascetic.base.Ascetic;
import org.violetmoon.ascetic.base.config.DimensionConditionalBlockSet;
import org.violetmoon.ascetic.base.util.AsceticWorldgenWeights;
import org.violetmoon.ascetic.base.util.LootTableUtil;
import org.violetmoon.ascetic.content.removals.module.CreativeRemovalModule;
import org.violetmoon.ascetic.content.removals.module.NoStructuresModule;
import org.violetmoon.ascetic.content.repurposes.gen.BlockSpottingUndergroundGenerator;
import org.violetmoon.zeta.config.Config;
import org.violetmoon.zeta.config.type.ClusterSizeConfig;
import org.violetmoon.zeta.config.type.CompoundBiomeConfig;
import org.violetmoon.zeta.config.type.DimensionConfig;
import org.violetmoon.zeta.event.bus.LoadEvent;
import org.violetmoon.zeta.event.bus.PlayEvent;
import org.violetmoon.zeta.event.load.ZCommonSetup;
import org.violetmoon.zeta.event.play.entity.living.ZLivingTick;
import org.violetmoon.zeta.event.play.loading.ZLootTableLoad;
import org.violetmoon.zeta.module.ZetaLoadModule;
import org.violetmoon.zeta.module.ZetaModule;
import org.violetmoon.zeta.world.WorldGenHandler;

import com.google.common.collect.Lists;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep.Decoration;
import net.minecraft.world.phys.Vec3;

@ZetaLoadModule(category = Ascetic.MODULE_REPURPOSES)
public class PrismarineCavesModule extends ZetaModule {
	
	private static final ResourceLocation ATTRIBUTE_ID = Ascetic.asResource("prismarine_caves_modifier");
	private static final String TAG_IN_PRISMARINE_CAVE = Ascetic.asResource("is_in_prismarine_cave").toString();

	@Config public static DimensionConditionalBlockSet blocksToReplace = DimensionConditionalBlockSet.defaultListPlus("minecraft:gravel");

	@Config public static ClusterSizeConfig clusters = ClusterSizeConfig.builder()
			.dimensions(new DimensionConfig(false, "minecraft:overworld"))
			.biomes(CompoundBiomeConfig.fromBiomeTags(false, BiomeTags.HAS_OCEAN_MONUMENT))
			.rarity(10)
			.horizontalSize(40)
			.verticalSize(20)
			.horizontalVariation(12)
			.verticalVariation(6)
			.minYLevel(0)
			.maxYLevel(40)
			.build();

	@Config public static boolean applyWaterBreathingWhenNearPrismarine = true;
	@Config public static boolean overrideSubmergedMiningSpeedWhenNearPrismarine = true;
	@Config public static boolean spawnTelegraphParticles = true;

	@Config(description = "The amount of dig speed to add to the player when \"Override Submerged Mining Speed When Near Prismarine\" is enabled and the conditions match.\n"
			+ "The vanilla value is 0.2 (20% of the normal speed), thus the defauçt 0.8 sets the value to be equal to as if the player wasn't submerged.")
	public static float underwaterSpeedUp = 0.8F;

	@Config public static int effectRange = 10;
	
	@Config(flag = "alternate_prismarine_recipes") public static boolean addAlternatePrismarineRecipes = true;
	
	public static TagKey<Block> prismarineBlocksTag;
	
	public PrismarineCavesModule() {
		CreativeRemovalModule.addModuleSafeguards(this, null, 
				Items.PRISMARINE,
				Items.PRISMARINE_SLAB,
				Items.PRISMARINE_STAIRS,
				Items.PRISMARINE_WALL
		);
		
		CreativeRemovalModule.addModuleSafeguards(this, () -> addAlternatePrismarineRecipes, 
				Items.DARK_PRISMARINE,
				Items.DARK_PRISMARINE_SLAB,
				Items.DARK_PRISMARINE_STAIRS,
				Items.PRISMARINE_BRICKS,
				Items.PRISMARINE_BRICK_SLAB,
				Items.PRISMARINE_BRICK_STAIRS,
				Items.SEA_LANTERN
		);
	}
	
	@LoadEvent
	public void setup(ZCommonSetup event) {
		prismarineBlocksTag = BlockTags.create(Ascetic.asResource("prismarine_blocks"));
		
		WorldGenHandler.addGenerator(this, new BlockSpottingUndergroundGenerator(clusters, blocksToReplace, Blocks.PRISMARINE, Blocks.WATER), Decoration.UNDERGROUND_DECORATION, AsceticWorldgenWeights.PRISMARINE_CAVES);
	}
	
	@PlayEvent
	public void onLootTableLoad(ZLootTableLoad event) {
		if(Ascetic.ZETA.modules.isEnabled(NoStructuresModule.class) && event.getName().equals(Blocks.SEA_LANTERN.getLootTable().location()))
			LootTableUtil.makeBlockDropItself(event, Blocks.SEA_LANTERN);
	}
	
	@PlayEvent
	public void livingTick(ZLivingTick event) {
		if(!applyWaterBreathingWhenNearPrismarine && !overrideSubmergedMiningSpeedWhenNearPrismarine)
			return;
		
		if(!(event.getEntity() instanceof LivingEntity)) 
			return;
		
		LivingEntity living = (LivingEntity) event.getEntity();
		if(!living.isUnderWater())
			return;
		
		BlockPos nearbyPrismarine = isNearPrismarine(living);
		boolean near = nearbyPrismarine != null;
		
		if(applyWaterBreathingWhenNearPrismarine && near) {
			updatePotionEffect(living, MobEffects.WATER_BREATHING, 0);
			
			living.setAirSupply(Math.min(living.getMaxAirSupply(), living.getAirSupply() + 1));
		}
		
		
		if(overrideSubmergedMiningSpeedWhenNearPrismarine)
			updateAttributeModifier(living, near);
		
		if(near && spawnTelegraphParticles && living instanceof Player)
			spawnTelegraphParticles(living, nearbyPrismarine);
	}
	
	private BlockPos isNearPrismarine(LivingEntity entity) {
		Level level = entity.level();
		BlockPos source = entity.blockPosition();
		
		List<Direction> directions = Lists.newArrayList(Direction.values());
		
		// in this case we want the particles to come from different directions so the
		// detection logic randomly shuffles which sides its checking to ensure that happens
		if(spawnTelegraphParticles && entity instanceof Player)
			Collections.shuffle(directions);
		
		for(Direction dir : directions)
			for(int i = 0; i < effectRange; i++) {
				BlockPos test = source.relative(dir, i);
				BlockState stateAt = level.getBlockState(test);
				if(stateAt.is(prismarineBlocksTag))
					return test;
				
				if(stateAt.isSolid())
					break;
			}
		
		return null;
	}
	
	private void updatePotionEffect(LivingEntity entity, Holder<MobEffect> effect, int level) {
		MobEffectInstance instance = entity.getEffect(effect);
		
		if(instance == null || instance.getDuration() < 5)
			entity.addEffect(new MobEffectInstance(effect, 10, level, true, false, false));
	}
	
	private void updateAttributeModifier(LivingEntity entity, boolean nearPrismarine) {
		CompoundTag cmp = entity.getPersistentData();
		boolean inCavePrior = cmp.getBoolean(TAG_IN_PRISMARINE_CAVE);
		
		if(inCavePrior != nearPrismarine) {
			double modifier = (nearPrismarine ? underwaterSpeedUp : 0);
			AttributeInstance instance = entity.getAttribute(Attributes.SUBMERGED_MINING_SPEED);
			if(instance != null)
				instance.addOrReplacePermanentModifier(new AttributeModifier(ATTRIBUTE_ID, modifier, Operation.ADD_VALUE));
			
			cmp.putBoolean(TAG_IN_PRISMARINE_CAVE, nearPrismarine);
		}
	}
	
	private void spawnTelegraphParticles(LivingEntity entity, BlockPos target) {
		Level level = entity.level();
		
		Vec3 source = new Vec3(target.getX(), target.getY(), target.getZ());
		Vec3 destination = entity.trackingPosition().add(0, 1, 0); // move the dest point 1 block up so it hits the player's chest
		
		source = source.add(Math.random(), Math.random(), Math.random());
		
		double distance = source.distanceTo(destination);
		double step = 0.2;
		double stepChance = 0.04;
		int steps = (int) Math.floor(distance / step);
		
		Vec3 stepVec = destination.subtract(source).scale(1.0 / steps);
		Vec3 motionVec = stepVec.normalize().scale(0.5);
		Vec3 currPos = source;
		
		for(int i = 0; i < steps; i++) {
			if(Math.random() < stepChance)
				level.addParticle(ParticleTypes.BUBBLE, currPos.x, currPos.y, currPos.z, motionVec.x, motionVec.y, motionVec.z);

			currPos = currPos.add(stepVec);
		}
		
	}
	
}
