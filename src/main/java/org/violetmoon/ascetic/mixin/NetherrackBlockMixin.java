package org.violetmoon.ascetic.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.violetmoon.ascetic.content.repurposes.module.NetherrackBubbleColumnModule;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.NetherrackBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.enums.BubbleColumnDirection;

@Mixin(NetherrackBlock.class)
public class NetherrackBlockMixin extends Block {

	public NetherrackBlockMixin(Properties properties) {
		super(properties);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		NetherrackBubbleColumnModule.tick(state, level, pos, random);
	}

	@Override
	protected BlockState updateShape(BlockState state, Direction facing, BlockState facingState, LevelAccessor level, BlockPos currentPos, BlockPos facingPos) {
		NetherrackBubbleColumnModule.updateShape(this, state, facing, facingState, level, currentPos, facingPos);
		return super.updateShape(state, facing, facingState, level, currentPos, facingPos);
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
		NetherrackBubbleColumnModule.onPlace(this, state, level, pos, oldState, isMoving);
	}

	@Override
	public BubbleColumnDirection getBubbleColumnDirection(BlockState state) {
		return NetherrackBubbleColumnModule.getBubbleColumnDirection(state);
	}

}
