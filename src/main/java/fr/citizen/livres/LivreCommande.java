package fr.citizen.livres;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * /livre (admins) sur le livre tenu en main :
 * desceller, changer de propriétaire, ou remettre le livre à zéro.
 */
public final class LivreCommande {

    private LivreCommande() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("livre")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("desceller").executes(c -> desceller(c.getSource())))
                .then(Commands.literal("proprietaire")
                        .then(Commands.argument("joueur", EntityArgument.player())
                                .executes(c -> proprietaire(c.getSource(), EntityArgument.getPlayer(c, "joueur")))))
                .then(Commands.literal("effacer").executes(c -> effacer(c.getSource()))));
    }

    private static ItemStack livreEnMain(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        ItemStack s = p.getMainHandItem();
        if (!s.is(Registre.LIVRE_ILLUSTRE.get())) s = p.getOffhandItem();
        if (!s.is(Registre.LIVRE_ILLUSTRE.get())) {
            src.sendFailure(Component.translatable("commande.citizenlivres.pas_de_livre"));
            return null;
        }
        return s;
    }

    private static int desceller(CommandSourceStack src) throws CommandSyntaxException {
        ItemStack s = livreEnMain(src);
        if (s == null) return 0;
        s.set(Registre.LIVRE.get(), LivreItem.donnees(s).avecScelle(false));
        src.sendSuccess(() -> Component.translatable("commande.citizenlivres.descelle"), true);
        return 1;
    }

    private static int proprietaire(CommandSourceStack src, ServerPlayer cible) throws CommandSyntaxException {
        ItemStack s = livreEnMain(src);
        if (s == null) return 0;
        s.set(Registre.LIVRE.get(), LivreItem.donnees(s).avecProprietaire(cible.getUUID().toString()));
        src.sendSuccess(() -> Component.translatable("commande.citizenlivres.proprietaire", cible.getGameProfile().getName()), true);
        return 1;
    }

    private static int effacer(CommandSourceStack src) throws CommandSyntaxException {
        ItemStack s = livreEnMain(src);
        if (s == null) return 0;
        // On garde le tampon de la librairie : le livre redevient vierge, comme à la vente.
        s.set(Registre.LIVRE.get(), LivreData.VIERGE.avecLibrairie(LivreItem.donnees(s).librairie()));
        src.sendSuccess(() -> Component.translatable("commande.citizenlivres.efface"), true);
        return 1;
    }
}
