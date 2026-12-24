package local.yabextra.mixin;

import local.yabextra.Tasks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class PlayerMixin {
    @Unique private final Tasks yabextra$tasks = new Tasks();

    @Inject(method="tick", at=@At("TAIL"))
    private void yabextra$tick(CallbackInfo ci) {
        yabextra$tasks.tick((ServerPlayer)(Object)this);
    }

    @Inject(method="die", at=@At("HEAD"))
    private void yabextra$die(DamageSource source, CallbackInfo ci) {
        Tasks.death((ServerPlayer)(Object)this, source);
    }
}
