package local.yabextra.mixin;

import local.yabextra.Tasks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.consume_effects.ClearAllStatusEffectsConsumeEffect;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClearAllStatusEffectsConsumeEffect.class)
abstract class MilkMixin {
    @Inject(method="apply", at=@At("RETURN"))
    private void yabextra$clear(Level world, ItemStack stack, LivingEntity actor, CallbackInfoReturnable<Boolean> ci) {
        if (ci.getReturnValueZ() && actor instanceof ServerPlayer p && stack.getItem()==Items.MILK_BUCKET)
            Tasks.milk(p);
    }
}
