package local.yabextra.mixin;

import local.yabextra.Tasks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemFrame.class)
abstract class FrameMixin {
    @Inject(method="interact", at=@At(value="INVOKE", shift=At.Shift.AFTER,
        target="Lnet/minecraft/world/entity/decoration/ItemFrame;setItem(Lnet/minecraft/world/item/ItemStack;)V"))
    private void yabextra$place(Player actor, InteractionHand hand, Vec3 hit, CallbackInfoReturnable<InteractionResult> ci) {
        var frame = (ItemFrame)(Object)this;
        if (actor instanceof ServerPlayer p && frame.getType()==EntityTypes.ITEM_FRAME
                && frame.getItem().getItem()==Items.ITEM_FRAME) Tasks.frame(p);
    }
}
