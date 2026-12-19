# Citizen Livres

Livres illustrés pour le serveur RP Citizen (NeoForge 21.1.215 / Minecraft 1.21.1, Java 21).

## Principe

- **Fabrication réservée à la librairie** : le livre illustré vierge (`citizenlivres:livre_illustre`) se fabrique avec un livre, une poche d'encre, une plume et du papier. Citizen Métiers réserve déjà tout objet « livre » aux entreprises à l'emblème **LIB** : les autres joueurs ne peuvent pas le fabriquer, ils doivent l'acheter à la librairie.
- **Tampon de la librairie** : à la fabrication, le nom et le matricule de la librairie sont inscrits dans le livre (« Vendu par la librairie … »). Ce tampon ne peut pas être modifié par le joueur.
- **Écrit par le joueur** : clic droit sur le livre. Le premier joueur qui l'écrit en devient le propriétaire ; lui seul peut le modifier. Les autres joueurs peuvent seulement le lire.
- **Couverture** : titre, auteur (nom RP possible), couleur de reliure (8 couleurs), image de couverture.
- **Pages** (jusqu'à 50) : texte (600 caractères) et une image par page, en haut, en bas ou en pleine page.
- **Sceller** : le propriétaire peut sceller le livre une fois terminé. Plus personne ne peut alors le modifier.
- Les modifications sont enregistrées à la fermeture du livre.

## Images

Les images utilisent les mêmes liens que Citizen Affiches :

- `site:dossier/image.png` : image importée sur le site des affiches (port 30089). Elle passe par la connexion Minecraft, donc les joueurs n'ont pas besoin d'accéder au port du site.
- `https://…` : image web (png, jpg).
- `taverne`, `decret_royal`… : images fournies avec Citizen Affiches.

Sans Citizen Affiches, seuls les liens `https://` fonctionnent.

## Commandes (admins, niveau 2)

Sur le livre tenu en main :

| Commande | Effet |
|---|---|
| `/livre desceller` | Rend le livre de nouveau modifiable par son propriétaire |
| `/livre proprietaire <joueur>` | Donne le livre à un autre joueur (il pourra le modifier) |
| `/livre effacer` | Remet le livre à zéro (vierge), en gardant le tampon de la librairie |

## Dépendances

- Obligatoire : NeoForge 21.1.215.
- Facultatif : `citizenaffiches` (images), `citizenmetiers` (restriction librairie + tampon).
- À installer côté serveur **et** chez les joueurs (Citizen Updater).

## Compilation

GitHub Actions compile le mod à chaque push et publie le `.jar` dans les Releases.
En local : `./gradlew build` → `build/libs/citizenlivres-1.0.0.jar`.
