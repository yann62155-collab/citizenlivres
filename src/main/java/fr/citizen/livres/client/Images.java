package fr.citizen.livres.client;

import com.mojang.blaze3d.platform.NativeImage;
import fr.citizen.livres.CitizenLivres;
import fr.citizen.livres.ImageCle;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Images des livres.
 * <p>
 * Avec Citizen Affiches : on passe par son cache, qui sait lire les images du site du serveur
 * (par la connexion Minecraft, sans ouvrir le port aux joueurs), les liens web et les affiches fournies.
 * Sans Citizen Affiches : seuls les liens web https:// sont chargés.
 */
public final class Images {

    public enum Etat { CHARGEMENT, PRET, ECHEC }

    public record Img(Etat etat, @Nullable ResourceLocation texture, int largeur, int hauteur, String erreur) {
        public boolean pret() { return etat == Etat.PRET && texture != null && largeur > 0 && hauteur > 0; }
    }

    private static final Img CHARGEMENT = new Img(Etat.CHARGEMENT, null, 0, 0, "");
    private static final int MAX_OCTETS = 6 * 1024 * 1024;
    private static final int MAX_COTE = 4096;

    private static final Map<String, Img> CACHE = new ConcurrentHashMap<>();
    private static HttpClient http;

    // Accès au cache de Citizen Affiches
    private static boolean pontEssaye;
    @Nullable private static Method aGet, aStatus, aTexture, aWidth, aHeight, aError;

    private Images() {}

    public static Img get(String cle) {
        if (cle == null || cle.isEmpty()) return echec("");
        if (pont()) {
            try {
                Object e = aGet.invoke(null, cle);
                String st = String.valueOf(aStatus.invoke(e));
                Etat etat = "READY".equals(st) ? Etat.PRET : "LOADING".equals(st) ? Etat.CHARGEMENT : Etat.ECHEC;
                return new Img(etat, (ResourceLocation) aTexture.invoke(e), (int) aWidth.invoke(e), (int) aHeight.invoke(e),
                        String.valueOf(aError.invoke(e)));
            } catch (Throwable t) {
                CitizenLivres.LOGGER.warn("Citizen Livres : cache d'images de Citizen Affiches illisible, chargement direct", t);
                aGet = null;
            }
        }
        return direct(cle);
    }

    private static boolean pont() {
        if (aGet != null) return true;
        if (pontEssaye) return false;
        pontEssaye = true;
        if (!ModList.get().isLoaded("citizenaffiches")) return false;
        try {
            Class<?> cache = Class.forName("fr.citizen.affiches.client.ImageCache");
            Class<?> entree = Class.forName("fr.citizen.affiches.client.ImageCache$Entry");
            aStatus = entree.getMethod("status");
            aTexture = entree.getMethod("texture");
            aWidth = entree.getMethod("width");
            aHeight = entree.getMethod("height");
            aError = entree.getMethod("error");
            aGet = cache.getMethod("get", String.class);
            return true;
        } catch (Throwable t) {
            CitizenLivres.LOGGER.warn("Citizen Livres : Citizen Affiches présent mais son cache d'images est introuvable", t);
            return false;
        }
    }

    /** Déconnexion : on libère les images téléchargées par ce mod. */
    public static void vider() {
        Minecraft mc = Minecraft.getInstance();
        CACHE.values().forEach(i -> { if (i.texture() != null) mc.getTextureManager().release(i.texture()); });
        CACHE.clear();
    }

    private static Img echec(String pourquoi) {
        return new Img(Etat.ECHEC, null, 0, 0, pourquoi == null ? "" : pourquoi);
    }

    // ------------------------------------------------------------ sans Citizen Affiches

    private static Img direct(String cle) {
        Img deja = CACHE.get(cle);
        if (deja != null) return deja;
        if (!ImageCle.estUrl(cle)) return echec("Citizen Affiches est nécessaire pour cette image");
        CACHE.put(cle, CHARGEMENT);
        telecharger(cle);
        return CHARGEMENT;
    }

    private static synchronized HttpClient http() {
        if (http == null) {
            http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                    .followRedirects(HttpClient.Redirect.NORMAL).build();
        }
        return http;
    }

    private static void telecharger(String url) {
        CompletableFuture.supplyAsync(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20))
                        .header("User-Agent", "CitizenLivres/1.0 (Minecraft)").GET().build();
                HttpResponse<byte[]> rep = http().send(req, HttpResponse.BodyHandlers.ofByteArray());
                if (rep.statusCode() / 100 != 2) throw new IllegalStateException("HTTP " + rep.statusCode());
                byte[] corps = rep.body();
                if (corps.length > MAX_OCTETS) throw new IllegalStateException("image trop lourde");
                NativeImage img = NativeImage.read(new ByteArrayInputStream(enPng(corps)));
                if (img.getWidth() > MAX_COTE || img.getHeight() > MAX_COTE) {
                    img.close();
                    throw new IllegalStateException("image trop grande");
                }
                return img;
            } catch (Exception ex) {
                String pourquoi = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
                Minecraft.getInstance().execute(() -> CACHE.put(url, echec("Téléchargement impossible (" + pourquoi + ")")));
                return null;
            }
        }, Util.backgroundExecutor()).thenAccept(img -> {
            if (img == null) return;
            Minecraft.getInstance().execute(() -> {
                if (CACHE.get(url) != CHARGEMENT) { img.close(); return; }
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(CitizenLivres.MODID,
                        "web/" + UUID.nameUUIDFromBytes(url.getBytes()));
                int w = img.getWidth(), h = img.getHeight();
                Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(img));
                CACHE.put(url, new Img(Etat.PRET, id, w, h, ""));
            });
        });
    }

    /** NativeImage ne lit que le PNG : conversion des JPG / GIF / BMP. */
    private static byte[] enPng(byte[] data) {
        if (data.length > 8 && (data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G') return data;
        try {
            BufferedImage bi = ImageIO.read(new ByteArrayInputStream(data));
            if (bi == null) return data;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(bi, "png", out);
            return out.toByteArray();
        } catch (Throwable t) {
            return data;
        }
    }
}
