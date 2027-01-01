package checks;

import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.core.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import me.jfenn.bingo.api.BingoApi;
import me.jfenn.bingo.api.state.GameState;
import local.yabextra.Tasks;

public class Scenarios {
    static ServerPlayer participant;
    static ServerPlayer player(MinecraftServer s,String name) throws Exception {
        var p=new ServerPlayer(s,s.overworld(),new GameProfile(UUID.randomUUID(),name),ClientInformation.createDefault());
        p.connection=(net.minecraft.server.network.ServerGamePacketListenerImpl)Class
            .forName("net.fabricmc.fabric.impl.event.interaction.FakePlayerPacketListener")
            .getConstructor(ServerPlayer.class).newInstance(p);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        return p;
    }
    static void check(boolean ok,String label) {
        System.out.println("CHECK: "+label+" "+ok);
        if(!ok) throw new AssertionError(label);
    }
    static boolean done(ServerPlayer p,String key) {
        var holder=p.level().getServer().getAdvancements().get(Identifier.parse("yab_extra:"+key));
        return p.getAdvancements().getOrStartProgress(holder).isDone();
    }
    static void feed(ServerPlayer p,Item item,int level) {
        var pos=new BlockPos(1,90,1);
        var state=Blocks.COMPOSTER.defaultBlockState().setValue(ComposterBlock.LEVEL,level);
        p.level().setBlockAndUpdate(pos,state);
        var stack=new ItemStack(item);
        p.setItemInHand(InteractionHand.MAIN_HAND,stack);
        state.useItemOn(stack,p.level(),p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
    }
    public static void setup(MinecraftServer s) throws Exception {
        check(s.getAdvancements().getAllAdvancements().stream()
            .filter(a->a.id().getNamespace().equals("yab_extra")).count()==76,"67 regular, 8 mining trackers and crops");
        var api=BingoApi.getINSTANCE();
        var cards=api.getCards();
        DrawChecks.run(s);
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"bingo options filter +yab_extra -unobtainable");
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"bingo card reroll");
        check(cards.getActiveCard().entries().stream().filter(e->e.getObjectiveId().startsWith("yab_extra:")).count()==25,"filtered board");
        for (var dist : java.util.List.of(java.util.List.of(0,0,0,9,16),java.util.List.of(0,0,3,10,12),
                java.util.List.of(0,1,5,10,9),java.util.List.of(0,5,7,7,6),java.util.List.of(5,7,6,5,2),
                java.util.List.of(7,8,6,4,0))) {
            var generated=cards.generateEntries(12L,cards.getActiveCard().getOptions().withItemDistribution(dist),java.util.Set.of());
            check(generated.stream().map(e->e.getObjectiveId()).filter(id->id.startsWith("yab_extra:")).distinct().count()==25,"25 distinct "+dist);
        }
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"bingo card set b1 yab_extra:creeper_fall");
        check(cards.getActiveCard().objective(0,0).getObjectiveId().equals("yab_extra:creeper_fall"),"b1");
        var p=player(s,"First");
        participant=p;
        s.getPlayerList().getPlayers().add(p);
        s.getPlayerList().getPlayersByUUID().put(p.getUUID(),p);
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"join red First");
        MiningChecks.setup(s);
        var ids=java.util.List.of("yab_extra:effects_three","yab_extra:compost","yab_extra:creeper_fall",
            "yab_extra:milk","yab_extra:brew","yab_extra:damage","yab_extra:no_mine_iron");
        for(var id:ids) {
            if(cards.getActiveCard().entries().stream().anyMatch(e->e.getObjectiveId().equals(id))) continue;
            int cell=1;
            while(ids.contains(cards.getActiveCard().objective(cell%5,cell/5).getObjectiveId())) cell+=2;
            cards.replaceEntry(cards.getActiveCard(),cell%5,cell/5,id);
        }
    }
    public static void run(MinecraftServer s) throws Exception {
        var api=BingoApi.getINSTANCE();
        var p=participant;
        var q=player(s,"Other");
        var world=s.overworld();
        p.addEffect(new MobEffectInstance(MobEffects.SPEED,100));
        p.addEffect(new MobEffectInstance(MobEffects.HASTE,100));
        p.addEffect(new MobEffectInstance(MobEffects.HUNGER,100));
        p.tick();
        check(!done(p,"effects_three"),"pregame ignored");
        MiningChecks.pregame();
        api.getGame().setState(GameState.PLAYING);
        System.out.println("CHECK: state "+api.getGame().getState()+" id="+api.getGame().getId()+" gamemode="+p.gameMode());
        System.out.println("CHECK: active "+p.getActiveEffectsMap().size()+" alive="+p.isAlive()+" server="+(s==api.getServer())+" progress="+p.getAdvancements().getClass());
        p.tick();
        check(done(p,"effects_three") && !done(p,"effects_five"),"three concurrent effects");
        feed(p,Items.WHEAT,0);
        feed(p,Items.WHEAT,1);
        feed(p,Items.CARROT,0);
        feed(q,Items.POTATO,0);
        feed(p,Items.POTATO,7);
        feed(p,Items.OAK_LEAVES,0);
        check(!done(p,"compost") && !done(q,"compost"),"duplicate, non-crop, second player, full composter");
        feed(p,Items.POTATO,0);
        check(done(p,"compost"),"third crop");
        InteractionChecks.run(s,p);
        AdventureChecks.run(s,p);
        MiningChecks.run(s);
        var ds=world.damageSources();
        q.getCombatTracker().recordDamage(ds.lava(),8);
        Tasks.death(q,ds.lava());
        check(done(q,"lava"),"direct lava");
        p.fallDistance=12;
        p.getCombatTracker().recordDamage(ds.fall(),10);
        Tasks.death(p,ds.fall());
        check(!done(p,"creeper_fall"),"unassisted fall rejected");
        var creeper=new Creeper(EntityTypes.CREEPER,world);
        var boom=ds.explosion(creeper,creeper);
        p.fallDistance=0;
        p.getCombatTracker().recordDamage(boom,4);
        Tasks.death(p,boom);
        check(!done(p,"creeper_fall"),"explosion alone rejected");
        creeper.discard();
        p.fallDistance=15;
        p.getCombatTracker().recordDamage(ds.fall(),12);
        p.die(ds.fall());
        check(done(p,"creeper_fall"),"creeper-assisted fall");
        var r=player(s,"Third");
        var c=new Creeper(EntityTypes.CREEPER,world);
        r.setLastHurtByMob(c);
        r.getCombatTracker().recordDamage(ds.lava(),5);
        Tasks.death(r,ds.lava());
        check(!done(r,"lava"),"lava with pursuer rejected");
        r.fallDistance=4;
        r.getCombatTracker().recordDamage(ds.fall(),1);
        r.die(ds.fall());
        check(done(r,"creeper_fall"),"short fall attributed to creeper");
        System.out.println("CHECK: rules passed");
    }
}
