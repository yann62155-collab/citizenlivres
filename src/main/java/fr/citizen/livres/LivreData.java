package fr.citizen.livres;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;

/**
 * Contenu d'un livre illustré, rangé dans l'objet (composant de données).
 *
 * @param titre        titre affiché sur la couverture et comme nom de l'objet
 * @param auteur       nom d'auteur choisi par le joueur (nom RP possible)
 * @param proprietaire UUID du joueur qui écrit le livre ("" = livre vierge, pas encore écrit)
 * @param couverture   image de la couverture (voir {@link ImageCle})
 * @param couleur      index de la couleur de reliure dans {@link #COULEURS}
 * @param pages        pages du livre
 * @param scelle       livre terminé : plus personne ne peut le modifier
 * @param librairie    librairie qui a fabriqué / vendu le livre ("" si inconnue)
 */
public record LivreData(String titre, String auteur, String proprietaire, String couverture, int couleur,
                        List<Page> pages, boolean scelle, String librairie) {

    public static final int MAX_PAGES = 50;
    public static final int MAX_TITRE = 32;
    public static final int MAX_AUTEUR = 32;
    public static final int MAX_TEXTE = 600;

    /** Couleurs de reliure proposées au joueur. */
    public static final int[] COULEURS = {0x6B1E1E, 0x1E2E5A, 0x1E4A2A, 0x4A2E18, 0x151515, 0x4A1E5A, 0x8A6A2A, 0xC8B488};
    public static final String[] NOMS_COULEURS = {"Rouge sombre", "Bleu nuit", "Vert forêt", "Cuir brun", "Noir", "Pourpre", "Or ancien", "Vélin"};

    /** Image en haut de la page, en bas, ou sur toute la page. */
    public static final int IMAGE_HAUT = 0, IMAGE_BAS = 1, IMAGE_PLEINE = 2;

    public record Page(String texte, String image, int disposition) {
        public static final Page VIDE = new Page("", "", IMAGE_HAUT);

        public static final Codec<Page> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("texte", "").forGetter(Page::texte),
                Codec.STRING.optionalFieldOf("image", "").forGetter(Page::image),
                Codec.INT.optionalFieldOf("disposition", IMAGE_HAUT).forGetter(Page::disposition)
        ).apply(i, Page::new));

        public Page {
            texte = texte == null ? "" : texte;
            image = image == null ? "" : image;
        }

        Page nettoyee() {
            String img = ImageCle.normaliser(image);
            return new Page(couper(texte, MAX_TEXTE), img == null ? "" : img,
                    disposition < IMAGE_HAUT || disposition > IMAGE_PLEINE ? IMAGE_HAUT : disposition);
        }
    }

    public static final LivreData VIERGE = new LivreData("", "", "", "", 0, List.of(Page.VIDE), false, "");

    public static final Codec<LivreData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("titre", "").forGetter(LivreData::titre),
            Codec.STRING.optionalFieldOf("auteur", "").forGetter(LivreData::auteur),
            Codec.STRING.optionalFieldOf("proprietaire", "").forGetter(LivreData::proprietaire),
            Codec.STRING.optionalFieldOf("couverture", "").forGetter(LivreData::couverture),
            Codec.INT.optionalFieldOf("couleur", 0).forGetter(LivreData::couleur),
            Page.CODEC.listOf().optionalFieldOf("pages", List.of()).forGetter(LivreData::pages),
            Codec.BOOL.optionalFieldOf("scelle", false).forGetter(LivreData::scelle),
            Codec.STRING.optionalFieldOf("librairie", "").forGetter(LivreData::librairie)
    ).apply(i, LivreData::new));

    public static final StreamCodec<ByteBuf, LivreData> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public LivreData {
        titre = titre == null ? "" : titre;
        auteur = auteur == null ? "" : auteur;
        proprietaire = proprietaire == null ? "" : proprietaire;
        couverture = couverture == null ? "" : couverture;
        librairie = librairie == null ? "" : librairie;
        pages = pages == null || pages.isEmpty() ? List.of(Page.VIDE) : List.copyOf(pages);
    }

    public boolean estVierge() {
        return proprietaire.isEmpty();
    }

    public int couleurRgb() {
        return COULEURS[Math.floorMod(couleur, COULEURS.length)];
    }

    /** Contenu envoyé par un joueur : on borne tout (longueurs, nombre de pages, images). */
    public LivreData nettoye() {
        List<Page> propres = new ArrayList<>();
        for (Page p : pages) {
            if (propres.size() >= MAX_PAGES) break;
            propres.add(p.nettoyee());
        }
        String img = ImageCle.normaliser(couverture);
        return new LivreData(couper(titre.strip(), MAX_TITRE), couper(auteur.strip(), MAX_AUTEUR), proprietaire,
                img == null ? "" : img, Math.floorMod(couleur, COULEURS.length), propres, scelle, librairie);
    }

    /** Remplace les champs que seul le serveur décide (propriétaire, scellé, librairie). */
    public LivreData avecServeur(String proprio, boolean sceller, String lib) {
        return new LivreData(titre, auteur, proprio, couverture, couleur, pages, sceller, lib);
    }

    public LivreData avecAuteur(String nom) {
        return new LivreData(titre, nom, proprietaire, couverture, couleur, pages, scelle, librairie);
    }

    public LivreData avecProprietaire(String proprio) {
        return new LivreData(titre, auteur, proprio, couverture, couleur, pages, scelle, librairie);
    }

    public LivreData avecScelle(boolean s) {
        return new LivreData(titre, auteur, proprietaire, couverture, couleur, pages, s, librairie);
    }

    public LivreData avecLibrairie(String lib) {
        return new LivreData(titre, auteur, proprietaire, couverture, couleur, pages, scelle, lib);
    }

    private static String couper(String s, int max) {
        if (s == null) return "";
        s = s.replace("\r", "").replace("§", "");
        return s.length() > max ? s.substring(0, max) : s;
    }
}
