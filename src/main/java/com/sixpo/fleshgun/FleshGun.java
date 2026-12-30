package com.sixpo.fleshgun;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

@Mod(FleshGun.ID)
public class FleshGun {
    public static final String ID = "fleshgun";

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final List<RegistryObject<Item>> TAB_ITEMS = new ArrayList<>();

    public static final RegistryObject<Item> GUN = item("flesh_shotgun", GunItem::new);
    public static final RegistryObject<Item> SHELL = plain("bone_shell");
    public static final RegistryObject<Item> LOB_ROUND = plain("meat_lob_round");
    public static final RegistryObject<Item> SHARD_ITEM = ITEMS.register("bone_shard", () -> new Item(new Item.Properties()));
    static {
        for (Attachment a : Attachment.values()) item(a.id(), () -> new AttachmentItem(a));
    }

    public static final RegistryObject<EntityType<BoneShard>> BONE_SHARD = ENTITIES.register("bone_shard",
            () -> EntityType.Builder.<BoneShard>of(BoneShard::new, MobCategory.MISC)
                    .sized(0.2f, 0.2f).clientTrackingRange(6).updateInterval(2).build("bone_shard"));
    public static final RegistryObject<EntityType<MeatLob>> MEAT_LOB = ENTITIES.register("meat_lob",
            () -> EntityType.Builder.<MeatLob>of(MeatLob::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(6).updateInterval(2).build("meat_lob"));
    public static final RegistryObject<EntityType<MeatPile>> MEAT_PILE = ENTITIES.register("meat_pile",
            () -> EntityType.Builder.<MeatPile>of(MeatPile::new, MobCategory.MISC)
                    .sized(0.9f, 0.4f).clientTrackingRange(8).updateInterval(1).build("meat_pile"));

    public static final RegistryObject<SoundEvent> FIRE = sound("fire"), OPEN = sound("open"), LOAD = sound("load"),
            CLOSE = sound("close"), DRY = sound("dry"), LOB = sound("lob"), SPLAT = sound("splat"),
            SQUISH = sound("squish"), WARN = sound("warn"), GOOD = sound("good"), GREAT = sound("great"),
            FAIL = sound("fail"), FREE = sound("free"), ATTACH = sound("attach");

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.fleshgun"))
                .icon(() -> new ItemStack(GUN.get()))
                .displayItems((params, out) -> TAB_ITEMS.forEach(i -> out.accept(i.get())))
                .build());
    }

    private static RegistryObject<Item> item(String name, Supplier<Item> make) {
        RegistryObject<Item> o = ITEMS.register(name, make);
        TAB_ITEMS.add(o);
        return o;
    }

    private static RegistryObject<Item> plain(String name) { return item(name, () -> new Item(new Item.Properties())); }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(rl(name)));
    }

    public static ResourceLocation rl(String path) { return new ResourceLocation(ID, path); }

    public FleshGun() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        ENTITIES.register(bus);
        SOUNDS.register(bus);
        TABS.register(bus);
        Net.register();
    }
}
