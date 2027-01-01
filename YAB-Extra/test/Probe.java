package checks.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.function.BooleanSupplier;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.MultipleTestTracker;

@Mixin(GameTestServer.class)
abstract class Probe {
    // Let YAB score the inverse square, then process the teammate's violation before shutdown.
    @Redirect(method="tickServer",at=@At(value="INVOKE",
        target="Lnet/minecraft/gametest/framework/MultipleTestTracker;isDone()Z"))
    private boolean waitForScores(MultipleTestTracker tracker) {
        return ((GameTestServer)(Object)this).getTickCount()>=21 && tracker.isDone();
    }
    @Inject(method="tickServer",at=@At("HEAD"))
    private void checkRun(BooleanSupplier supplier, CallbackInfo ci) {
        var s = (GameTestServer)(Object)this;
        if (s.getTickCount()==1) {
            try { checks.Scenarios.setup(s); }
            catch (Throwable t) { t.printStackTrace(); }
        }
        if (s.getTickCount()>4 && s.getTickCount()<=20) {
            try { checks.MiningChecks.tick(s.getTickCount()); }
            catch (Throwable t) { t.printStackTrace(); }
        }
        if (s.getTickCount()!=4) return;
        try { checks.Scenarios.run(s); }
        catch (Throwable t) { t.printStackTrace(); }
    }
}
