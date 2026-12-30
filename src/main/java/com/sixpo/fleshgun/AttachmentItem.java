package com.sixpo.fleshgun;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Locale;

public class AttachmentItem extends Item {
    public final Attachment type;

    public AttachmentItem(Attachment type) {
        super(new Item.Properties().stacksTo(1));
        this.type = type;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tips, TooltipFlag flag) {
        tips.add(Component.literal("Slot: " + type.slot.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.GRAY));
        stat(tips, "Side spread", type.spreadX);
        stat(tips, "Vertical spread", type.spreadY);
        stat(tips, "Damage", type.damage);
        stat(tips, "Shard speed", type.speed);
        stat(tips, "Reload time", type.reload);
        stat(tips, "Recoil", type.recoil);
        if (type.pellets > 0) tips.add(Component.literal("+" + type.pellets + " shards").withStyle(ChatFormatting.RED));
    }

    private static void stat(List<Component> tips, String name, float mult) {
        if (mult != 1) tips.add(Component.literal(name + " x" + mult).withStyle(ChatFormatting.RED));
    }
}
