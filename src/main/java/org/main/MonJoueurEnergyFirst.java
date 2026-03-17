package org.main;

import jeu.Joueur;
import jeu.Plateau;

import java.awt.*;
import java.util.ArrayList;

public class MonJoueurEnergyFirst extends Joueur {

    private static final int SEUIL_ENERGIE_CRITIQUE = 25;

    private static final int SEUIL_ENERGIE_BAS = 45;

    private final Utility routeManager = new Utility();

    public MonJoueurEnergyFirst(String nom) {super(nom);}

    @Override
    public Action faitUneAction(Plateau etatDuJeu){
        try {
            return stratEnergie(etatDuJeu);

        } catch (Exception e) {
            return Action.RIEN; // filet de sécurité anti-plantage
        }
    }

    /*
    Stratégie Energie first
     */

    public Action stratEnergie(Plateau etatDuJeu){

        Point maPos = this.donnePosition();
        int energie = this.donneRessources();

        //Priorité 1 : Energie critique -> on va cherche oliveraie immédiadement
        if(energie <= SEUIL_ENERGIE_CRITIQUE){
            Action a = routeManager.allerVersOliveraie(maPos,etatDuJeu, this);
            if(a != Action.RIEN) return a;
        }

        //Priorité 2 : si énergie basse + oliveraie priche -> recharge préventive :
        if(energie <= SEUIL_ENERGIE_BAS){
            Point oliveraieProche = routeManager.trouverOliverateProche(maPos,etatDuJeu,5);
            if(oliveraieProche != null){
                Action a = routeManager.cheminVersAction(maPos, etatDuJeu.donneCheminEntre(maPos, oliveraieProche));
                if(a != Action.RIEN) return a;
            }
        }

        //Priorité 3 : moulin non possédé le plus proche

        ArrayList<Point> moulins = routeManager.donneMoulins(maPos,etatDuJeu);
        if(moulins.isEmpty()) return Action.RIEN;

        Point cible = null;
        double distanceMin = Double.MAX_VALUE;

        for(Point p : moulins){
            if(!routeManager.estAMoi(etatDuJeu,p,this)){
                double distancePoint = maPos.distance(p);
                if(distancePoint < distanceMin){
                    distanceMin = distancePoint;
                    cible = p;
                }
            }
        }

        if(cible == null) return Action.RIEN;
        return  routeManager.cheminVersAction(maPos,etatDuJeu.donneCheminEntre(maPos,cible));
    }



}
