package fr.citizen.livres;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

/**
 * Lien avec Citizen Métiers (lui-même relié à Citizen Economy) : quelle librairie a fabriqué le livre.
 * Lecture par réflexion : le mod se charge aussi sans Citizen Métiers (pas de tampon dans ce cas).
 */
public final class Librairie {

    private static volatile boolean averti;

    private Librairie() {}

    /** "Nom de la librairie (E-0004)", ou "" si le joueur n'est dans aucune librairie active. */
    public static String de(ServerPlayer joueur) {
        if (!ModList.get().isLoaded("citizenmetiers")) return "";
        try {
            Class<?> jobs = Class.forName("fr.citizen.metiers.Jobs");
            Method m = jobs.getMethod("companiesOf", UUID.class);
            Object liste = m.invoke(null, joueur.getUUID());
            if (!(liste instanceof List<?> entreprises)) return "";
            for (Object c : entreprises) {
                if (!"librairie".equals(String.valueOf(appel(c, "metier")))) continue;
                if (!"ACTIVE".equals(String.valueOf(appel(c, "status")))) continue;
                String nom = String.valueOf(appel(c, "name"));
                String matricule = String.valueOf(appel(c, "matricule"));
                return matricule.isBlank() || "null".equals(matricule) ? nom : nom + " (" + matricule + ")";
            }
        } catch (Throwable t) {
            if (!averti) {
                averti = true;
                CitizenLivres.LOGGER.warn("Citizen Livres : lecture de la librairie impossible via Citizen Métiers", t);
            }
        }
        return "";
    }

    private static Object appel(Object o, String methode) {
        try {
            return o.getClass().getMethod(methode).invoke(o);
        } catch (Exception e) {
            return null;
        }
    }
}
