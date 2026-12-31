package checks;

import static checks.Scenarios.*;
import local.yabextra.Tasks;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.Vec3;

final class AdventureChecks {
    private static final EntitySpawnReason REASON=EntitySpawnReason.COMMAND;

    private static void grind(ServerPlayer p) {
        var menu=new GrindstoneMenu(1,p.getInventory());
        p.containerMenu=menu;
        for (int i=0;i<2;i++) {
            var sword=new ItemStack(Items.IRON_SWORD);
            sword.setDamageValue(80);
            menu.getSlot(i).set(sword);
        }
        menu.clicked(2,0,ContainerInput.PICKUP,p);
        check(!menu.getCarried().isEmpty() && !done(p,"disenchant"),"repair without enchantment");
        menu.setCarried(ItemStack.EMPTY);
        var sword=new ItemStack(Items.IRON_SWORD);
        sword.enchant(p.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS),1);
        menu.getSlot(0).set(sword);
        check(!done(p,"disenchant"),"grindstone preview ignored");
        menu.clicked(2,0,ContainerInput.QUICK_MOVE,p);
        check(done(p,"disenchant"),"disenchant on shift-click");
        p.containerMenu=p.inventoryMenu;
    }

    private static void brew(ServerPlayer p) {
        var w=p.level();
        var pos=new BlockPos(5,90,2);
        var state=Blocks.BREWING_STAND.defaultBlockState();
        w.setBlockAndUpdate(pos,state);
        var stand=(BrewingStandBlockEntity)w.getBlockEntity(pos);
        var menu=stand.createMenu(2,p.getInventory(),p);
        p.containerMenu=menu;
        stand.setItem(4,new ItemStack(Items.BLAZE_POWDER));
        for (int i=0;i<3;i++) {
            stand.setItem(0,PotionContents.createItemStack(Items.POTION,i==1?Potions.WEAKNESS:Potions.WATER));
            var ingredient=new ItemStack(i==1?Items.REDSTONE:Items.FERMENTED_SPIDER_EYE);
            if (i==0) stand.setItem(3,ingredient);
            else {
                menu.setCarried(ingredient);
                menu.clicked(3,0,ContainerInput.PICKUP,p);
            }
            check(!stand.getItem(3).isEmpty() && !done(p,"brew"),"ingredient alone ignored");
            for (int tick=0;tick<410;tick++) BrewingStandBlockEntity.serverTick(w,pos,state,stand);
            check(stand.getItem(3).isEmpty(),"brewing cycle finished");
            check(done(p,"brew")==(i==2),"automatic, extended, then hand-brewed "+i);
        }
        p.containerMenu=p.inventoryMenu;
    }

    private static final class TestCamel extends Camel {
        TestCamel(ServerLevel w) { super(EntityTypes.CAMEL,w); }
        void dash() { executeRidersJump(1,Vec3.ZERO); }
    }

    private static void ride(ServerPlayer p,ServerPlayer q,ServerPlayer solo) {
        var camel=new TestCamel(p.level());
        camel.setItemSlot(EquipmentSlot.SADDLE,new ItemStack(Items.SADDLE));
        check(p.startRiding(camel,true,false),"first camel seat");
        new Tasks().tick(p);
        check(!done(p,"camel"),"single idle rider");
        check(q.startRiding(camel,true,false),"second camel seat");
        new Tasks().tick(p);
        new Tasks().tick(q);
        check(done(p,"camel") && done(q,"camel"),"two riders");
        camel.ejectPassengers();
        check(solo.startRiding(camel,true,false),"solo saddle");
        camel.dash();
        check(done(solo,"camel"),"solo rider dash");
        camel.ejectPassengers();
    }

    private static void loot(ServerPlayer p,ServerPlayer q) {
        var w=p.level();
        var pos=new BlockPos(7,90,2);
        w.setBlockAndUpdate(pos,Blocks.CHEST.defaultBlockState());
        var chest=(ChestBlockEntity)w.getBlockEntity(pos);
        chest.setLootTable(BuiltInLootTables.VILLAGE_PLAINS_HOUSE);
        chest.createMenu(3,p.getInventory(),p);
        check(!done(p,"outpost"),"village chest ignored");
        chest.setLootTable(BuiltInLootTables.PILLAGER_OUTPOST);
        chest.createMenu(4,p.getInventory(),p);
        chest.createMenu(5,q.getInventory(),q);
        check(done(p,"outpost") && !done(q,"outpost"),"only first outpost opener");
    }

    private static void fight(MinecraftServer s,ServerPlayer p,ServerPlayer q) {
        var w=s.overworld();
        var ds=w.damageSources();
        var cow=EntityTypes.COW.create(w,REASON);
        var mob=EntityTypes.CREEPER.create(w,REASON);
        cow.setLastHurtByPlayer(p,100);
        cow.die(ds.fall());
        mob.setLastHurtByPlayer(p,100);
        mob.die(ds.lava());
        check(!done(p,"cliff"),"passive target and wrong cause");
        var enemy=EntityTypes.CREEPER.create(w,REASON);
        enemy.setLastHurtByPlayer(p,100);
        enemy.die(ds.fall());
        check(done(p,"cliff"),"hostile fall with vanilla credit");
        var target=EntityTypes.COW.create(w,REASON);
        target.setPos(2,90,2);
        w.addFreshEntity(target);
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),
            "damage "+target.getStringUUID()+" 4 minecraft:player_attack by First");
        check(target.getHealth()==6 && Tasks.damageCommandDepth==0,"attributed damage command ran");
        var tracker=target.getCombatTracker();
        for (int i=0;i<166;i++) tracker.recordDamage(ds.playerAttack(p),100);
        tracker.recordDamage(ds.playerAttack(q),6);
        p.getCombatTracker().recordDamage(ds.playerAttack(p),6);
        check(!done(p,"damage") && !done(q,"damage"),"996 points, command, self, overkill and other player excluded");
        tracker.recordDamage(ds.playerAttack(p),4);
        check(done(p,"damage"),"1000 point milestone");
    }

    static void run(MinecraftServer s,ServerPlayer first) throws Exception {
        var w=s.overworld();
        var p=player(s,"Explorer");
        var q=player(s,"Rider");
        var solo=player(s,"Driver");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.FERN));
        p.setItemInHand(InteractionHand.OFF_HAND,PotionContents.createItemStack(Items.POTION,Potions.AWKWARD));
        new Tasks().tick(p);
        check(!done(p,"potion") && !done(p,"botany"),"small fern and awkward potion");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.LARGE_FERN));
        q.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.TALL_GRASS));
        p.setItemInHand(InteractionHand.OFF_HAND,PotionContents.createItemStack(Items.SPLASH_POTION,Potions.WEAKNESS));
        new Tasks().tick(p);
        new Tasks().tick(q);
        check(done(p,"botany") && done(q,"botany") && done(p,"potion") && !done(p,"brew"),"both plants, splash potion");
        grind(p);
        brew(first);
        ride(p,q,solo);
        loot(p,q);
        var hog=EntityTypes.HOGLIN.create(w,REASON);
        CriteriaTriggers.BRED_ANIMALS.trigger(p,hog,EntityTypes.HOGLIN.create(w,REASON),EntityTypes.HOGLIN.create(w,REASON));
        CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(p,EntityTypes.SILVERFISH.create(w,REASON),w.damageSources().playerAttack(p));
        check(done(p,"hoglets") && done(p,"silverfish"),"hoglin and silverfish advancement filters");
        fight(s,first,q);
    }
}
