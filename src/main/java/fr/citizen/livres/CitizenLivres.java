package fr.citizen.livres;

import com.mojang.logging.LogUtils;
import fr.citizen.livres.network.Reseau;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;

@Mod(CitizenLivres.MODID)
public final class CitizenLivres {

    public static final String MODID = "citizenlivres";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CitizenLivres(IEventBus modBus, ModContainer container) {
        Registre.register(modBus);
        modBus.addListener(Reseau::register);
        modBus.addListener(CitizenLivres::ongletCreatif);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> LivreCommande.register(e.getDispatcher()));
    }

    private static void ongletCreatif(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(Registre.LIVRE_ILLUSTRE.get());
        }
    }
}
