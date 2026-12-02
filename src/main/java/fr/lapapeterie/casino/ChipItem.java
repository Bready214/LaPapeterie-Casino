package fr.lapapeterie.casino;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Un jeton de casino d'une valeur fixe en euros. */
public class ChipItem extends Item {
    private final int value;

    public ChipItem(int value, Properties props) {
        super(props);
        this.value = value;
    }

    public int value() {
        return value;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Valeur : " + value + " €").withStyle(ChatFormatting.GOLD));
        if (stack.getCount() > 1) {
            tip.add(Component.literal("Pile : " + (long) value * stack.getCount() + " €").withStyle(ChatFormatting.GRAY));
        }
        tip.add(Component.literal("À échanger à la caisse du casino").withStyle(ChatFormatting.DARK_GRAY));
    }
}
