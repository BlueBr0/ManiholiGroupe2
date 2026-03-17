import jeu.Plateau;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.awt.Point;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import jeu.MaitreDuJeu;
import jeu.Joueur.Action;
import jeu.aetoile.Noeud;
import org.main.MonJoueurRentabilite;

public class TestRentabilityStrategy {

    private Plateau plateauMock;
    private MonJoueurRentabilite joueurRentabilite;
    private java.lang.reflect.Field fieldRang;

    @BeforeEach
    void setUp() throws Exception{
        plateauMock = mock(Plateau.class);

        when(plateauMock.donneNombreCoupsTotal()).thenReturn(400);

        joueurRentabilite = new MonJoueurRentabilite("TEST");

        //Modification pour le range (afin que Utility.estAMoi)
        fieldRang = jeu.Joueur.class.getDeclaredField("rang");
        fieldRang.setAccessible(true);
        fieldRang.set(joueurRentabilite, 0);

        MaitreDuJeu m = new MaitreDuJeu(plateauMock);
        m.metJoueurEnPosition(0, joueurRentabilite);
    }

    @Test
    void testRentabiliteChoisitMeilleurRapport() throws Exception {

        /*
        Deux moulins siont visibles
        Moulin A : Très proche (dist = 2), mais on est en début de partie
        Moulin B : Un peu plus loin (dist = 5).
        Le calcul de rentabilité doit choisir le plus optimal selon les tours restants
         */


        when(plateauMock.donneNombreDeTours()).thenReturn(100);
        when(plateauMock.donneTourCourant()).thenReturn(10);

        Point maPos = joueurRentabilite.donnePosition();
        Point cibleA = new Point(maPos.x + 2, maPos.y); // A droite
        Point cibleB = new Point(maPos.x,maPos.y + 5); //En bas

        HashMap<Integer, ArrayList<Point>> scan = new HashMap<>();
        scan.put(2, new ArrayList<>(Arrays.asList(cibleA, cibleB)));
        when(plateauMock.cherche(any(), anyInt(), eq(2))).thenReturn(scan);

        //Similation des chemins
        //Chemin A
        ArrayList<Noeud> cheminA = new ArrayList<>();
        cheminA.add(new Noeud(maPos.x, maPos.y));
        cheminA.add(new Noeud(maPos.x + 1, maPos.y));
        cheminA.add(new Noeud(cibleA.x, cibleA.y));
        when(plateauMock.donneCheminEntre(any(), eq(cibleA))).thenReturn(cheminA);

        //Chemin B
        ArrayList<Noeud> cheminB = new ArrayList<>();
        cheminB.add(new Noeud(maPos.x, maPos.y));
        for(int i=1; i<=5; i++) cheminB.add(new Noeud(maPos.x, maPos.y + i));
        when(plateauMock.donneCheminEntre(any(), eq(cibleB))).thenReturn(cheminB);

        //On s'assure que les cellules ne sont pas déja possédées
        when(plateauMock.donneContenuCellule(anyInt(),anyInt())).thenReturn(2);

        //Exécution
        Action action = joueurRentabilite.faitUneAction(plateauMock);

        //Avec 90 tours restants, le score de A (distance 2) sera bien supérieur à B.
        // Score A = (90-2) / (2+1) = 29.3
        // Score B = (90-5) / (5+1) = 14.1
        assertEquals(Action.DROITE, action, "Le joueur doit choisir le moulin le plus rentable (A)");

    }

    @Test
    void testRentabiliteFinDePartie(){
        //Il reste que 2 tours. Un moulin est à 5 cases.
        //Le calcul de rentabilité (tourRestants - distanceà sera négatif.
        //La maéthode calculerScore utilise Math.max(0,...), le score sera de 0

        when(plateauMock.donneNombreDeTours()).thenReturn(100);
        when(plateauMock.donneTourCourant()).thenReturn(98); // 2 tours restants

        Point maPos = joueurRentabilite.donnePosition();
        Point cibleLoin = new Point(maPos.x + 5, maPos.y);

        HashMap<Integer, ArrayList<Point>> scan = new HashMap<>();
        scan.put(2, new ArrayList<>(Arrays.asList(cibleLoin)));
        when(plateauMock.cherche(any(), anyInt(), eq(2))).thenReturn(scan);

        ArrayList<Noeud> chemin = new ArrayList<>();
        chemin.add(new Noeud(maPos.x, maPos.y));
        chemin.add(new Noeud(maPos.x + 1, maPos.y));
        when(plateauMock.donneCheminEntre(any(), eq(cibleLoin))).thenReturn(chemin);

        Action action = joueurRentabilite.faitUneAction(plateauMock);

        // Même si le score est faible (0), s'il n'y a qu'une cible, il doit quand même renvoyer l'action.
        assertNotNull(action);
        assertEquals(Action.DROITE, action);
    }



}
