package fr.citizen.livres;

import fr.citizen.livres.client.ClientAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Livre illustré : clic droit pour l'écrire (propriétaire) ou le lire (tout le monde). */
public class LivreItem extends Item {

    public LivreItem(Properties properties) {
        super(properties);
    }

    public static LivreData donnees(ItemStack stack) {
        LivreData d = stack.get(Registre.LIVRE.get());
        return d == null ? LivreData.VIERGE : d;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) ClientAccess.ouvrir(hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** Fabrication (établi, clic ou maj+clic) : la librairie du fabricant est tamponnée dans le livre. */
    @Override
    public void onCraftedBy(ItemStack stack, Level level, Player player) {
        super.onCraftedBy(stack, level, player);
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return;
        LivreData d = donnees(stack);
        if (!d.librairie().isEmpty()) return;
        String lib = Librairie.de(sp);
        if (!lib.isEmpty()) stack.set(Registre.LIVRE.get(), d.avecLibrairie(lib));
    }

    @Override
    public Component getName(ItemStack stack) {
        LivreData d = donnees(stack);
        if (!d.titre().isBlank()) return Component.literal(d.titre());
        return Component.translatable(d.estVierge() ? "item.citizenlivres.livre_vierge" : "item.citizenlivres.livre_sans_titre");
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        LivreData d = donnees(stack);
        if (d.estVierge()) {
            tooltip.add(Component.translatable("tooltip.citizenlivres.vierge").withStyle(ChatFormatting.GRAY));
        } else {
            if (!d.auteur().isBlank()) {
                tooltip.add(Component.translatable("tooltip.citizenlivres.auteur", d.auteur()).withStyle(ChatFormatting.GRAY));
            }
            tooltip.add(Component.translatable("tooltip.citizenlivres.pages", d.pages().size()).withStyle(ChatFormatting.DARK_GRAY));
            tooltip.add(d.scelle()
                    ? Component.translatable("tooltip.citizenlivres.scelle").withStyle(ChatFormatting.GOLD)
                    : Component.translatable("tooltip.citizenlivres.en_cours").withStyle(ChatFormatting.YELLOW));
        }
        if (!d.librairie().isEmpty()) {
            tooltip.add(Component.translatable("tooltip.citizenlivres.librairie", d.librairie())
                    .withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
        }
    }
}
