package local.yabextra.mixin;

import local.yabextra.Tasks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The output slot's onTake runs before vanilla clears both inputs, including for shift-clicks.
@Mixin(targets="net.minecraft.world.inventory.GrindstoneMenu$4")
abstract class GrindMixin {
    @Inject(method="onTake", at=@At("HEAD"))
    private void yabextra$grind(Player actor, ItemStack result, CallbackInfo ci) {
        if (actor instanceof ServerPlayer p && p.containerMenu instanceof GrindstoneMenu menu)
            Tasks.grind(p,menu.getSlot(0).getItem(),menu.getSlot(1).getItem());
    }
}
