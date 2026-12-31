package local.yabextra.mixin;

import local.yabextra.Tasks;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CombatTracker.class)
abstract class CombatMixin {
    @Shadow @Final private LivingEntity mob;

    // LivingEntity and Player both record post-mitigation damage just before subtracting health.
    @Inject(method="recordDamage", at=@At("HEAD"))
    private void yabextra$damage(DamageSource source, float amount, CallbackInfo ci) {
        Tasks.damage(mob,source,amount);
    }
}
