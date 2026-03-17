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

    private static final int COUT_MOULIN = 20;

    private static final int RAYON_MAX = 45;

    public MonJoueurGreedy(String sonNom) {
        super(sonNom);
    }

    @Override
    public Action faitUneAction(Plateau etatDuJeu) {
        try {
            return stratGreedy(etatDuJeu);
        }
        catch (Exception e){
            return Action.RIEN;
        }

    }

    /*
        Stratégie 1 : Greedy

        Il consiste à foncer sur le moulin le plus proche, qui n'est pas au joueur.

        A chaque tour, on cherche le moulin le plus proche.

     */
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
        ArrayList<Joueur> autresJoueurs = donneAutresJoueurs(etatDuJeu);

        ArrayList<Noeud> joueursObstacles = new ArrayList<>();

        for(Joueur j : autresJoueurs){
            joueursObstacles.add(new Noeud(j.donnePosition().x,j.donnePosition().y));
        }

        //Si énergie insuffisante pour prendre un moulin, aller recharger
        if(this.donneRessources() < COUT_MOULIN){
            Action action = allerVersOliveraie(maPos, etatDuJeu);
            if(action != Action.RIEN) return action;
        }

        ArrayList<Point> moulins = donneMoulins(maPos,etatDuJeu);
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
        return cheminVersAction(maPos,etatDuJeu.donneCheminEntre(maPos,cible));

    }

    public Action allerVersOliveraie(Point pos, Plateau etatDuJeu){

        ArrayList<Joueur> autresJoueurs = donneAutresJoueurs(etatDuJeu);

        ArrayList<Noeud> joueursObstacles = new ArrayList<>();

        for(Joueur j : autresJoueurs){
            joueursObstacles.add(new Noeud(j.donnePosition().x,j.donnePosition().y));
        }



        ArrayList<Point> oliveraies = donneOliveraies(pos,etatDuJeu);

        if(oliveraies.isEmpty()) return Action.RIEN;

        Point cible = null;
        int longueurMin = Integer.MAX_VALUE;

        for(Point p : oliveraies){
            ArrayList<Noeud> chemin = etatDuJeu.donneCheminEntre(pos,p);

            if(chemin != null && chemin.size() < longueurMin){
                longueurMin = chemin.size();
                cible = p;
            }

        }

        if(cible == null) return Action.RIEN;

        return cheminVersAction(pos, etatDuJeu.donneCheminEntre(pos,cible));

    }

    public Action cheminVersAction(Point pos, ArrayList<Noeud> chemin){

        if(chemin == null || chemin.isEmpty()) return Action.RIEN;

        Noeud prochain = null;
        for(Noeud n : chemin){
            if(n.getX() != pos.x || n.getY() != pos.y){
                prochain = n;
                break;
            }
        }

        if(prochain == null) return Action.RIEN;

        int dx = prochain.getX() - pos.x;
        int dy = prochain.getY() - pos.y;

        if(dx < 0) return Action.GAUCHE;
        if(dx > 0) return Action.DROITE;
        if(dy < 0) return Action.HAUT;
        if(dy > 0) return Action.BAS;

        return Action.RIEN;
    }


    /*
        Retourne la liste de toutes les oliveraies visivles depuis {@code maPos}
     */
    public ArrayList<Point> donneOliveraies(Point pos, Plateau etatDuJeu){

        HashMap<Integer,ArrayList<Point>> scan = etatDuJeu.cherche(pos,RAYON_MAX,Plateau.CHERCHE_RESSOURCE);

        ArrayList<Point> oliveraies = scan.get(Plateau.CHERCHE_RESSOURCE);

        return (oliveraies != null) ? oliveraies : new ArrayList<>();

    }

    private ArrayList<Point> donneMoulins(Point maPos, Plateau etatDuJeu) {
        HashMap<Integer, ArrayList<Point>> scan =
                etatDuJeu.cherche(maPos, RAYON_MAX, Plateau.CHERCHE_PRODUCTION);
        ArrayList<Point> moulins = scan.get(Plateau.CHERCHE_PRODUCTION);
        return (moulins != null) ? moulins : new ArrayList<>();
    }

































    //OLD CODE :

    public Action CheminToAction(Point maPos, ArrayList<Noeud> chemin){

        if(chemin == null || chemin.isEmpty()){
            return Action.RIEN;
        }

        Noeud prochainPoint = chemin.get(0);

        if(prochainPoint.getX() == maPos.x && prochainPoint.getY() == maPos.y && chemin.size() > 1){
            prochainPoint = chemin.get(1);
        }

        if (prochainPoint.getX() < maPos.getX()) return Action.GAUCHE;
        if (prochainPoint.getX() > maPos.getX()) return Action.DROITE;
        if (prochainPoint.getY() < maPos.getY()) return Action.HAUT;
        if (prochainPoint.getY() > maPos.getY()) return Action.BAS;

        return Action.RIEN;

    }

    public Point trouverMoulinLePlusProche(Point maPos, ArrayList<Point> moulins){
        Point plusProche = null;

        double distanceMin = Double.MAX_VALUE;

        for (Point p : moulins) {
            double dist = maPos.distance(p);
            if (dist < distanceMin) {
                distanceMin = dist;
                plusProche = p;
            }
        }
        return plusProche;
    }

    public Action stratGreedyOLD(Plateau etatDuJeu){
        Point maPos = this.donnePosition();

        int rang = this.donneRang();
        String codeMoulin = "P" + (rang + 1);

        //On cherche les moulins (PRODUCTION) dans un rayon de 30 mètres (taille max de la carte)
        HashMap<Integer,ArrayList<Point>> scan = etatDuJeu.cherche(maPos, 30,Plateau.CHERCHE_PRODUCTION);

        ArrayList<Point> moulins = scan.get(Plateau.CHERCHE_PRODUCTION);

        if(moulins == null || moulins.isEmpty()) return Action.RIEN;

        Point cible = null;
        double distMin = Double.MAX_VALUE;

        for (Point p : moulins) {
            String contenu = String.valueOf(etatDuJeu.donneContenuCellule(p.x,p.y));

          //on'y va que si ce n'est pas déjà à nous
            if (!contenu.equals(codeMoulin)) {
                double d = maPos.distance(p);
                if (d < distMin) {
                    distMin = d;
                    cible = p;
                }
            }
        }

        //ArrayList<jeu.aetoile.Noeud> chemin = etatDuJeu.donneCheminEntre(maPos,cible);

        if(cible == null) return Action.RIEN;

        return CheminToAction(maPos,etatDuJeu.donneCheminEntre(maPos,cible));
    }

    public ArrayList<Joueur> donneAutresJoueurs(Plateau etatDuJeu){
        //Récupérer les joueurs :
        Joueur[] joueursList = etatDuJeu.donneJoueurs();
        ArrayList<Joueur> joueursArrayList = new ArrayList<>();

        joueursArrayList.addAll(Arrays.asList(joueursList));

        System.out.println("#######JOUEURS#######");
        joueursArrayList.removeIf(joueur -> joueur.donneNom().equals(this.donneNom()));
        for(Joueur j : joueursArrayList){
            System.out.println(j.donneNom());
        }
        System.out.println("#####################");

        return joueursArrayList;
    }





}