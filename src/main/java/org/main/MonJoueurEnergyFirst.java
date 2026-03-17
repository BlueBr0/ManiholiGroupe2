package org.main;

import jeu.Joueur;
import jeu.Plateau;

import java.awt.*;
import java.util.ArrayList;

/**
 * Stratégie basée sur l'énergie
 **/
public class MonJoueurEnergyFirst extends Joueur {

    /** Seuil d'énergie en dessous duquel le joueur se rend immédiatement à une oliveraie. */
    private static final int SEUIL_ENERGIE_CRITIQUE = 25;

    /**
     * Seuil d'énergie en dessous duquel le joueur effectue une recharge préventive
     * si une oliveraie est proche.
     */
    private static final int SEUIL_ENERGIE_BAS = 45;

    /** Rayon (en distance euclidienne) pour considérer une oliveraie comme « proche ». */
    private static final int RAYON_OLIVERAIE_PROCHE = 5;

    private final Utility routeManager = new Utility();

    public MonJoueurEnergyFirst(String nom) {
        super(nom);
    }

    // -------------------------------------------------------------------------
    // Point d'entrée
    // -------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     *
     * <p>Délègue à {@link #stratEnergie(Plateau)}. Retourne {@code RIEN}
     * en cas d'exception pour ne jamais planter le jeu.</p>
     */
    @Override
    public Action faitUneAction(Plateau etatDuJeu) {
        try {
            return stratEnergie(etatDuJeu);
        } catch (Exception e) {
            return Action.RIEN;
        }
    }

    // -------------------------------------------------------------------------
    // Stratégie
    // -------------------------------------------------------------------------

    /**
     * Stratégie « Énergie d'abord » en trois priorités :
     *
     * <ol>
     *   <li><b>Critique</b> – énergie ≤ {@link #SEUIL_ENERGIE_CRITIQUE} :
     *       aller immédiatement à l'oliveraie la plus proche (chemin A*).</li>
     *   <li><b>Préventif</b> – énergie ≤ {@link #SEUIL_ENERGIE_BAS} et une
     *       oliveraie se trouve dans {@link #RAYON_OLIVERAIE_PROCHE} cases :
     *       se recharger avant d'attaquer un moulin.</li>
     *   <li><b>Normal</b> – se diriger vers le moulin non possédé le plus proche
     *       (distance euclidienne).</li>
     * </ol>
     *
     * @param etatDuJeu état courant du plateau
     * @return l'action à effectuer ce tour
     */
    public Action stratEnergie(Plateau etatDuJeu) {
        Point maPos   = this.donnePosition();
        int   energie = this.donneRessources();

        // Priorité 1 : énergie critique → recharge immédiate
        if (energie <= SEUIL_ENERGIE_CRITIQUE) {
            Action action = routeManager.allerVersOliveraie(maPos, etatDuJeu, this);
            if (action != Action.RIEN) return action;
        }

        // Priorité 2 : énergie basse + oliveraie proche → recharge préventive
        if (energie <= SEUIL_ENERGIE_BAS) {
            Action action = rechargePreventive(maPos, etatDuJeu);
            if (action != Action.RIEN) return action;
        }

        // Priorité 3 : capturer le moulin non possédé le plus proche
        return allerVersProchainMoulin(maPos, etatDuJeu);
    }

    // -------------------------------------------------------------------------
    // Méthodes privées utilitaires
    // -------------------------------------------------------------------------

    /**
     * Si une oliveraie se trouve dans {@link #RAYON_OLIVERAIE_PROCHE} cases,
     * retourne l'action pour s'en approcher ; sinon retourne {@code RIEN}.
     *
     * @param maPos   position actuelle du joueur
     * @param plateau état courant du jeu
     * @return action vers l'oliveraie proche, ou {@code RIEN}
     */
    private Action rechargePreventive(Point maPos, Plateau plateau) {
        Point oliveraieProche = routeManager.trouverOliveraieProche(
                maPos, plateau, RAYON_OLIVERAIE_PROCHE);

        if (oliveraieProche == null) return Action.RIEN;

        return routeManager.cheminVersAction(
                maPos, plateau.donneCheminEntre(maPos, oliveraieProche));
    }

    /**
     * Retourne l'action permettant de s'approcher du moulin non possédé
     * le plus proche (distance euclidienne).
     *
     * @param maPos   position actuelle du joueur
     * @param plateau état courant du jeu
     * @return action vers le moulin cible, ou {@code RIEN} si aucun moulin trouvé
     */
    private Action allerVersProchainMoulin(Point maPos, Plateau plateau) {
        ArrayList<Point> moulins = routeManager.donneMoulins(maPos, plateau);
        if (moulins.isEmpty()) return Action.RIEN;

        Point cible = trouverMoulinNonPossedeLePlusProche(maPos, moulins, plateau);
        if (cible == null) return Action.RIEN;

        return routeManager.cheminVersAction(maPos, plateau.donneCheminEntre(maPos, cible));
    }

    /**
     * Retourne le moulin non possédé le plus proche en distance euclidienne.
     *
     * @param maPos   position actuelle du joueur
     * @param moulins liste de tous les moulins visibles
     * @param plateau état courant du jeu
     * @return position du moulin le plus proche, ou {@code null} si tous sont possédés
     */
    private Point trouverMoulinNonPossedeLePlusProche(Point maPos,
                                                      ArrayList<Point> moulins,
                                                      Plateau plateau) {
        Point  cible       = null;
        double distanceMin = Double.MAX_VALUE;

        for (Point p : moulins) {
            if (routeManager.estAMoi(plateau, p, this)) continue;

            double distance = maPos.distance(p);
            if (distance < distanceMin) {
                distanceMin = distance;
                cible = p;
            }
        }
        return cible;
    }

}
