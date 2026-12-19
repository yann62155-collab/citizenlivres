package fr.citizen.livres.client;

import fr.citizen.livres.CitizenLivres;
import fr.citizen.livres.LivreItem;
import fr.citizen.livres.Registre;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** Point d'entrée client appelé depuis le code commun (jamais exécuté sur un serveur dédié). */
public final class ClientAccess {

    private ClientAccess() {}

    public static void ouvrir(InteractionHand main) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ItemStack stack = mc.player.getItemInHand(main);
        if (!stack.is(Registre.LIVRE_ILLUSTRE.get())) return;
        mc.setScreen(new LivreScreen(main, LivreItem.donnees(stack), mc.player.getUUID().toString()));
    }

    @EventBusSubscriber(modid = CitizenLivres.MODID, value = Dist.CLIENT)
    public static final class Evenements {
        private Evenements() {}

        @SubscribeEvent
        public static void deconnexion(ClientPlayerNetworkEvent.LoggingOut event) {
            Images.vider();
        }
    }
}
