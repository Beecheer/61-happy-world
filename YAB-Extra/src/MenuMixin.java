package local.yabextra.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import local.yabextra.Tasks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(AbstractContainerMenu.class)
abstract class MenuMixin {
    @WrapMethod(method="clicked")
    private void yabextra$ingredient(int slot, int button, ContainerInput input, Player actor, Operation<Void> original) {
        if (actor instanceof ServerPlayer p && (Object)this instanceof BrewingStandMenu menu
                && menu.getSlot(3).container instanceof BrewingStandBlockEntity stand) {
            var before=stand.getItem(3);
            int count=before.getCount();
            original.call(slot,button,input,actor);
            Tasks.ingredient(p,stand,before,count);
        } else original.call(slot,button,input,actor);
    }
}
