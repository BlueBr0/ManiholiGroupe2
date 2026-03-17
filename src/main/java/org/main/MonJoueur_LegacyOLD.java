package org.main;

import jeu.Joueur;
import jeu.Plateau;
import jeu.aetoile.Noeud;

import java.awt.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;

/**
 * Joueur Manihòli — Stratégie combinée.
 *
 * <p>Ce fichier propose 4 stratégies distinctes :</p>
 * <ol>
 *   <li>{@link #stratGreedyAmeliore}  - Greedy amélioré : moulin non possédé le plus proche (chemin A*)</li>
 *   <li>{@link #stratEnergie}         - Énergie d'abord : recharger en oliveraie avant de foncer</li>
 *   <li>{@link #stratMaxMoulins}      - Rentabilité maximale : score bouteilles/distance</li>
 *   <li>{@link #stratCombinee}        - Combinée finale : énergie + rentabilité + phase de jeu</li>
 * </ol>
 *
 * <p><b>Méthodes JAR réelles utilisées :</b></p>
 * <ul>
 *   <li>{@code donneRessources()} — énergie du joueur (0..RESSOURCES_MAX)</li>
 *   <li>{@code donnePoints()}     — bouteilles d'huile accumulées</li>
 *   <li>{@code donneRang()}       — rang du joueur (0=bleu, 1=vert, 2=rouge, 3=jaune)</li>
 *   <li>{@code donnePosition()}   — position actuelle (Point)</li>
 *   <li>{@code Plateau.cherche(Point, int, int)} — scan de la carte</li>
 *   <li>{@code Plateau.donneCheminEntre(Point, Point)} — chemin A*</li>
 *   <li>{@code Plateau.donneTourCourant()} — tour actuel</li>
 *   <li>{@code Plateau.donneNombreDeTours()} — nombre total de tours</li>
 *   <li>{@code Plateau.donneContenuCellule(int, int)} — retourne un int (constantes ENDROIT_xxx)</li>
 *   <li>{@code Plateau.donneUtilisateurDeLUniteDeProduction(int)} — propriétaire du moulin (-1 si pas un moulin, 0 si libre, 1-4 si joueur)</li>
 *   <li>{@code Plateau.CHERCHE_PRODUCTION} — constante pour chercher les moulins</li>
 *   <li>{@code Plateau.CHERCHE_RESSOURCE}  — constante pour chercher les oliveraies</li>
 * </ul>
 *
 * @author Équipe
 */
public class MonJoueur_LegacyOLD extends Joueur {

    // =========================================================
    // Seuils de décision (en points d'énergie)
    // =========================================================

    /** Énergie critique : on fonce vers une oliveraie immédiatement. */
    private static final int SEUIL_ENERGIE_CRITIQUE = 25;

    /** Énergie basse : on envisage une recharge préventive si une oliveraie est proche. */
    private static final int SEUIL_ENERGIE_BAS = 45;

    /** Coût de prise d'un moulin en énergie (règle du jeu). */
    private static final int COUT_MOULIN = 20;

    /** Rayon de scan maximal (carte 30×30 max, ~45 de diagonale). */
    private static final int RAYON_MAX = 45;

    /** Nombre de tours restants en dessous duquel on bascule en greedy pur. */
    private static final int SEUIL_FIN_PARTIE = 50;

    // =========================================================
    // Constructeur
    // =========================================================

    public MonJoueur_LegacyOLD(String sonNom) {
        super(sonNom);
    }

    // =========================================================
    // Point d'entrée principal
    // =========================================================

    /**
     * Action principale du joueur, appelée à chaque tour par le MaitreDuJeu.
     *
     * <p>Pour choisir une stratégie, décommentez la ligne correspondante.
     * Toute exception est interceptée et retourne {@link Action#RIEN} pour
     * éviter les pénalités de plantage lors du tournoi.</p>
     *
     * @param etatDuJeu état courant du plateau
     * @return l'action choisie par le joueur
     */
    @Override
    public Action faitUneAction(Plateau etatDuJeu) {
        try {
            // ---- Choisir la stratégie active (décommenter une seule ligne) ----
            // return stratGreedyAmeliore(etatDuJeu);  // Stratégie 1
            // return stratEnergie(etatDuJeu);          // Stratégie 2
            // return stratMaxMoulins(etatDuJeu);       // Stratégie 3
            return stratCombinee(etatDuJeu);            // Stratégie 4 (recommandée)

        } catch (Exception e) {
            return Action.RIEN; // filet de sécurité anti-plantage
        }
    }

    // =========================================================
    // STRATÉGIE 1 — Greedy amélioré
    // =========================================================

    /**
     * Stratégie 1 : Greedy amélioré.
     *
     * <p><b>Principe :</b> Se diriger vers le moulin non possédé dont le chemin A*
     * est le plus court. Si l'énergie est insuffisante pour prendre un moulin
     * (énergie {@literal <} {@link #COUT_MOULIN}), on va d'abord en oliveraie.</p>
     *
     * @param etatDuJeu état courant du plateau
     * @return action vers le moulin le plus proche non possédé
     */
    public Action stratGreedyAmeliore(Plateau etatDuJeu) {
        Point maPos = this.donnePosition();

        // Énergie insuffisante pour saisir un moulin → oliveraie d'abord
        if (this.donneRessources() < COUT_MOULIN) {
            Action a = allerVersOliveraie(maPos, etatDuJeu);
            if (a != Action.RIEN) return a;
        }

        ArrayList<Point> moulins = donneMoulins(maPos, etatDuJeu);
        if (moulins.isEmpty()) return Action.RIEN;

        // Choisir le moulin non possédé avec le chemin A* le plus court
        Point cible       = null;
        int   longueurMin = Integer.MAX_VALUE;

        for (Point p : moulins) {
            if (!estAMoi(etatDuJeu, p)) {
                ArrayList<Noeud> chemin = etatDuJeu.donneCheminEntre(maPos, p);
                if (chemin != null && chemin.size() < longueurMin) {
                    longueurMin = chemin.size();
                    cible       = p;
                }
            }
        }

        if (cible == null) return Action.RIEN;
        return cheminVersAction(maPos, etatDuJeu.donneCheminEntre(maPos, cible));
    }

    // =========================================================
    // STRATÉGIE 2 — Énergie d'abord
    // =========================================================

    /**
     * Stratégie 2 : Énergie d'abord.
     *
     * <p><b>Arbre de décision :</b></p>
     * <ol>
     *   <li>Énergie ≤ {@link #SEUIL_ENERGIE_CRITIQUE} → foncer vers l'oliveraie la plus proche.</li>
     *   <li>Énergie ≤ {@link #SEUIL_ENERGIE_BAS} ET oliveraie à ≤ 5 cases → recharge préventive.</li>
     *   <li>Sinon → greedy sur les moulins (distance euclidienne).</li>
     * </ol>
     *
     * @param etatDuJeu état courant du plateau
     * @return action priorisant la gestion de l'énergie
     */
    public Action stratEnergie(Plateau etatDuJeu) {
        Point maPos   = this.donnePosition();
        int   energie = this.donneRessources();

        // Priorité 1 : énergie critique → oliveraie immédiatement
        if (energie <= SEUIL_ENERGIE_CRITIQUE) {
            Action a = allerVersOliveraie(maPos, etatDuJeu);
            if (a != Action.RIEN) return a;
        }

        // Priorité 2 : énergie basse + oliveraie proche → recharge préventive
        if (energie <= SEUIL_ENERGIE_BAS) {
            Point oliveraieProche = trouverOliveraieProche(maPos, etatDuJeu, 5);
            if (oliveraieProche != null) {
                Action a = cheminVersAction(maPos, etatDuJeu.donneCheminEntre(maPos, oliveraieProche));
                if (a != Action.RIEN) return a;
            }
        }

        // Priorité 3 : moulin non possédé le plus proche (distance euclidienne)
        ArrayList<Point> moulins = donneMoulins(maPos, etatDuJeu);
        if (moulins.isEmpty()) return Action.RIEN;

        Point  cible   = null;
        double distMin = Double.MAX_VALUE;

        for (Point p : moulins) {
            if (!estAMoi(etatDuJeu, p)) {
                double d = maPos.distance(p);
                if (d < distMin) {
                    distMin = d;
                    cible   = p;
                }
            }
        }

        if (cible == null) return Action.RIEN;
        return cheminVersAction(maPos, etatDuJeu.donneCheminEntre(maPos, cible));
    }

    // =========================================================
    // STRATÉGIE 3 — Rentabilité maximale
    // =========================================================

    /**
     * Stratégie 3 : Rentabilité maximale.
     *
     * <p><b>Formule :</b></p>
     * <pre>
     *   distanceChemin    = longueur du chemin A* (nombre de pas)
     *   bouteillesGagnées = max(0, toursRestants - distanceChemin)
     *   score             = bouteillesGagnées / (distanceChemin + 1)
     * </pre>
     *
     * @param etatDuJeu état courant du plateau
     * @return action vers le moulin le plus rentable
     */
    public Action stratMaxMoulins(Plateau etatDuJeu) {
        Point maPos         = this.donnePosition();
        int   toursRestants = etatDuJeu.donneNombreDeTours() - etatDuJeu.donneTourCourant();

        // Énergie insuffisante → oliveraie d'abord
        if (this.donneRessources() < COUT_MOULIN) {
            Action a = allerVersOliveraie(maPos, etatDuJeu);
            if (a != Action.RIEN) return a;
        }

        ArrayList<Point> moulins = donneMoulins(maPos, etatDuJeu);
        if (moulins.isEmpty()) return Action.RIEN;

        Point  cible         = null;
        double meilleurScore = Double.NEGATIVE_INFINITY;

        for (Point p : moulins) {
            if (estAMoi(etatDuJeu, p)) continue;

            ArrayList<Noeud> chemin = etatDuJeu.donneCheminEntre(maPos, p);
            if (chemin == null || chemin.isEmpty()) continue;

            int    distanceChemin    = chemin.size();
            int    bouteillesGagnees = Math.max(0, toursRestants - distanceChemin);
            double score             = (double) bouteillesGagnees / (distanceChemin + 1);

            if (score > meilleurScore) {
                meilleurScore = score;
                cible         = p;
            }
        }

        if (cible == null) return Action.RIEN;
        return cheminVersAction(maPos, etatDuJeu.donneCheminEntre(maPos, cible));
    }

    // =========================================================
    // STRATÉGIE 4 — Stratégie combinée (recommandée)
    // =========================================================

    /**
     * Stratégie 4 : Stratégie combinée — adaptée à chaque phase de la partie.
     *
     * <p><b>Arbre de décision par priorité décroissante :</b></p>
     * <ol>
     *   <li><b>Énergie critique (≤ 25)</b> → oliveraie immédiatement.</li>
     *   <li><b>Fin de partie (≤ {@link #SEUIL_FIN_PARTIE} tours restants)</b> → greedy pur via A*.</li>
     *   <li><b>Énergie basse (≤ 45) + oliveraie à ≤ 6 cases + aucun moulin à ≤ 8 cases</b>
     *       → recharge préventive.</li>
     *   <li><b>Phase normale</b> → moulin le plus rentable (score bouteilles/distance).</li>
     * </ol>
     *
     * @param etatDuJeu état courant du plateau
     * @return la meilleure action selon le contexte
     */
    public Action stratCombinee(Plateau etatDuJeu) {
        Point maPos         = this.donnePosition();
        int   energie       = this.donneRessources();
        int   toursRestants = etatDuJeu.donneNombreDeTours() - etatDuJeu.donneTourCourant();

        // --- Priorité 1 : énergie critique → oliveraie absolument ---
        if (energie <= SEUIL_ENERGIE_CRITIQUE) {
            Action a = allerVersOliveraie(maPos, etatDuJeu);
            if (a != Action.RIEN) return a;
        }

        // --- Priorité 2 : fin de partie → greedy pur ---
        if (toursRestants <= SEUIL_FIN_PARTIE) {
            return stratGreedyAmeliore(etatDuJeu);
        }

        // --- Priorité 3 : recharge préventive si énergie basse,
        //     oliveraie proche et aucun moulin immédiatement accessible ---
        if (energie <= SEUIL_ENERGIE_BAS) {
            Point oliveraieProche = trouverOliveraieProche(maPos, etatDuJeu, 6);
            if (oliveraieProche != null) {
                boolean moulinProche = false;
                for (Point p : donneMoulins(maPos, etatDuJeu)) {
                    if (!estAMoi(etatDuJeu, p) && maPos.distance(p) <= 8) {
                        moulinProche = true;
                        break;
                    }
                }
                if (!moulinProche) {
                    Action a = cheminVersAction(maPos, etatDuJeu.donneCheminEntre(maPos, oliveraieProche));
                    if (a != Action.RIEN) return a;
                }
            }
        }

        // --- Priorité 4 : phase normale → moulin le plus rentable ---
        ArrayList<Point> moulins = donneMoulins(maPos, etatDuJeu);
        if (moulins.isEmpty()) return Action.RIEN;

        Point  cible         = null;
        double meilleurScore = Double.NEGATIVE_INFINITY;

        for (Point p : moulins) {
            if (estAMoi(etatDuJeu, p)) continue;

            ArrayList<Noeud> chemin = etatDuJeu.donneCheminEntre(maPos, p);
            if (chemin == null || chemin.isEmpty()) continue;

            int    distanceChemin    = chemin.size();
            int    bouteillesGagnees = Math.max(0, toursRestants - distanceChemin);
            double score             = (double) bouteillesGagnees / (distanceChemin + 1);

            if (score > meilleurScore) {
                meilleurScore = score;
                cible         = p;
            }
        }

        if (cible == null) return Action.RIEN;
        return cheminVersAction(maPos, etatDuJeu.donneCheminEntre(maPos, cible));
    }

    // =========================================================
    // Méthodes utilitaires
    // =========================================================

    /**
     * Teste si le moulin situé en {@code p} appartient déjà à ce joueur.
     *
     * <p>On utilise {@link Plateau#donneUtilisateurDeLUniteDeProduction(int)} qui retourne
     * le rang du propriétaire + 1 (soit 1..4), ou 0 si le moulin est libre, ou -1 si
     * la cellule n'est pas un moulin. Le rang de ce joueur ({@link #donneRang()}) est 0..3,
     * donc on compare avec {@code donneRang() + 1}.</p>
     *
     * @param etatDuJeu plateau courant
     * @param p         position de la cellule à tester
     * @return {@code true} si ce moulin nous appartient déjà
     */
    private boolean estAMoi(Plateau etatDuJeu, Point p) {
        int contenu      = etatDuJeu.donneContenuCellule(p.x, p.y);
        int proprietaire = Plateau.donneUtilisateurDeLUniteDeProduction(contenu);
        // donneUtilisateurDeLUniteDeProduction renvoie rang+1 pour le joueur propriétaire
        return proprietaire == (this.donneRang() + 1);
    }

    /**
     * Convertit le premier pas d'un chemin A* en action de déplacement.
     *
     * <p>Le chemin retourné par {@link Plateau#donneCheminEntre} inclut souvent
     * le nœud de départ. On parcourt donc le chemin pour trouver le premier nœud
     * dont les coordonnées diffèrent de la position actuelle.</p>
     *
     * @param maPos  position actuelle du joueur
     * @param chemin chemin calculé par A*
     * @return action correspondant au premier déplacement
     */
    public Action cheminVersAction(Point maPos, ArrayList<Noeud> chemin) {
        if (chemin == null || chemin.isEmpty()) return Action.RIEN;

        Noeud prochain = null;
        for (Noeud n : chemin) {
            if (n.getX() != maPos.x || n.getY() != maPos.y) {
                prochain = n;
                break;
            }
        }

        if (prochain == null) return Action.RIEN;

        int dx = prochain.getX() - maPos.x;
        int dy = prochain.getY() - maPos.y;

        if (dx < 0) return Action.GAUCHE;
        if (dx > 0) return Action.DROITE;
        if (dy < 0) return Action.HAUT;
        if (dy > 0) return Action.BAS;

        return Action.RIEN;
    }

    /**
     * Retourne la liste de tous les moulins visibles depuis {@code maPos}.
     *
     * @param maPos     position de référence
     * @param etatDuJeu plateau courant
     * @return liste des points de moulins (jamais null)
     */
    private ArrayList<Point> donneMoulins(Point maPos, Plateau etatDuJeu) {
        HashMap<Integer, ArrayList<Point>> scan =
                etatDuJeu.cherche(maPos, RAYON_MAX, Plateau.CHERCHE_PRODUCTION);
        ArrayList<Point> moulins = scan.get(Plateau.CHERCHE_PRODUCTION);
        return (moulins != null) ? moulins : new ArrayList<>();
    }

    /**
     * Retourne la liste de toutes les oliveraies visibles depuis {@code maPos}.
     *
     * @param maPos     position de référence
     * @param etatDuJeu plateau courant
     * @return liste des points d'oliveraies (jamais null)
     */
    private ArrayList<Point> donneOliveraies(Point maPos, Plateau etatDuJeu) {
        HashMap<Integer, ArrayList<Point>> scan =
                etatDuJeu.cherche(maPos, RAYON_MAX, Plateau.CHERCHE_RESSOURCE);
        ArrayList<Point> oliveraies = scan.get(Plateau.CHERCHE_RESSOURCE);
        return (oliveraies != null) ? oliveraies : new ArrayList<>();
    }

    /**
     * Trouve l'oliveraie la plus proche en distance euclidienne dans un rayon donné.
     *
     * @param maPos     position actuelle
     * @param etatDuJeu plateau courant
     * @param rayonMax  distance euclidienne maximale
     * @return position de l'oliveraie la plus proche, ou {@code null} si aucune
     */
    private Point trouverOliveraieProche(Point maPos, Plateau etatDuJeu, int rayonMax) {
        Point  plusProche = null;
        double distMin    = Double.MAX_VALUE;

        for (Point p : donneOliveraies(maPos, etatDuJeu)) {
            double dist = maPos.distance(p);
            if (dist <= rayonMax && dist < distMin) {
                distMin    = dist;
                plusProche = p;
            }
        }
        return plusProche;
    }

    /**
     * Calcule l'action pour se diriger vers l'oliveraie dont le chemin A* est le plus court.
     *
     * @param maPos     position actuelle
     * @param etatDuJeu plateau courant
     * @return action vers l'oliveraie, ou {@link Action#RIEN} si aucune trouvée
     */
    private Action allerVersOliveraie(Point maPos, Plateau etatDuJeu) {
        ArrayList<Point> oliveraies = donneOliveraies(maPos, etatDuJeu);
        if (oliveraies.isEmpty()) return Action.RIEN;

        Point cible       = null;
        int   longueurMin = Integer.MAX_VALUE;

        for (Point p : oliveraies) {
            ArrayList<Noeud> chemin = etatDuJeu.donneCheminEntre(maPos, p);
            if (chemin != null && chemin.size() < longueurMin) {
                longueurMin = chemin.size();
                cible       = p;
            }
        }

        if (cible == null) return Action.RIEN;
        return cheminVersAction(maPos, etatDuJeu.donneCheminEntre(maPos, cible));
    }

    /**
     * Retourne la liste des autres joueurs présents sur le plateau.
     *
     * @param etatDuJeu plateau courant
     * @return liste des joueurs autres que soi-même
     */
    public ArrayList<Joueur> donneAutresJoueurs(Plateau etatDuJeu) {
        ArrayList<Joueur> autres = new ArrayList<>(Arrays.asList(etatDuJeu.donneJoueurs()));
        autres.removeIf(j -> j.donneNom().equals(this.donneNom()));
        return autres;
    }
}
