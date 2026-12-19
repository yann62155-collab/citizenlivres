package fr.citizen.livres;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Images des livres : mêmes clés que Citizen Affiches, pour réutiliser son site (port 30089) et son cache.
 * <ul>
 *   <li>{@code site:dossier/image.png} : image importée sur le site des affiches</li>
 *   <li>{@code https://…} : image web</li>
 *   <li>{@code taverne} ou {@code citizenaffiches:taverne} : image fournie avec Citizen Affiches</li>
 * </ul>
 */
public final class ImageCle {

    public static final int MAX_LONGUEUR = 512;
    public static final String SITE = "site:";
    private static final Pattern CHEMIN_SITE = Pattern.compile("[a-z0-9_-]{1,48}/[a-z0-9_-]{1,64}\\.(png|jpg)");

    private ImageCle() {}

    public static boolean estUrl(String cle) {
        String k = cle.toLowerCase(Locale.ROOT);
        return k.startsWith("https://") || k.startsWith("http://");
    }

    /** "" = pas d'image, null = saisie invalide. */
    @Nullable
    public static String normaliser(@Nullable String saisie) {
        if (saisie == null) return "";
        String s = saisie.trim();
        if (s.isEmpty()) return "";
        if (s.length() > MAX_LONGUEUR) return null;
        if (estUrl(s)) return s.contains(" ") ? null : s;
        if (s.toLowerCase(Locale.ROOT).startsWith(SITE)) {
            String chemin = s.substring(SITE.length()).toLowerCase(Locale.ROOT);
            return CHEMIN_SITE.matcher(chemin).matches() ? SITE + chemin : null;
        }
        s = s.toLowerCase(Locale.ROOT);
        if (s.endsWith(".png")) s = s.substring(0, s.length() - 4);
        if (!s.contains(":")) s = "citizenaffiches:" + s;
        ResourceLocation rl = ResourceLocation.tryParse(s);
        return rl == null ? null : rl.toString();
    }
}
