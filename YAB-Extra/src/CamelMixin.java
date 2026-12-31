package local.yabextra.mixin;

import local.yabextra.Tasks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camel.class)
abstract class CamelMixin {
    @Inject(method="executeRidersJump", at=@At("RETURN"))
    private void yabextra$dash(float power, Vec3 movement, CallbackInfo ci) {
        var camel=(Camel)(Object)this;
        if (power>0 && camel.getType()==EntityTypes.CAMEL && camel.getPassengers().size()==1
                && camel.getControllingPassenger() instanceof ServerPlayer p) Tasks.camelDash(p);
    }
}
