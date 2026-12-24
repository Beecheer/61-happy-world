package local.yabextra.mixin;

import net.minecraft.world.damagesource.CombatEntry;
import net.minecraft.world.damagesource.CombatTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(CombatTracker.class)
public interface CombatAccess {
    @Invoker("getMostSignificantFall")
    CombatEntry yabextra$fall();
}
