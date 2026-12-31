package checks;

import static checks.Scenarios.*;
import java.util.List;
import local.yabextra.Tasks;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.phys.*;

final class InteractionChecks {
    private static void inspect(ServerPlayer p) {
        new Tasks().tick(p);
    }

    private static void wear(ServerPlayer p, Item... gear) {
        var slots = List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET);
        for (int i=0;i<4;i++) p.setItemSlot(slots.get(i), new ItemStack(gear[i]));
    }

    private static void backpack(ServerPlayer p) {
        var bag = p.getInventory();
        var outer = new ItemStack(BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse("minecraft:blue_bundle")));
        bag.setItem(0,outer);
        bag.setItem(1,new ItemStack(Items.BUNDLE));
        inspect(p);
        check(!done(p,"bundle"),"adjacent bags do not count");
        outer.set(DataComponents.BUNDLE_CONTENTS,new BundleContents(List.of(
            ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.BUNDLE)))));
        inspect(p);
        check(done(p,"bundle"),"colored outer bundle");
        var types=BuiltInRegistries.ITEM.stream().filter(i -> i!=Items.AIR).limit(36).toList();
        for(int i=0;i<35;i++) bag.setItem(i,new ItemStack(types.get(i)));
        bag.setItem(35,new ItemStack(types.get(0)));
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(types.get(35)));
        inspect(p);
        check(!done(p,"inventory"),"duplicate and offhand excluded");
        bag.setItem(35,new ItemStack(types.get(35)));
        inspect(p);
        check(done(p,"inventory"),"36 unique slots");

        wear(p,Items.CARVED_PUMPKIN,Items.IRON_CHESTPLATE,Items.GOLDEN_LEGGINGS,Items.LEATHER_BOOTS);
        inspect(p);
        check(!done(p,"mixed_armor"),"pumpkin not armor");
        p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.COPPER_HELMET));
        inspect(p);
        check(done(p,"mixed_armor"),"four armor materials");
        wear(p,Items.LEATHER_HELMET,Items.LEATHER_CHESTPLATE,Items.LEATHER_LEGGINGS,Items.LEATHER_BOOTS);
        int color=1;
        for (var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS))
            p.getItemBySlot(slot).set(DataComponents.DYED_COLOR,new DyedItemColor(color++));
        var boots=p.getItemBySlot(EquipmentSlot.FEET);
        inspect(p);
        check(!done(p,"dyed_armor"),"undyed leather rejected");
        boots.set(DataComponents.DYED_COLOR,new DyedItemColor(1));
        inspect(p);
        check(!done(p,"dyed_armor"),"duplicate dye rejected");
        boots.set(DataComponents.DYED_COLOR,new DyedItemColor(4));
        inspect(p);
        check(done(p,"dyed_armor"),"four leather colors");
    }

    private static void grill(ServerPlayer first,ServerPlayer last,int x,Item... food) {
        var world=first.level();
        var pos=new BlockPos(x,90,1);
        world.setBlockAndUpdate(pos,Blocks.CAMPFIRE.defaultBlockState());
        var fire=(CampfireBlockEntity)world.getBlockEntity(pos);
        for (int i=0;i<4;i++)
            if (!fire.placeFood(world,i==3?last:first,new ItemStack(food[i]))) throw new AssertionError("grill "+i);
        check(!fire.placeFood(world,first,new ItemStack(Items.PORKCHOP)) && !done(first,"full_grill"),
            "no credit for other player or failed placement");
    }

    private static final class Thrown extends Snowball {
        Thrown(LivingEntity owner) { super(owner.level(),owner,new ItemStack(Items.SNOWBALL)); }
        void hit(ServerPlayer target) { onHitEntity(new EntityHitResult(target)); }
    }

    static void run(MinecraftServer server,ServerPlayer first) throws Exception {
        var p=player(server,"Tester");
        var w=server.overworld();
        p.setPos(2,90,2);
        // The isolated test world has no connected client to make nearby entities trackable.
        w.getEntityManager().updateChunkStatus(p.chunkPosition(),net.minecraft.world.level.entity.Visibility.TRACKED);
        new ItemStack(Items.MILK_BUCKET).finishUsingItem(w,p);
        check(!done(p,"milk"),"plain milk rejected");
        new ItemStack(Items.MILK_BUCKET).finishUsingItem(w,first);
        check(done(first,"milk") && first.getActiveEffectsMap().isEmpty(),"milk cleared effects");
        grill(first,p,2,Items.BEEF,Items.BEEF,Items.BEEF,Items.BEEF);
        check(done(p,"full_grill") && !done(p,"grill_variety"),"repeated grill ingredients");
        grill(first,p,3,Items.BEEF,Items.CHICKEN,Items.COD,Items.POTATO);
        check(done(p,"grill_variety"),"four different ingredients");
        var frame=new ItemFrame(w,new BlockPos(1,91,2),Direction.NORTH);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.ITEM_FRAME));
        frame.setItem(new ItemStack(Items.ITEM_FRAME));
        frame.interact(p,InteractionHand.MAIN_HAND,Vec3.ZERO);
        check(!done(p,"frame"),"rotation ignored");
        frame.setItem(ItemStack.EMPTY);
        frame.interact(p,InteractionHand.MAIN_HAND,Vec3.ZERO);
        check(done(p,"frame"),"frame in frame");

        new Thrown(first).hit(p);
        check(!done(p,"snowball"),"player snowball rejected");
        var golem=EntityTypes.SNOW_GOLEM.create(w,EntitySpawnReason.COMMAND);
        golem.setPos(p.position());
        w.addFreshEntity(golem);
        new Thrown(golem).hit(p);
        check(done(p,"snowball"),"snow golem hit");
        golem.discard();
        for (var type : List.of(EntityTypes.PIG,EntityTypes.COW,EntityTypes.PIG,EntityTypes.SHEEP)) {
            Mob mob=type.create(w,EntitySpawnReason.COMMAND);
            mob.setPos(p.position());
            check(w.addFreshEntity(mob),"spawn "+type);
            if (type==EntityTypes.SHEEP) {
                mob.setLeashedTo(first,true);
                check(!done(p,"caravan") && !done(first,"caravan"),"duplicates and separate holders rejected");
            }
            mob.setLeashedTo(p,true);
            check(Leashable.leashableLeashedTo(p).contains(mob),"mob visible to holder");
        }
        check(done(p,"caravan"),"three simultaneous leash types");
        backpack(p);
        var ds=w.damageSources();
        Tasks.death(p,ds.stalagmite());
        check(!done(p,"stalactite") && !done(p,"berries"),"fall onto spike is different");
        var pos=new BlockPos(4,94,3);
        var state=Blocks.POINTED_DRIPSTONE.defaultBlockState();
        var falling=FallingBlockEntity.fall(w,pos,state);
        Tasks.death(p,((Fallable)state.getBlock()).getFallDamageSource(falling));
        check(done(p,"stalactite"),"falling dripstone");
        Tasks.death(p,ds.sweetBerryBush());
        check(done(p,"berries"),"sweet berry death");
    }
}
