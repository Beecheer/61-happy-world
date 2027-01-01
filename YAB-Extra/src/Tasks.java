package local.yabextra;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import local.yabextra.mixin.CombatAccess;
import me.jfenn.bingo.api.BingoApi;
import me.jfenn.bingo.api.state.GameState;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

public final class Tasks {
    private static final Map<Item,String> CROPS = Map.of(
        Items.WHEAT,"wheat", Items.CARROT,"carrot", Items.POTATO,"potato",
        Items.BEETROOT,"beetroot", Items.PUMPKIN,"pumpkin", Items.MELON_SLICE,"melon_slice",
        Items.SWEET_BERRIES,"sweet_berries", Items.GLOW_BERRIES,"glow_berries");
    private static final String[] STAGES = {"first","second","third"};
    private final int[] streak = new int[8];
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
        EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private int inventoryDelay;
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

    static void mined(ServerPlayer p, String ore) {
        if (playing(p)==null) return;
        if (!ore.equals("any")) win(p,"internal/mined_"+ore);
        win(p,"internal/mined_any");
    }

    public static void milk(ServerPlayer p) {
        if (playing(p)!=null) win(p,"milk");
    }

    public static void frame(ServerPlayer p) {
        if (playing(p)!=null) win(p,"frame");
    }

    public static void snowball(ServerPlayer p) {
        if (playing(p)!=null) win(p,"snowball");
    }

    public static void camelDash(ServerPlayer p) {
        if (playing(p)!=null) win(p,"camel");
    }

    public static void grind(ServerPlayer p, ItemStack a, ItemStack b) {
        if (playing(p)==null) return;
        for (var stack : List.of(a,b)) {
            if (EnchantmentHelper.getEnchantmentsForCrafting(stack).keySet().stream()
                    .anyMatch(e -> !e.is(EnchantmentTags.CURSE))) {
                win(p,"disenchant");
                return;
            }
        }
    }

    private static boolean effectivePotion(ItemStack stack) {
        var type = stack.getItem();
        if (type!=Items.POTION && type!=Items.SPLASH_POTION && type!=Items.LINGERING_POTION) return false;
        var contents = stack.get(DataComponents.POTION_CONTENTS);
        return contents!=null && contents.hasEffects();
    }

    // Tie a single batch to the actual ingredient stack inserted via a player's menu.
    // No persistent item tags, references to players, or changes to brewing recipes.
    private record Batch(UUID round, UUID player, ItemStack ingredient, int count) {}
    private static final Map<BrewingStandBlockEntity,Batch> batches = new WeakHashMap<>();

    public static void ingredient(ServerPlayer p, BrewingStandBlockEntity stand, ItemStack before, int count) {
        var now=stand.getItem(3);
        if (before==now && count==now.getCount()) return;
        batches.remove(stand);
        UUID id=playing(p);
        if (id!=null && !now.isEmpty() && (before!=now || now.getCount()>count))
            batches.put(stand,new Batch(id,p.getUUID(),now,now.getCount()));
    }

    public static Runnable beforeBrew(BrewingStandBlockEntity stand) {
        var batch=batches.remove(stand);
        if (batch==null || stand.getItem(3)!=batch.ingredient || batch.ingredient.getCount()!=batch.count)
            return null;
        boolean[] base=new boolean[3];
        for (int i=0;i<3;i++) {
            var bottle=stand.getItem(i);
            base[i]=bottle.get(DataComponents.POTION_CONTENTS)!=null && !effectivePotion(bottle);
        }
        return () -> {
            var p=stand.getLevel().getServer().getPlayerList().getPlayer(batch.player);
            if (p==null || !batch.round.equals(playing(p))) return;
            for (int i=0;i<3;i++) {
                if (base[i] && effectivePotion(stand.getItem(i))) {
                    win(p,"brew");
                    return;
                }
            }
        };
    }

    // Only accessed on the server thread. Key by player UUID so death and relog do not reset progress.
    private static final Map<UUID,Double> damageTotals = new HashMap<>();
    private static UUID damageRound;
    public static int damageCommandDepth;

    public static void damage(LivingEntity victim, DamageSource source, float amount) {
        if (damageCommandDepth!=0 || !(source.getEntity() instanceof ServerPlayer p)
                || victim==p || !(victim instanceof Mob || victim instanceof ServerPlayer)) return;
        double dealt=Math.min(amount,victim.getHealth());
        if (!(dealt>0)) return;
        UUID id=playing(p);
        if (id==null) return;
        if (!id.equals(damageRound)) {
            damageTotals.clear();
            damageRound=id;
        }
        double before=damageTotals.getOrDefault(p.getUUID(),0.0);
        if (before>=1000) return;
        double total=Math.min(1000,before+dealt);
        damageTotals.put(p.getUUID(),total);
        var goal=lookup(p,"damage");
        if (goal==null) return;
        for (int n=((int)before/100+1)*100;n<=total;n+=100)
            p.getAdvancements().award(goal,"hp_"+n);
    }

    public static void fallKill(ServerPlayer p, Entity victim, DamageSource source) {
        if (damageCommandDepth==0 && victim instanceof Enemy && source.is(DamageTypes.FALL)
                && playing(p)!=null) win(p,"cliff");
    }

    public static void grill(ServerPlayer p, List<ItemStack> food) {
        if (food.size()!=4 || food.stream().anyMatch(ItemStack::isEmpty) || playing(p)==null) return;
        win(p,"full_grill");
        if (food.stream().map(ItemStack::getItem).distinct().count()==4) win(p,"grill_variety");
    }

    public static void leash(ServerPlayer p) {
        if (playing(p)==null) return;
        // Query only when a leash is attached, never scan nearby entities on each tick.
        long types = Leashable.leashableLeashedTo(p).stream()
            .filter(l -> l instanceof Mob mob && mob.isAlive() && mob.getLeashHolder()==p)
            .map(l -> ((Mob)l).getType()).distinct().limit(3).count();
        if (types==3) win(p,"caravan");
    }

    private static void inventory(ServerPlayer p) {
        var items = p.getInventory().getNonEquipmentItems();
        boolean full = items.size()==36;
        boolean nested = false;
        boolean plant = false;
        boolean potion = effectivePotion(p.getOffhandItem());
        for (var stack : items) {
            if (stack.isEmpty()) { full=false; continue; }
            plant |= stack.getItem()==Items.LARGE_FERN || stack.getItem()==Items.TALL_GRASS;
            potion |= effectivePotion(stack);
            var contents = stack.get(DataComponents.BUNDLE_CONTENTS);
            if (!nested && contents!=null && stack.typeHolder().is(ItemTags.BUNDLES)) {
                for (var inner : contents.items()) {
                    if (inner.item().is(ItemTags.BUNDLES)) { nested=true; break; }
                }
            }
        }
        var offhand=p.getOffhandItem().getItem();
        if (plant || offhand==Items.LARGE_FERN || offhand==Items.TALL_GRASS) win(p,"botany");
        if (potion) win(p,"potion");
        if (nested) win(p,"bundle");
        if (full && items.stream().map(ItemStack::getItem).distinct().count()==36) win(p,"inventory");

        if (p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) return;
        var materials = new HashSet<>();
        var colors = new HashSet<Integer>();
        for (var slot : ARMOR) {
            var stack = p.getItemBySlot(slot);
            var gear = stack.get(DataComponents.EQUIPPABLE);
            if (gear==null || gear.slot()!=slot || gear.assetId().isEmpty()
                    || !stack.typeHolder().is(ItemTags.TRIMMABLE_ARMOR)) return;
            var material = gear.assetId().get();
            materials.add(material);
            var dye = stack.get(DataComponents.DYED_COLOR);
            if (material.equals(EquipmentAssets.LEATHER) && dye!=null && dye.rgb()!=DyedItemColor.LEATHER_COLOR)
                colors.add(dye.rgb());
        }
        if (materials.size()==4) win(p,"mixed_armor");
        if (colors.size()==4) win(p,"dyed_armor");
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
        else if (source.is(DamageTypes.SWEET_BERRY_BUSH)) win(p,"berries");
        else if (source.is(DamageTypes.FALLING_STALACTITE)
                && source.getDirectEntity() instanceof FallingBlockEntity block
                && block.getBlockState().getBlock()==Blocks.POINTED_DRIPSTONE) win(p,"stalactite");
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
            inventoryDelay = 0;
            if (id==null) return;
        }
        if (inventoryDelay--==0) {
            inventory(p);
            inventoryDelay=4;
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
        if (p.getVehicle()!=null && p.getVehicle().getType()==EntityTypes.CAMEL) {
            for (var rider : p.getVehicle().getPassengers())
                if (rider!=p && rider instanceof ServerPlayer other && other.isAlive() && id.equals(playing(other)))
                    win(p,"camel");
        }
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
