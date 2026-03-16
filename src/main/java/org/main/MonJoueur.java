package org.main;

import jeu.Joueur;
import jeu.Plateau;

public class MonJoueur extends Joueur {
/**/
    public MonJoueur(String sonNom) {
        super(sonNom);
    }

    @Override
    public Action faitUneAction(Plateau etatDuJeu) {
        return super.faitUneAction(etatDuJeu);
    }
}