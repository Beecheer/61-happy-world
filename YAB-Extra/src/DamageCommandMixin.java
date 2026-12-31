package local.yabextra.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import local.yabextra.Tasks;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.commands.DamageCommand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(DamageCommand.class)
abstract class DamageCommandMixin {
    // /damage can explicitly supply an attacking player, even for player_attack.
    @WrapMethod(method="damage")
    private static int yabextra$command(CommandSourceStack sender, Entity target, float amount,
            DamageSource source, Operation<Integer> original) {
        Tasks.damageCommandDepth++;
        try {
            return original.call(sender,target,amount,source);
        } finally {
            Tasks.damageCommandDepth--;
        }
    }
}
