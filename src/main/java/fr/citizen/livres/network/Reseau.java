package fr.citizen.livres.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Reseau {

    private Reseau() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(SauverLivrePayload.TYPE, SauverLivrePayload.STREAM_CODEC, SauverLivrePayload::handleOnServer);
    }
}
