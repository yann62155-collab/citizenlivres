package fr.citizen.livres.client;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.citizen.livres.ImageCle;
import fr.citizen.livres.LivreData;
import fr.citizen.livres.network.SauverLivrePayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Livre illustré : lecture page par page pour tout le monde,
 * et édition (couverture, titre, pages texte + image) pour le joueur propriétaire tant que le livre n'est pas scellé.
 * Les modifications sont enregistrées à la fermeture.
 */
public class LivreScreen extends Screen {

    private static final int OR = 0xFFB8963E;
    private static final int OR_CLAIR = 0xFFE0C27A;
    private static final int PARCHEMIN = 0xFFEADCB4;
    private static final int ENCRE = 0xFF3B2414;
    private static final int BOIS = 0xFF1A0F08;
    private static final int TEXTE_PANNEAU = 0xFFE8D9B0;
    private static final int ROUGE = 0xFFD07060;
    private static final int LARGEUR_PANNEAU = 190;

    /** Page en cours d'écriture (modifiable, contrairement à LivreData.Page). */
    private static final class PageEdit {
        String texte, image;
        int disposition;

        PageEdit(LivreData.Page p) {
            texte = p.texte();
            image = p.image();
            disposition = p.disposition();
        }

        LivreData.Page fige() {
            return new LivreData.Page(texte, image, disposition);
        }
    }

    private final InteractionHand main;
    private final boolean editable;
    private final boolean appartientAutre;
    private final boolean scelle;
    private final String librairie;

    private String titre, auteur, couverture;
    private int couleur;
    private final List<PageEdit> pages = new ArrayList<>();

    /** En lecture : une page écrite trop longue est répartie sur plusieurs feuilles, pour ne rien couper. */
    private record Feuille(int page, int debut, boolean image) {}
    private final List<Feuille> feuilles = new ArrayList<>();

    /** 0 = couverture, n = page n. */
    private int vue;
    private boolean modifie, envoye, texteDeborde;

    // Mise en page (calculée dans init)
    private int bx, by, bw, bh, rx;

    public LivreScreen(InteractionHand main, LivreData livre, String moi) {
        super(Component.translatable("screen.citizenlivres.titre"));
        this.main = main;
        this.scelle = livre.scelle();
        this.appartientAutre = !livre.estVierge() && !livre.proprietaire().equals(moi);
        this.editable = !scelle && !appartientAutre;
        this.librairie = livre.librairie();
        this.titre = livre.titre();
        this.auteur = livre.auteur();
        this.couverture = livre.couverture();
        this.couleur = livre.couleur();
        for (LivreData.Page p : livre.pages()) pages.add(new PageEdit(p));
        if (pages.isEmpty()) pages.add(new PageEdit(LivreData.Page.VIDE));
    }

    // ------------------------------------------------------------------ widgets

    @Override
    protected void init() {
        bh = Math.max(150, Math.min(height - 60, 260));
        bw = bh * 3 / 4;
        by = 22;
        if (editable) {
            int total = bw + 12 + LARGEUR_PANNEAU;
            bx = Math.max(4, (width - total) / 2);
            rx = bx + bw + 12;
        } else {
            bx = (width - bw) / 2;
        }
        if (!editable) paginer();
        vue = Math.max(0, Math.min(vue, nbVues()));

        // Navigation sous le livre
        int ny = by + bh + 6;
        addRenderableWidget(Button.builder(Component.literal("◀"), b -> aller(vue - 1)).bounds(bx, ny, 20, 20).build()).active = vue > 0;
        addRenderableWidget(Button.builder(Component.literal("▶"), b -> aller(vue + 1)).bounds(bx + bw - 20, ny, 20, 20).build()).active = vue < nbVues();
        if (!editable) {
            addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                    .bounds(bx + bw / 2 - 40, ny, 80, 20).build());
            return;
        }

        int y = by + 10;
        if (vue == 0) {
            EditBox boxTitre = champ(rx, y, LivreData.MAX_TITRE, titre, s -> { titre = s; modifie = true; });
            boxTitre.setHint(Component.translatable("screen.citizenlivres.titre_indice"));
            y += 32;
            champ(rx, y, LivreData.MAX_AUTEUR, auteur, s -> { auteur = s; modifie = true; })
                    .setHint(Component.translatable("screen.citizenlivres.auteur_indice"));
            y += 32;
            champ(rx, y, ImageCle.MAX_LONGUEUR, couverture, s -> { couverture = s; modifie = true; })
                    .setHint(Component.translatable("screen.citizenlivres.image_indice"));
            y += 26;
            addRenderableWidget(Button.builder(nomCouleur(), b -> {
                couleur = Math.floorMod(couleur + 1, LivreData.COULEURS.length);
                modifie = true;
                b.setMessage(nomCouleur());
            }).bounds(rx, y, LARGEUR_PANNEAU, 20).build());
            y += 24;
            addRenderableWidget(Button.builder(Component.translatable("screen.citizenlivres.ecrire"), b -> aller(1))
                    .bounds(rx, y, LARGEUR_PANNEAU, 20).build());
        } else {
            PageEdit page = pages.get(vue - 1);
            int hauteurTexte = Math.max(40, Math.min(110, bh - 140));
            MultiLineEditBox texte = new MultiLineEditBox(font, rx, y, LARGEUR_PANNEAU, hauteurTexte,
                    Component.translatable("screen.citizenlivres.texte_indice"), Component.translatable("screen.citizenlivres.texte"));
            texte.setCharacterLimit(LivreData.MAX_TEXTE);
            texte.setValue(page.texte);
            texte.setValueListener(s -> { page.texte = s; modifie = true; });
            addRenderableWidget(texte);
            y += hauteurTexte + 14;
            champ(rx, y, ImageCle.MAX_LONGUEUR, page.image, s -> { page.image = s; modifie = true; })
                    .setHint(Component.translatable("screen.citizenlivres.image_indice"));
            y += 22;
            addRenderableWidget(Button.builder(nomDisposition(page.disposition), b -> {
                page.disposition = (page.disposition + 1) % 3;
                modifie = true;
                b.setMessage(nomDisposition(page.disposition));
            }).bounds(rx, y, LARGEUR_PANNEAU, 20).build());
            y += 24;
            int demi = LARGEUR_PANNEAU / 2 - 2;
            addRenderableWidget(Button.builder(Component.translatable("screen.citizenlivres.ajouter"), b -> {
                pages.add(vue, new PageEdit(LivreData.Page.VIDE));
                modifie = true;
                aller(vue + 1);
            }).bounds(rx, y, demi, 20).build()).active = pages.size() < LivreData.MAX_PAGES;
            addRenderableWidget(Button.builder(Component.translatable("screen.citizenlivres.supprimer"), b -> {
                pages.remove(vue - 1);
                modifie = true;
                aller(Math.min(vue, pages.size()));
            }).bounds(rx + demi + 4, y, demi, 20).build()).active = pages.size() > 1;
        }

        // Bas du panneau : sceller / fermer
        int demi = LARGEUR_PANNEAU / 2 - 2;
        int basY = by + bh - 20;
        addRenderableWidget(Button.builder(Component.translatable("screen.citizenlivres.sceller"), b -> demanderSceau())
                .bounds(rx, basY, demi, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.citizenlivres.fermer"), b -> onClose())
                .bounds(rx + demi + 4, basY, demi, 20).build());
    }

    private EditBox champ(int x, int y, int max, String valeur, java.util.function.Consumer<String> quandChange) {
        EditBox box = new EditBox(font, x, y, LARGEUR_PANNEAU, 18, Component.empty());
        box.setMaxLength(max);
        box.setValue(valeur);
        box.setResponder(quandChange);
        addRenderableWidget(box);
        return box;
    }

    private Component nomCouleur() {
        return Component.translatable("screen.citizenlivres.couleur", LivreData.NOMS_COULEURS[Math.floorMod(couleur, LivreData.COULEURS.length)]);
    }

    private static Component nomDisposition(int d) {
        return Component.translatable("screen.citizenlivres.disposition." + d);
    }

    private int nbVues() {
        return editable ? pages.size() : feuilles.size();
    }

    private static int lignesQuiTiennent(int place) {
        return place >= 9 ? (place - 9) / 10 + 1 : 0;
    }

    /** Découpe chaque page en feuilles de lecture (mêmes calculs que dessinerPage). */
    private void paginer() {
        feuilles.clear();
        int cw = bw - 20, ch = bh - 28;
        int parFeuille = Math.max(1, lignesQuiTiennent(ch));
        for (int i = 0; i < pages.size(); i++) {
            PageEdit p = pages.get(i);
            String cle = ImageCle.normaliser(p.image);
            boolean image = cle != null && !cle.isEmpty();
            int total = p.texte.isEmpty() ? 0 : font.split(Component.literal(p.texte), cw).size();
            int debut;
            if (image && p.disposition == LivreData.IMAGE_PLEINE) {
                feuilles.add(new Feuille(i, 0, true));
                debut = 0;
            } else {
                int hImg = image ? ch * 45 / 100 : 0;
                int place = !image ? ch : ch - hImg - (p.disposition == LivreData.IMAGE_BAS ? 4 : 6);
                feuilles.add(new Feuille(i, 0, image));
                debut = Math.min(lignesQuiTiennent(place), total);
            }
            while (debut < total) {
                feuilles.add(new Feuille(i, debut, false));
                debut += parFeuille;
            }
        }
        if (feuilles.isEmpty()) feuilles.add(new Feuille(0, 0, false));
    }

    private void aller(int nouvelleVue) {
        vue = Math.max(0, Math.min(nouvelleVue, nbVues()));
        rebuildWidgets();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        // En lecture, flèches gauche/droite pour tourner les pages.
        if (!editable) {
            if (key == GLFW.GLFW_KEY_LEFT && vue > 0) { aller(vue - 1); return true; }
            if (key == GLFW.GLFW_KEY_RIGHT && vue < nbVues()) { aller(vue + 1); return true; }
        }
        return super.keyPressed(key, scan, mods);
    }

    // ------------------------------------------------------------------ enregistrement

    private LivreData construire() {
        List<LivreData.Page> liste = new ArrayList<>();
        for (PageEdit p : pages) liste.add(p.fige());
        return new LivreData(titre, auteur, "", couverture, couleur, liste, false, librairie);
    }

    private void envoyer(boolean sceller) {
        if (envoye) return;
        envoye = true;
        PacketDistributor.sendToServer(new SauverLivrePayload(main == InteractionHand.OFF_HAND ? 1 : 0, construire(), sceller));
    }

    private void demanderSceau() {
        minecraft.setScreen(new ConfirmScreen(oui -> {
            if (oui) {
                envoyer(true);
                minecraft.setScreen(null);
            } else {
                minecraft.setScreen(this);
            }
        }, Component.translatable("screen.citizenlivres.sceller_titre"), Component.translatable("screen.citizenlivres.sceller_texte")));
    }

    @Override
    public void onClose() {
        if (editable && modifie) envoyer(false);
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ dessin

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        if (vue == 0) dessinerCouverture(g, bx, by, bw, bh);
        else if (editable) texteDeborde = dessinerPage(g, bx, by, bw, bh, pages.get(vue - 1), 0, true, vue);
        else {
            Feuille f = feuilles.get(vue - 1);
            dessinerPage(g, bx, by, bw, bh, pages.get(f.page()), f.debut(), f.image(), vue);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, titre.isBlank() ? title : Component.literal(titre), bx + bw / 2, 8, OR_CLAIR);

        if (!editable) {
            if (appartientAutre && !scelle) {
                g.drawCenteredString(font, Component.translatable("screen.citizenlivres.lecture_seule"), width / 2, by + bh + 30, 0xFFA0A0A0);
            }
            return;
        }

        // Numéro de page entre les flèches (en lecture, le bouton Terminé est à cet endroit)
        String ou = vue == 0 ? Component.translatable("screen.citizenlivres.couverture").getString() : vue + " / " + pages.size();
        g.drawCenteredString(font, ou, bx + bw / 2, by + bh + 12, TEXTE_PANNEAU);

        int y = by;
        if (vue == 0) {
            g.drawString(font, Component.translatable("screen.citizenlivres.titre_champ"), rx, y, TEXTE_PANNEAU);
            g.drawString(font, Component.translatable("screen.citizenlivres.auteur"), rx, y + 32, TEXTE_PANNEAU);
            g.drawString(font, Component.translatable("screen.citizenlivres.image_couverture"), rx, y + 64, TEXTE_PANNEAU);
            if (ImageCle.normaliser(couverture) == null) {
                g.drawString(font, Component.translatable("screen.citizenlivres.image_invalide"), rx, y + 152, ROUGE);
            }
        } else {
            PageEdit page = pages.get(vue - 1);
            int hauteurTexte = Math.max(40, Math.min(110, bh - 140));
            g.drawString(font, Component.translatable("screen.citizenlivres.texte"), rx, y, TEXTE_PANNEAU);
            g.drawString(font, page.texte.length() + "/" + LivreData.MAX_TEXTE, rx + LARGEUR_PANNEAU - 40, y, 0xFF909090);
            g.drawString(font, Component.translatable("screen.citizenlivres.image_page"), rx, y + hauteurTexte + 14, TEXTE_PANNEAU);
            int ly = y + hauteurTexte + 94;
            if (ImageCle.normaliser(page.image) == null) {
                g.drawString(font, Component.translatable("screen.citizenlivres.image_invalide"), rx, ly, ROUGE);
                ly += 11;
            }
            if (texteDeborde) {
                g.drawString(font, Component.translatable("screen.citizenlivres.deborde"), rx, ly, 0xFFD8B060);
            }
        }
        g.drawString(font, Component.translatable("screen.citizenlivres.auto"), rx, by + bh - 32, 0xFF909090);
    }

    private void dessinerCouverture(GuiGraphics g, int x, int y, int w, int h) {
        int rgb = LivreData.COULEURS[Math.floorMod(couleur, LivreData.COULEURS.length)];
        int fond = 0xFF000000 | rgb;
        boolean clair = luminance(rgb) > 140;
        int texte = clair ? ENCRE : OR_CLAIR;

        g.fill(x - 3, y - 3, x + w + 3, y + h + 3, BOIS);
        g.fill(x, y, x + w, y + h, fond);
        g.fill(x, y, x + 7, y + h, 0xFF000000 | assombrir(rgb));       // dos de la reliure
        cadre(g, x + 12, y + 8, w - 20, h - 16, clair ? 0xFF8A6A2A : OR);

        List<FormattedCharSequence> lignes = font.split(Component.literal(titre.isBlank() ? "Sans titre" : titre), w - 40);
        int ty = y + 20;
        for (FormattedCharSequence l : lignes) {
            g.drawCenteredString(font, l, x + w / 2 + 3, ty, texte);
            ty += 11;
        }

        int imgHaut = ty + 6, imgBas = y + h - 36;
        String cle = ImageCle.normaliser(couverture);
        if (cle != null && !cle.isEmpty() && imgBas - imgHaut > 20) {
            dessinerImage(g, cle, x + 22, imgHaut, w - 38, imgBas - imgHaut, texte);
        }
        if (!auteur.isBlank()) {
            g.drawCenteredString(font, Component.translatable("screen.citizenlivres.par", auteur), x + w / 2 + 3, y + h - 30, texte);
        }
        if (!librairie.isEmpty()) {
            String lib = font.plainSubstrByWidth(librairie, w - 40);
            g.drawCenteredString(font, lib, x + w / 2 + 3, y + h - 18, clair ? 0xFF6A5A40 : 0xFFA08860);
        }
    }

    /**
     * Dessine une page à partir de la ligne {@code debut} (feuilles suivantes en lecture).
     * {@code avecImage} = false pour une feuille de suite : texte seul sur toute la hauteur.
     * Renvoie true si une partie du texte ne tient pas sur cette feuille.
     */
    private boolean dessinerPage(GuiGraphics g, int x, int y, int w, int h, PageEdit page, int debut, boolean avecImage, int numero) {
        g.fill(x - 3, y - 3, x + w + 3, y + h + 3, BOIS);
        g.fill(x, y, x + w, y + h, PARCHEMIN);
        cadre(g, x + 4, y + 4, w - 8, h - 8, 0xFFC8AE78);

        int cx = x + 10, cy = y + 10, cw = w - 20, ch = h - 28;
        String cle = ImageCle.normaliser(page.image);
        boolean image = avecImage && cle != null && !cle.isEmpty();
        boolean deborde = false;

        if (image && page.disposition == LivreData.IMAGE_PLEINE) {
            dessinerImage(g, cle, cx, cy, cw, ch, ENCRE);
            deborde = !page.texte.isBlank();
        } else {
            int hImg = image ? ch * 45 / 100 : 0;
            int texteY = cy, texteBas = cy + ch;
            if (image && page.disposition == LivreData.IMAGE_BAS) {
                dessinerImage(g, cle, cx, cy + ch - hImg, cw, hImg, ENCRE);
                texteBas = cy + ch - hImg - 4;
            } else if (image) {
                dessinerImage(g, cle, cx, cy, cw, hImg, ENCRE);
                texteY = cy + hImg + 6;
            }
            List<FormattedCharSequence> lignes = page.texte.isEmpty() ? List.of() : font.split(Component.literal(page.texte), cw);
            for (int i = debut; i < lignes.size(); i++) {
                if (texteY + 9 > texteBas) { deborde = true; break; }
                g.drawString(font, lignes.get(i), cx, texteY, ENCRE, false);
                texteY += 10;
            }
        }
        g.drawCenteredString(font, "— " + numero + " —", x + w / 2, y + h - 14, 0xFF8A6A40);
        return deborde;
    }

    /** Image centrée dans le cadre, proportions gardées. */
    private void dessinerImage(GuiGraphics g, String cle, int x, int y, int w, int h, int couleurTexte) {
        Images.Img img = Images.get(cle);
        if (!img.pret()) {
            Component msg = img.etat() == Images.Etat.CHARGEMENT
                    ? Component.translatable("screen.citizenlivres.chargement")
                    : Component.translatable("screen.citizenlivres.introuvable");
            g.drawCenteredString(font, msg, x + w / 2, y + h / 2 - 4, couleurTexte);
            if (img.etat() == Images.Etat.ECHEC && !img.erreur().isEmpty()) {
                g.drawCenteredString(font, font.plainSubstrByWidth(img.erreur(), w), x + w / 2, y + h / 2 + 7, ROUGE);
            }
            return;
        }
        double echelle = Math.min(w / (double) img.largeur(), h / (double) img.hauteur());
        int iw = Math.max(1, (int) (img.largeur() * echelle)), ih = Math.max(1, (int) (img.hauteur() * echelle));
        int ix = x + (w - iw) / 2, iy = y + (h - ih) / 2;
        RenderSystem.enableBlend();
        g.blit(img.texture(), ix, iy, iw, ih, 0F, 0F, img.largeur(), img.hauteur(), img.largeur(), img.hauteur());
        RenderSystem.disableBlend();
    }

    private static void cadre(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c);
        g.fill(x + w - 1, y, x + w, y + h, c);
    }

    private static int luminance(int rgb) {
        int r = (rgb >> 16) & 0xFF, gr = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        return (r * 299 + gr * 587 + b * 114) / 1000;
    }

    private static int assombrir(int rgb) {
        int r = ((rgb >> 16) & 0xFF) * 2 / 3, gr = ((rgb >> 8) & 0xFF) * 2 / 3, b = (rgb & 0xFF) * 2 / 3;
        return (r << 16) | (gr << 8) | b;
    }
}
