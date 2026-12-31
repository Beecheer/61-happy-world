package local.yabextra.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import local.yabextra.Tasks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(BrewingStandBlockEntity.class)
abstract class BrewMixin {
    @WrapMethod(method="doBrew")
    private static void yabextra$brew(ServerLevel level, BlockPos pos, BrewingStandBlockEntity stand, Operation<Void> original) {
        Runnable check=Tasks.beforeBrew(stand);
        original.call(level,pos,stand);
        if (check!=null) check.run();
    }
}
