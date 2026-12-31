package local.yabextra.mixin;

import local.yabextra.Tasks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CampfireBlockEntity.class)
abstract class CampfireMixin {
    @Inject(method="placeFood", at=@At("RETURN"))
    private void yabextra$place(ServerLevel world, LivingEntity actor, ItemStack stack, CallbackInfoReturnable<Boolean> ci) {
        if (ci.getReturnValueZ() && actor instanceof ServerPlayer p)
            Tasks.grill(p, ((CampfireBlockEntity)(Object)this).getItems());
    }
}
