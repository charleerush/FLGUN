package com.sixpo.fleshgun;

import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FleshGun.ID)
public class Events {
    /** No sneaking out of the meat. Server side only: the client must follow what the server says. */
    @SubscribeEvent
    public static void mount(EntityMountEvent e) {
        if (e.getEntity().level().isClientSide || !e.isDismounting()) return;
        if (e.getEntityBeingMounted() instanceof MeatPile pile && !pile.releasing
                && pile.isAlive() && e.getEntityMounting().isAlive()) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity().getVehicle() instanceof MeatPile pile) pile.release();
    }
}
