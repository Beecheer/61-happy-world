package local.yabextra;

import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import local.yabextra.mixin.CombatAccess;
import me.jfenn.bingo.api.BingoApi;
import me.jfenn.bingo.api.state.GameState;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public final class Tasks {
    private static final Map<Item,String> CROPS = Map.of(
        Items.WHEAT,"wheat", Items.CARROT,"carrot", Items.POTATO,"potato",
        Items.BEETROOT,"beetroot", Items.PUMPKIN,"pumpkin", Items.MELON_SLICE,"melon_slice",
        Items.SWEET_BERRIES,"sweet_berries", Items.GLOW_BERRIES,"glow_berries");
    private static final String[] STAGES = {"first","second","third"};
    private final int[] streak = new int[8];
    private UUID round;

    private static UUID playing(ServerPlayer p) {
        var api = BingoApi.getINSTANCE();
        if (api == null || p.isSpectator() || p.isCreative() || api.getServer()!=p.level().getServer())
            return null;
        var game = api.getGame();
        return game != null && GameState.PLAYING.equals(game.getState()) ? game.getId() : null;
    }

    private static AdvancementHolder lookup(ServerPlayer p, String name) {
        return p.level().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath("yab_extra",name));
    }

    private static void win(ServerPlayer p, String name) {
        var adv = lookup(p,name);
        var log = p.getAdvancements();
        if (adv!=null && !log.getOrStartProgress(adv).isDone()) log.award(adv,"done");
    }

    public static void compost(ServerPlayer p, Item item) {
        String crop = CROPS.get(item);
        if (crop==null || playing(p)==null) return;
        var tracker = lookup(p,"internal/crops");
        var goal = lookup(p,"compost");
        var log = p.getAdvancements();
        if (tracker==null || goal==null || log.getOrStartProgress(goal).isDone()) return;
        log.award(tracker,crop);
        int n=0;
        for (String ignored : log.getOrStartProgress(tracker).getCompletedCriteria()) {
            log.award(goal,STAGES[n++]);
            if (n==STAGES.length) break;
        }
    }

    public static void death(ServerPlayer p, DamageSource source) {
        if (playing(p)==null) return;
        var tracker = p.getCombatTracker();
        String msg = tracker.getDeathMessage().getContents() instanceof TranslatableContents t ? t.getKey() : "";
        if (source.is(DamageTypes.FALL)) {
            if ("death.attack.fall.player".equals(msg) && p.getKillCredit() instanceof Creeper)
                win(p,"creeper_fall");
            if ("death.fell.assist".equals(msg) || "death.fell.assist.item".equals(msg)) {
                var entry = ((CombatAccess)tracker).yabextra$fall();
                if (entry!=null && entry.source().getEntity() instanceof Creeper) win(p,"creeper_fall");
            }
        } else if (source.is(DamageTypes.LAVA) && "death.attack.lava".equals(msg)) win(p,"lava");
        else if (source.is(DamageTypes.IN_WALL)) win(p,"sand");
        else if (source.is(DamageTypes.CACTUS)) win(p,"cactus");
        else if (source.is(DamageTypes.CAMPFIRE)) win(p,"campfire");
        else if (source.is(DamageTypes.FALLING_ANVIL)) win(p,"anvil");
        else if (source.is(DamageTypes.STALAGMITE)) win(p,"spike");
    }

    private void hold(ServerPlayer p, int index, boolean active, int seconds, String key) {
        if (!active) streak[index] = 0;
        else if (streak[index]<seconds*20 && ++streak[index]==seconds*20) win(p,key);
    }

    public void tick(ServerPlayer p) {
        UUID id = p.isAlive() ? playing(p) : null;
        if (id==null || !id.equals(round)) {
            if (round!=null) Arrays.fill(streak,0);
            round = id;
            if (id==null) return;
        }
        int n = p.getActiveEffectsMap().size();
        if (n>=3) win(p,"effects_three");
        if (n>=5) win(p,"effects_five");
        if (n>=7) win(p,"effects_seven");
        if (p.hasEffect(MobEffects.REGENERATION) && p.hasEffect(MobEffects.ABSORPTION)) win(p,"gold");
        if (p.hasEffect(MobEffects.HUNGER)) {
            if (p.hasEffect(MobEffects.POISON)) win(p,"sick");
            if (p.isSprinting()) win(p,"hungry");
        }
        if (p.getAirSupply()<=0 && p.isUnderWater()) win(p,"last_breath");
        if (p.isFullyFrozen()) win(p,"frozen");
        if (p.getHealth()<=2 && p.getAbsorptionAmount()==0) win(p,"critical");
        if (p.experienceLevel>=10) win(p,"level_ten");
        if (p.experienceLevel>=30) win(p,"level_thirty");
        if (p.getVehicle() instanceof AbstractBoat && p.isHolding(Items.TORCH)) win(p,"boat");
        if (p.isShiftKeyDown() && p.onClimbable() && p.isHolding(Items.COBBLESTONE)) win(p,"ladder");
        if (p.level().dimension()==Level.OVERWORLD) {
            if (p.getY()>=120 && p.onGround() && p.isShiftKeyDown()) win(p,"lookout");
            if (p.getY()>=250 && p.onGround() && p.getHealth()>=p.getMaxHealth()) win(p,"sky");
            if (p.getY()<0 && p.isHolding(Items.TORCH)) win(p,"deep");
            if (p.getY()<=-55 && p.onGround() && p.isBlocking()) win(p,"bottom");
        }
        boolean hot = p.isInLava() && p.hasEffect(MobEffects.FIRE_RESISTANCE);
        hold(p,0,p.isSprinting() && !p.isSwimming(),10,"sprinter");
        hold(p,1,p.isSwimming() && p.isInWater(),5,"swimmer");
        hold(p,2,p.isVisuallyCrawling() && !p.isInWater() && !p.isInLava(),3,"crawl");
        hold(p,3,p.isBlocking() && p.getUseItem().getItem()==Items.SHIELD,5,"shield");
        hold(p,4,p.getVehicle() instanceof AbstractMinecart,10,"minecart");
        hold(p,5,p.getVehicle() instanceof AbstractHorse,20,"horse");
        hold(p,6,hot,5,"fireproof");
        hold(p,7,hot && p.level().dimension()==Level.NETHER && p.isEyeInFluid(FluidTags.LAVA),15,"nether_lava");
    }
}
