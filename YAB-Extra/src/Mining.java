package local.yabextra;

import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import static java.util.Map.entry;

public final class Mining implements ModInitializer {
    private static final Map<Block,String> ORES = Map.ofEntries(
        entry(Blocks.IRON_ORE,"iron"), entry(Blocks.DEEPSLATE_IRON_ORE,"iron"),
        entry(Blocks.GOLD_ORE,"gold"), entry(Blocks.DEEPSLATE_GOLD_ORE,"gold"),
        entry(Blocks.NETHER_GOLD_ORE,"gold"),
        entry(Blocks.REDSTONE_ORE,"redstone"), entry(Blocks.DEEPSLATE_REDSTONE_ORE,"redstone"),
        entry(Blocks.DIAMOND_ORE,"diamond"), entry(Blocks.DEEPSLATE_DIAMOND_ORE,"diamond"),
        entry(Blocks.COAL_ORE,"coal"), entry(Blocks.DEEPSLATE_COAL_ORE,"coal"),
        entry(Blocks.COPPER_ORE,"copper"), entry(Blocks.DEEPSLATE_COPPER_ORE,"copper"),
        entry(Blocks.LAPIS_ORE,"lapis"), entry(Blocks.DEEPSLATE_LAPIS_ORE,"lapis"),
        entry(Blocks.EMERALD_ORE,"any"), entry(Blocks.DEEPSLATE_EMERALD_ORE,"any"),
        entry(Blocks.NETHER_QUARTZ_ORE,"any"), entry(Blocks.ANCIENT_DEBRIS,"any"));

    @Override
    public void onInitialize() {
        // AFTER runs on successful player breaks, independently of loot and harvest eligibility.
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            String ore=ORES.get(state.getBlock());
            if (ore!=null && player instanceof ServerPlayer p) Tasks.mined(p,ore);
        });
    }
}
