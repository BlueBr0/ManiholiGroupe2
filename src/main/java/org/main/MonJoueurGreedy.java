package org.main;

import jeu.Joueur;
import jeu.Plateau;
import jeu.aetoile.Noeud;

import java.awt.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;

import static jeu.Plateau.*;

/**
 * Le joueur de l'Ã©quipe ???.
 *
 * Un joueur dont la stratÃ©gie de jeu est dÃ©finie par
 * {@link #faitUneAction(Plateau) }, Ã  tester dans le {@link Lanceur} du jeu.
 *
 * @author ???
 */
public class MonJoueurGreedy extends Joueur {

    /** Coût en énergie nécessaire pour capturer un moulin. */
    private static final int COUT_MOULIN = 20;

    private final Utility routeManager = new Utility();

    public MonJoueurGreedy(String sonNom) {
        super(sonNom);
    }

    // -------------------------------------------------------------------------
    // Point d'entrée
    // -------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     *
     * <p>Délègue à {@link #stratGreedy(Plateau)}. Retourne {@code RIEN}
     * en cas d'exception pour ne jamais planter le jeu.</p>
     */
    @Override
    public Action faitUneAction(Plateau etatDuJeu) {
        try {
            return stratGreedy(etatDuJeu);
        } catch (Exception e) {
            return Action.RIEN;
        }
    }

    // -------------------------------------------------------------------------
    // Stratégie
    // -------------------------------------------------------------------------

    /**
     * Stratégie gloutonne : capture le moulin non possédé le plus proche (A*).
     *
     * <ol>
     *   <li>Si l'énergie est inférieure à {@link #COUT_MOULIN}, se rend à
     *       l'oliveraie la plus proche.</li>
     *   <li>Sinon, calcule pour chaque moulin non possédé la longueur du
     *       chemin A* et se dirige vers le plus court.</li>
     * </ol>
     *
     * @param etatDuJeu état courant du plateau
     * @return l'action à effectuer ce tour
     */
    public Action stratGreedy(Plateau etatDuJeu) {
        Point maPos = this.donnePosition();

        if (energieInsuffisante()) {
            Action action = routeManager.allerVersOliveraie(maPos, etatDuJeu, this);
            if (action != Action.RIEN) return action;
        }

        ArrayList<Point> moulins = routeManager.donneMoulins(maPos, etatDuJeu);
        if (moulins.isEmpty()) return Action.RIEN;

        Point cible = trouverMoulinNonPossedeLePlusCourt(maPos, moulins, etatDuJeu);
        if (cible == null) return Action.RIEN;

        return routeManager.cheminVersAction(maPos, etatDuJeu.donneCheminEntre(maPos, cible));
    }

    // -------------------------------------------------------------------------
    // Méthodes privées utilitaires
    // -------------------------------------------------------------------------

    /**
     * Retourne {@code true} si l'énergie courante est inférieure au coût d'un moulin.
     */
    private boolean energieInsuffisante() {
        return this.donneRessources() < COUT_MOULIN;
    }

    /**
     * Parmi la liste des moulins, retourne le moulin non possédé par ce joueur
     * dont le chemin A* depuis {@code maPos} est le plus court.
     *
     * @param maPos   position actuelle du joueur
     * @param moulins liste de tous les moulins visibles
     * @param plateau état courant du jeu
     * @return position du moulin cible, ou {@code null} si tous sont possédés
     *         ou inaccessibles
     */
    private Point trouverMoulinNonPossedeLePlusCourt(Point maPos,
                                                     ArrayList<Point> moulins,
                                                     Plateau plateau) {
        int masqueCible = getMasqueProduction();
        Point cible = null;
        int longueurMin = Integer.MAX_VALUE;

        for (Point p : moulins) {
            int contenu = plateau.donneContenuCellule(p.x, p.y);
            boolean dejaPossede = (contenu & masqueCible) != 0;
            if (dejaPossede) continue;

            ArrayList<Noeud> chemin = plateau.donneCheminEntre(maPos, p);
            if (chemin != null && chemin.size() < longueurMin) {
                longueurMin = chemin.size();
                cible = p;
            }
        }
        return cible;
    }

    /**
     * Retourne le masque binaire correspondant aux moulins déjà possédés
     * par ce joueur.
     */
    private int getMasqueProduction() {
        int[] masquesParRang = {
                ENDROIT_PRODUCTION_J1,
                ENDROIT_PRODUCTION_J2,
                ENDROIT_PRODUCTION_J3,
                ENDROIT_PRODUCTION_J4
        };
        return masquesParRang[this.donneRang()];
    }
}