package org.main;

import jeu.Joueur;
import jeu.Plateau;
import jeu.aetoile.Noeud;

import java.awt.*;
import java.util.ArrayList;

/**
 * Stratégie basée sur à quel point il est rentable de se rendre vers un moulin en particulier
 **/
public class MonJoueurRentabilite extends Joueur {

    /** Coût en énergie nécessaire pour capturer un moulin. */
    private static final int COUT_MOULIN = 20;

    private final Utility routeManager = new Utility();

    public MonJoueurRentabilite(String nom) {
        super(nom);
    }

    // -------------------------------------------------------------------------
    // Point d'entrée
    // -------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     *
     * <p>Délègue à {@link #stratRentabilite(Plateau)}. Retourne {@code RIEN}
     * en cas d'exception pour ne jamais planter le jeu.</p>
     */
    @Override
    public Action faitUneAction(Plateau etatDuJeu) {
        try {
            return stratRentabilite(etatDuJeu);
        } catch (Exception e) {
            return Action.RIEN;
        }
    }

    // -------------------------------------------------------------------------
    // Stratégie
    // -------------------------------------------------------------------------

    /**
     * Stratégie de rentabilité : se dirige vers le moulin dont le rapport
     * gains/distance est le plus élevé.
     *
     * <ol>
     *   <li>Si l'énergie est inférieure à {@link #COUT_MOULIN}, se rend à
     *       l'oliveraie la plus proche.</li>
     *   <li>Sinon, évalue chaque moulin non possédé avec la formule de
     *       rentabilité et se dirige vers le meilleur.</li>
     * </ol>
     *
     * @param etatDuJeu état courant du plateau
     * @return l'action à effectuer ce tour
     */
    public Action stratRentabilite(Plateau etatDuJeu) {
        Point maPos = this.donnePosition();
        int toursRestants = etatDuJeu.donneNombreDeTours() - etatDuJeu.donneTourCourant();

        if (this.donneRessources() < COUT_MOULIN) {
            Action action = routeManager.allerVersOliveraie(maPos, etatDuJeu, this);
            if (action != Action.RIEN) return action;
        }

        ArrayList<Point> moulins = routeManager.donneMoulins(maPos, etatDuJeu);
        if (moulins.isEmpty()) return Action.RIEN;

        Point cible = trouverMoulinLePlusRentable(maPos, moulins, toursRestants, etatDuJeu);
        if (cible == null) return Action.RIEN;

        return routeManager.cheminVersAction(maPos, etatDuJeu.donneCheminEntre(maPos, cible));
    }

    // -------------------------------------------------------------------------
    // Méthodes privées utilitaires
    // -------------------------------------------------------------------------

    /**
     * Retourne le moulin non possédé dont le score de rentabilité est le plus élevé.
     *
     * <p>Formule : {@code score = bouteillesGagnées / (distanceChemin + 1)}
     * où {@code bouteillesGagnées = max(0, toursRestants - distanceChemin)}.</p>
     *
     * @param maPos         position actuelle du joueur
     * @param moulins       liste de tous les moulins visibles
     * @param toursRestants nombre de tours restants dans la partie
     * @param plateau       état courant du jeu
     * @return position du moulin le plus rentable, ou {@code null} si aucun
     *         moulin éligible n'est trouvé
     */
    private Point trouverMoulinLePlusRentable(Point maPos,
                                              ArrayList<Point> moulins,
                                              int toursRestants,
                                              Plateau plateau) {
        Point cible = null;
        double meilleurScore = Double.NEGATIVE_INFINITY;

        for (Point p : moulins) {
            if (routeManager.estAMoi(plateau, p, this)) continue;

            ArrayList<Noeud> chemin = plateau.donneCheminEntre(maPos, p);
            if (chemin == null || chemin.isEmpty()) continue;

            double score = calculerScore(chemin.size(), toursRestants);
            if (score > meilleurScore) {
                meilleurScore = score;
                cible = p;
            }
        }
        return cible;
    }

    /**
     * Calcule le score de rentabilité d'un moulin.
     *
     * @param distanceChemin nombre de pas pour atteindre le moulin
     * @param toursRestants  nombre de tours restants dans la partie
     * @return score de rentabilité (plus il est élevé, plus le moulin vaut le détour)
     */
    private double calculerScore(int distanceChemin, int toursRestants) {
        int bouteillesGagnees = Math.max(0, toursRestants - distanceChemin);
        return (double) bouteillesGagnees / (distanceChemin + 1);
    }


}
