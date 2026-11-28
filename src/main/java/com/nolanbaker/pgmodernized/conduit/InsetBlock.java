package com.nolanbaker.pgmodernized.conduit;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.function.IntPredicate;

/**
 * A fitting set into a solid block, wearing the block it replaced: a gang box in a wall, a
 * recessed light in a ceiling. Its knockouts are inside the block, so conduit lands on them
 * concealed and a click on its face stands for the knockout nearest the click.
 */
public interface InsetBlock {
    boolean isInset(BlockState state);

    /** The terminal of the free knockout nearest a block-local click on the face, or -1. */
    int conduitTerminalAt(BlockState state, Level level, BlockPos pos, Vec3 local);

    /** The knockout nearest a block-local click, among those the test accepts, or -1. */
    int hubNearest(BlockState state, Vec3 local, IntPredicate accept);

    static boolean inset(BlockState state) {
        return state.getBlock() instanceof InsetBlock block && block.isInset(state);
    }
}
