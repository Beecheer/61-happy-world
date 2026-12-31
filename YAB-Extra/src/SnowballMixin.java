package local.yabextra.mixin;

import local.yabextra.Tasks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableBallProjectile;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ThrowableBallProjectile.class)
abstract class SnowballMixin {
    @Inject(method="onHitEntity", at=@At("HEAD"))
    private void yabextra$hit(EntityHitResult hit, CallbackInfo ci) {
        if (hit.getEntity() instanceof ServerPlayer p && (Object)this instanceof Snowball ball
                && ball.getOwner() instanceof SnowGolem) Tasks.snowball(p);
    }
}
