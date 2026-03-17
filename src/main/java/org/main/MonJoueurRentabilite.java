package org.main;

import jeu.Joueur;
import jeu.Plateau;
import jeu.aetoile.Noeud;

import java.awt.*;
import java.util.ArrayList;

public class MonJoueurRentabilite extends Joueur {

    private static final int COUT_MOULIN = 20;

    private final Utility routeManager = new Utility();

    public MonJoueurRentabilite(String nom){
        super(nom);
    }

    @Override
    public Action faitUneAction(Plateau etatDuJeu){
        try {
            return stratRentabilite(etatDuJeu);

        } catch (Exception e) {
            return Action.RIEN; // filet de sécurité anti-plantage
        }
    }

    /*
    Formule :
        distanceChemin    = longueur du chemin A* (nombre de pas)
        bouteillesGagnées = max(0, toursRestants - distanceChemin)
        score             = bouteillesGagnées / (distanceChemin + 1)
     */
    public Action stratRentabilite(Plateau etatDuJeu){

        Point maPos = this.donnePosition();
        int toursRestants = etatDuJeu.donneNombreDeTours() - etatDuJeu.donneTourCourant();

        //Si energie insuffisant => oliveraie d'abrod
        if(this.donneRessources() < COUT_MOULIN){
            Action a = routeManager.allerVersOliveraie(maPos,etatDuJeu,this);
            if (a != Action.RIEN) return a;
        }

        ArrayList<Point> moulins = routeManager.donneMoulins(maPos,etatDuJeu);
        if(moulins.isEmpty()) return Action.RIEN;

        Point  cible         = null;
        double meilleurScore = Double.NEGATIVE_INFINITY;

        for(Point p : moulins){
            if(routeManager.estAMoi(etatDuJeu, p, this)) continue;

            ArrayList<Noeud> chemin = etatDuJeu.donneCheminEntre(maPos,p);
            if(chemin == null || chemin.isEmpty()) continue;

            int distanceChemin = chemin.size();
            int bouteillesGagnees = Math.max(0, toursRestants - distanceChemin);
            double score = (double) bouteillesGagnees / (distanceChemin +1);

            if(score > meilleurScore){
                meilleurScore = score;
                cible = p;
            }
        }

        if (cible == null) return Action.RIEN;
        return routeManager.cheminVersAction(maPos, etatDuJeu.donneCheminEntre(maPos, cible));
    }
}
