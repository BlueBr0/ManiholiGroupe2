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
import org.main.MonJoueurEnergyFirst;


public class TestEnergyStrategy {

    private Plateau plateauMock;
    private MonJoueurEnergyFirst joueurEnergyFirst;
    private java.lang.reflect.Field fieldRang;
    private java.lang.reflect.Field fieldEnergy;

    @BeforeEach
    void setUp() throws Exception {
        plateauMock = mock(Plateau.class);

        when(plateauMock.donneNombreCoupsTotal()).thenReturn(400);

        joueurEnergyFirst = new MonJoueurEnergyFirst("TEST");

        fieldRang = jeu.Joueur.class.getDeclaredField("rang");
        fieldRang.setAccessible(true);
        //fieldRang.set(joueurEnergyFirst,0);

        fieldEnergy = jeu.Joueur.class.getDeclaredField("ressources");
        fieldEnergy.setAccessible(true);
        //fieldEnergy.set(joueurEnergyFirst,0);

        MaitreDuJeu m = new MaitreDuJeu(plateauMock);
        m.metJoueurEnPosition(0,joueurEnergyFirst);
    }


    @Test
    void testEnergieCritique() throws Exception {

        //Test : Energie à 1à (< 25), et Oliveraie en (0,1)

        fieldEnergy.set(joueurEnergyFirst,10);
        Point maPos = joueurEnergyFirst.donnePosition();
        Point oliveraie = new Point(maPos.x, maPos.y+1);

        //Simulation du scan :
        HashMap<Integer, ArrayList<Point>> scan = new HashMap<>();
        scan.put(1, new ArrayList<>(Arrays.asList(oliveraie)));
        when(plateauMock.cherche(any(),anyInt(),eq(1))).thenReturn(scan);

        //Création du "chemin" à parcourir.
        ArrayList<Noeud> chemin = new ArrayList<>();
        chemin.add(new Noeud(maPos.x, maPos.y));
        chemin.add(new Noeud(oliveraie.x, oliveraie.y));
        when(plateauMock.donneCheminEntre(any(),eq(oliveraie))).thenReturn(chemin);

        //Action attendue : BAS:
        Action action = joueurEnergyFirst.faitUneAction(plateauMock);
        assertEquals(Action.BAS,action,"Le joueur doit foncer à l'oliveraie");

    }

    @Test
    void testRechargePreventive() throws Exception {

        //Test : Energie à 40 (< 45). Olivberaie très proche (distance < 5)

        fieldEnergy.set(joueurEnergyFirst, 40);
        Point maPos = joueurEnergyFirst.donnePosition();
        Point oliveraieProche = new Point(maPos.x +1, maPos.y);

        HashMap<Integer, ArrayList<Point>> scan = new HashMap<>();
        scan.put(1, new ArrayList<>(Arrays.asList(oliveraieProche)));
        when(plateauMock.cherche(any(), anyInt(), eq(1))).thenReturn(scan);

        ArrayList<Noeud> chemin = new ArrayList<>();
        chemin.add(new Noeud(maPos.x, maPos.y));
        chemin.add(new Noeud(oliveraieProche.x, oliveraieProche.y));
        when(plateauMock.donneCheminEntre(any(), eq(oliveraieProche))).thenReturn(chemin);

        //Actio attendue : DROITE
        Action action = joueurEnergyFirst.faitUneAction(plateauMock);
        assertEquals(Action.DROITE, action, "Le joueur doit recharger si l'oliverai est proche (action préventive)");
    }

    @Test
    void testModeNormalDirectionMoulin() throws Exception{

        //Test : le joueur à assez d'énergie (100), il va se diriger vers le mounlin.
        fieldEnergy.set(joueurEnergyFirst, 100);
        Point maPos = joueurEnergyFirst.donnePosition();
        Point moulin = new Point(maPos.x, maPos.y - 1);

        HashMap<Integer, ArrayList<Point>> scan = new HashMap<>();
        scan.put(2, new ArrayList<>(Arrays.asList(moulin)));
        when(plateauMock.cherche(any(), anyInt(), eq(2))).thenReturn(scan);

        //Contenu de la cellule -> (moulin neutre = 2)
        when(plateauMock.donneContenuCellule(moulin.x, moulin.y)).thenReturn(2);

        ArrayList<Noeud> chemin = new ArrayList<>();
        chemin.add(new Noeud(maPos.x, maPos.y));
        chemin.add(new Noeud(moulin.x, moulin.y));
        when(plateauMock.donneCheminEntre(any(), eq(moulin))).thenReturn(chemin);

        // Action attendue : HAUT
        Action action = joueurEnergyFirst.faitUneAction(plateauMock);
        assertEquals(Action.HAUT, action, "Le joueur doit chercher un moulin quand il a assez d'énergie");
    }


}
