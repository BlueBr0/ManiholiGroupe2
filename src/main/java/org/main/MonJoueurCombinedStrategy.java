package org.main;

import jeu.Joueur;
import jeu.Plateau;
import jeu.aetoile.Noeud;

import java.awt.*;
import java.util.ArrayList;

import static jeu.Plateau.*;
import static jeu.Plateau.ENDROIT_PRODUCTION_J4;

public class MonJoueurCombinedStrategy extends Joueur {

    private static final int SEUIL_ENERGIE_CRITIQUE = 25;

    private static final int SEUIL_FIN_PARTIE = 50;

    private static final int COUT_MOULIN = 20;

    private static final int SEUIL_ENERGIE_BAS = 45;

    private final Utility routeManager = new Utility();

    public MonJoueurCombinedStrategy(String nom){
        super(nom);
    }

    @Override
    public Action faitUneAction(Plateau etatDuJeu){
        try {
            return stratCombined(etatDuJeu);

        } catch (Exception e) {
            return Action.RIEN; // filet de sécurité anti-plantage
        }
    }

    public Action stratCombined(Plateau etatDuJeu){

        Point maPos = this.donnePosition();
        int energie = this.donneRessources();
        int toursRestants = etatDuJeu.donneNombreDeTours() - etatDuJeu.donneTourCourant();

        //1 : si energie Faible => oliveraie
        if(energie <= SEUIL_ENERGIE_CRITIQUE){
            Action a = routeManager.allerVersOliveraie(maPos, etatDuJeu,this);
            if (a != Action.RIEN) return a;
        }

        //2 : fin de ârtie => méthode greedy :
        if(toursRestants <= SEUIL_FIN_PARTIE){
            MonJoueurGreedy greedy = new MonJoueurGreedy("Greedy");
            return stratGreedy(etatDuJeu);
        }

        //3
        //Recharge préventive si energie basse
        //si oliv proche et aucun moulin immédiatement accessible
        if(energie <= SEUIL_ENERGIE_BAS){
            Point oliveraieProche = routeManager.trouverOliverateProche(maPos,etatDuJeu,6);
            if(oliveraieProche != null){
                boolean moulinProche = false;
                for(Point p : routeManager.donneMoulins(maPos,etatDuJeu)){
                    if(routeManager.estAMoi(etatDuJeu,p,this) && maPos.distance(p) <= 8){
                        moulinProche = true;
                        break;
                    }
                }
                if(!moulinProche){
                    Action a = routeManager.cheminVersAction(maPos, etatDuJeu.donneCheminEntre(maPos, oliveraieProche));
                    if (a != Action.RIEN) return a;
                }
            }
        }

        //4 : Phase normale => moulin le plus rentable
        ArrayList<Point> moulins = routeManager.donneMoulins(maPos, etatDuJeu);
        if (moulins.isEmpty()) return Action.RIEN;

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

    public Action stratGreedy(Plateau etatDuJeu){

        int[] MASQUES_PRODUCTION = {
                ENDROIT_PRODUCTION_J1,
                ENDROIT_PRODUCTION_J2,
                ENDROIT_PRODUCTION_J3,
                ENDROIT_PRODUCTION_J4
        };

        Point maPos = this.donnePosition();
        int rang = this.donneRang();

        int masqueCible = MASQUES_PRODUCTION[rang];

        String codeMoulin = "P" + (rang + 1);
        //EX : "P1" pour joueur de rang 0;
        //System.out.println(codeMoulin);


        //EXTRACTION JOUEURS OBSTACLES
        ArrayList<Joueur> autresJoueurs = routeManager.donneAutresJoueurs(etatDuJeu, this);

        ArrayList<Noeud> joueursObstacles = new ArrayList<>();

        for(Joueur j : autresJoueurs){
            joueursObstacles.add(new Noeud(j.donnePosition().x,j.donnePosition().y));
        }

        //Si énergie insuffisante pour prendre un moulin, aller recharger
        if(this.donneRessources() < COUT_MOULIN){
            Action action = routeManager.allerVersOliveraie(maPos, etatDuJeu, this);
            if(action != Action.RIEN) return action;
        }

        ArrayList<Point> moulins = routeManager.donneMoulins(maPos,etatDuJeu);
        if(moulins.isEmpty()) return Action.RIEN;

        //Choisir le moulin non possédé avec le chemin A* le + court
        Point cible = null;
        int longueurMin = Integer.MAX_VALUE;

        for(Point p : moulins){
            int contenuCellule = etatDuJeu.donneContenuCellule(p.x,p.y);
            //System.out.println(contenuCellule);
            if(((contenuCellule & masqueCible) == 0)){
                ArrayList<Noeud> chemin = etatDuJeu.donneCheminEntre(maPos,p);
                if(chemin != null && chemin.size() < longueurMin){
                    longueurMin = chemin.size();
                    cible = p;
                }
            }
        }

        if(cible == null) return  Action.RIEN;
        return routeManager.cheminVersAction(maPos,etatDuJeu.donneCheminEntre(maPos,cible));

    }

}
