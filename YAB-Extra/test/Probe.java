package checks.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.function.BooleanSupplier;
import net.minecraft.gametest.framework.GameTestServer;
import me.jfenn.bingo.api.BingoApi;

@Mixin(GameTestServer.class)
abstract class Probe {
    @Inject(method="tickServer",at=@At("HEAD"))
    private void checkRun(BooleanSupplier supplier, CallbackInfo ci) {
        var s = (GameTestServer)(Object)this;
        if (s.getTickCount()==1) {
            try { checks.Scenarios.setup(s); }
            catch (Throwable t) { t.printStackTrace(); }
        }
        if (s.getTickCount()!=4) return;
        try { checks.Scenarios.run(s); }
        catch (Throwable t) { t.printStackTrace(); }
    }
}
