package fr.citizen.livres;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Registre {

    private Registre() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CitizenLivres.MODID);
    public static final DeferredRegister<DataComponentType<?>> COMPOSANTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, CitizenLivres.MODID);

    /** Contenu du livre (titre, couverture, pages…). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LivreData>> LIVRE =
            COMPOSANTS.register("livre", () -> DataComponentType.<LivreData>builder()
                    .persistent(LivreData.CODEC)
                    .networkSynchronized(LivreData.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    /** L'identifiant contient « livre » : Citizen Métiers en réserve donc la fabrication à la librairie. */
    public static final DeferredItem<LivreItem> LIVRE_ILLUSTRE = ITEMS.register("livre_illustre",
            () -> new LivreItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPOSANTS.register(modBus);
    }
}
