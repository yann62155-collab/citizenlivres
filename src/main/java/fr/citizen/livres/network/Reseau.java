package fr.citizen.livres.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Reseau {

    private Reseau() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        // Facultatif : un joueur qui a le mod peut quand même rejoindre un serveur qui ne l'a pas encore.
        PayloadRegistrar registrar = event.registrar("1").optional();
        registrar.playToServer(SauverLivrePayload.TYPE, SauverLivrePayload.STREAM_CODEC, SauverLivrePayload::handleOnServer);
    }
}
