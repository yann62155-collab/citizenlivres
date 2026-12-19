package fr.citizen.livres.network;

import fr.citizen.livres.CitizenLivres;
import fr.citizen.livres.LivreData;
import fr.citizen.livres.LivreItem;
import fr.citizen.livres.Registre;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client → serveur : le propriétaire enregistre son livre (et peut le sceller). */
public record SauverLivrePayload(int main, LivreData livre, boolean sceller) implements CustomPacketPayload {

    public static final Type<SauverLivrePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CitizenLivres.MODID, "sauver"));

    public static final StreamCodec<ByteBuf, SauverLivrePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SauverLivrePayload::main,
            LivreData.STREAM_CODEC, SauverLivrePayload::livre,
            ByteBufCodecs.BOOL, SauverLivrePayload::sceller,
            SauverLivrePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnServer(SauverLivrePayload p, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer joueur)) return;
            InteractionHand main = p.main() == 1 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            ItemStack stack = joueur.getItemInHand(main);
            if (!stack.is(Registre.LIVRE_ILLUSTRE.get())) return;

            LivreData actuel = LivreItem.donnees(stack);
            String moi = joueur.getUUID().toString();
            if (actuel.scelle()) {
                refus(joueur, "message.citizenlivres.deja_scelle");
                return;
            }
            if (!actuel.estVierge() && !actuel.proprietaire().equals(moi)) {
                refus(joueur, "message.citizenlivres.pas_proprietaire");
                return;
            }

            // Le serveur garde la main sur le propriétaire et le tampon de la librairie.
            String proprio = actuel.estVierge() ? moi : actuel.proprietaire();
            LivreData neuf = p.livre().nettoye().avecServeur(proprio, p.sceller(), actuel.librairie());
            if (neuf.auteur().isBlank()) neuf = neuf.avecAuteur(joueur.getGameProfile().getName());
            stack.set(Registre.LIVRE.get(), neuf);

            if (p.sceller()) {
                joueur.displayClientMessage(Component.translatable("message.citizenlivres.scelle").withStyle(ChatFormatting.GOLD), true);
                joueur.level().playSound(null, joueur.blockPosition(), SoundEvents.BOOK_PUT, SoundSource.PLAYERS, 1F, 0.8F);
            } else {
                joueur.displayClientMessage(Component.translatable("message.citizenlivres.enregistre").withStyle(ChatFormatting.GRAY), true);
            }
        });
    }

    private static void refus(ServerPlayer joueur, String cle) {
        joueur.displayClientMessage(Component.translatable(cle).withStyle(ChatFormatting.RED), true);
    }
}
