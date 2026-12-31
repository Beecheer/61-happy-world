package local.yabextra.mixin;

import local.yabextra.Tasks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Leashable.class)
interface LeashMixin {
    @Inject(method="setLeashedTo(Lnet/minecraft/world/entity/Entity;Z)V", at=@At("RETURN"))
    private void yabextra$attach(Entity holder, boolean broadcast, CallbackInfo ci) {
        if (holder instanceof ServerPlayer p && (Object)this instanceof Mob) Tasks.leash(p);
    }
}
