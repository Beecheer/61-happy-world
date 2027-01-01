package checks;

import static checks.Scenarios.*;
import java.util.List;
import me.jfenn.bingo.api.BingoApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;

public final class MiningChecks {
    private static final BlockPos POS=new BlockPos(11,90,2);
    private static final String IRON="yab_extra:no_mine_iron";
    private static final String MINED="internal/mined_";
    private static ServerPlayer miner;

    static void setup(MinecraftServer s) throws Exception {
        var cards=BingoApi.getINSTANCE().getCards();
        var opts=cards.getActiveCard().getOptions().withItemDistribution(List.of(7,8,6,4,0));
        var found=new java.util.HashSet<String>();
        int withBan=0;
        for (int seed=0;seed<256;seed++) {
            int bans=0;
            for (var e:cards.generateEntries(seed,opts,java.util.Set.of())) {
                String id=e.getObjectiveId();
                if (id.startsWith("yab_extra:no_mine_")) {
                    found.add(id);
                    if (++bans>1) throw new AssertionError("duplicate mining ban in pure pool");
                }
            }
            withBan+=bans;
        }
        check(found.size()==8,"pure mining draws "+withBan+"/256 "+found);
        miner=player(s,"Miner");
        s.getPlayerList().getPlayers().add(miner);
        s.getPlayerList().getPlayersByUUID().put(miner.getUUID(),miner);
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"join red Miner");
    }

    private static void mine(ServerPlayer p,Block block) {
        p.level().setBlockAndUpdate(POS,block.defaultBlockState());
        if (!p.gameMode.destroyBlock(POS) || !p.level().getBlockState(POS).isAir())
            throw new AssertionError("failed to break "+block);
    }

    static void pregame() {
        mine(miner,Blocks.IRON_ORE);
        check(!done(miner,MINED+"iron") && !done(miner,MINED+"any"),"pregame mining ignored");
    }

    static void run(MinecraftServer s) throws Exception {
        miner.setGameMode(GameType.CREATIVE);
        mine(miner,Blocks.IRON_ORE);
        miner.setGameMode(GameType.SURVIVAL);
        mine(miner,Blocks.STONE);
        mine(miner,Blocks.RAW_IRON_BLOCK);
        miner.getInventory().add(new ItemStack(Items.RAW_IRON));
        miner.getInventory().add(new ItemStack(Items.IRON_ORE));
        miner.tick();
        check(!done(miner,MINED+"any") && !done(miner,MINED+"iron"),"creative, stone, storage and pickup ignored");
        var pick=new ItemStack(Items.DIAMOND_PICKAXE);
        pick.enchant(miner.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH),1);
        miner.setItemInHand(InteractionHand.MAIN_HAND,pick);
        mine(miner,Blocks.DEEPSLATE_DIAMOND_ORE);
        check(done(miner,MINED+"diamond") && done(miner,MINED+"any") && !done(miner,MINED+"iron"),
            "silk touch and unrelated ore");
        var other=player(s,"OtherMiner");
        mine(other,Blocks.NETHER_GOLD_ORE);
        check(done(other,MINED+"gold") && !done(miner,MINED+"gold"),"nether gold, separate players");
        mine(other,Blocks.REDSTONE_ORE);
        check(done(other,MINED+"redstone"),"redstone without correct tool");
        mine(other,Blocks.COAL_ORE);
        mine(other,Blocks.DEEPSLATE_COPPER_ORE);
        mine(other,Blocks.LAPIS_ORE);
        check(done(other,MINED+"coal") && done(other,MINED+"copper") && done(other,MINED+"lapis"),
            "coal, copper and lapis");
        for (Block block:List.of(Blocks.EMERALD_ORE,Blocks.DEEPSLATE_EMERALD_ORE,
                Blocks.NETHER_QUARTZ_ORE,Blocks.ANCIENT_DEBRIS)) {
            var all=player(s,"AllMiner");
            mine(all,block);
            check(done(all,MINED+"any") && List.of("iron","gold","diamond","redstone","coal","copper","lapis")
                .stream().noneMatch(key->done(all,MINED+key)),"only blanket ban "+block);
        }
    }

    public static void tick(int tick) {
        if (tick!=8 && tick!=16) return;
        var tile=BingoApi.getINSTANCE().getCards().getActiveCard().entries().stream()
            .filter(e->IRON.equals(e.getObjectiveId())).findFirst().orElseThrow();
        boolean before=tick==8;
        check(tile.hasTeamAchieved("bingo_red")==before && tile.hasPlayerAchieved(miner.getUUID())==before
            && tile.hasPlayerAchieved(participant.getUUID())==before,
            before?"mining ban credited to whole team":"mining ban removed for whole team");
        if (before) {
            miner.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            mine(miner,Blocks.DEEPSLATE_IRON_ORE);
            check(done(miner,MINED+"iron") && !done(participant,MINED+"iron"),"survival deep iron without drops");
        }
    }
}
