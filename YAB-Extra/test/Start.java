package checks;

import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import net.fabricmc.loader.impl.game.minecraft.Hooks;
import net.minecraft.SharedConstants;
import net.minecraft.gametest.framework.GameTestMainUtil;

public class Start implements PreLaunchEntrypoint {
    public void onPreLaunch() {
        try {
            SharedConstants.tryDetectVersion();
            GameTestMainUtil.runGameTestServer(new String[]{"--tests","minecraft:always_pass"},
                dir -> Hooks.startServer(new java.io.File("."),null));
            Thread.sleep(130000);
        } catch(Throwable t) { t.printStackTrace(); }
        System.exit(2);
    }
}
