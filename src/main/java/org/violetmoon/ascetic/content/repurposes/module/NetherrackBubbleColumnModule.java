package org.violetmoon.ascetic.content.repurposes.module;

import org.violetmoon.ascetic.base.Ascetic;
import org.violetmoon.zeta.event.bus.LoadEvent;
import org.violetmoon.zeta.event.load.ZConfigChanged;
import org.violetmoon.zeta.module.ZetaLoadModule;
import org.violetmoon.zeta.module.ZetaModule;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.enums.BubbleColumnDirection;

@ZetaLoadModule(category = Ascetic.MODULE_REPURPOSES)
public class NetherrackBubbleColumnModule extends ZetaModule {

	private static boolean staticEnabled;
	
	@LoadEvent
	public void configChanged(ZConfigChanged event) {
		staticEnabled = isEnabled();
	}
	
	public static void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if(staticEnabled)
			BubbleColumnBlock.updateColumn(level, pos.above(), state);
	}

	public static void updateShape(Block block, BlockState state, Direction facing, BlockState facingState, LevelAccessor level, BlockPos currentPos, BlockPos facingPos) {
		if(staticEnabled && facing == Direction.UP && facingState.is(Blocks.WATER))
			level.scheduleTick(currentPos, block, 20);
	}

	public static void onPlace(Block block, BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
		if(staticEnabled)
			level.scheduleTick(pos, block, 20);
	}

	public static BubbleColumnDirection getBubbleColumnDirection(BlockState state) {
		return staticEnabled ? BubbleColumnDirection.UPWARD : BubbleColumnDirection.NONE;
	}
	
}
