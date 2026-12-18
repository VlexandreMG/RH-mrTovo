package com.mrtovo.backend.service;

import com.mrtovo.backend.entity.Fournisseur;
import com.mrtovo.backend.entity.Proforma;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ComparaisonProformaTest {

    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 12, 18);

    /** Un pro-forma sans TVA ni frais : son coût par unité est son prix unitaire. */
    private static Proforma proforma(String fournisseur, String prixUnitaire, LocalDate livraison, int delai) {
        Fournisseur f = new Fournisseur();
        f.setNom(fournisseur);
        Proforma p = new Proforma();
        p.setFournisseur(f);
        p.setQuantite(100);
        p.setPrixUnitaire(new BigDecimal(prixUnitaire));
        p.setDateLivraison(livraison);
        p.setDateValidite(AUJOURDHUI.plusDays(30));
        p.setDelaiPaiement(delai);
        return p;
    }

    @Test
    void lePrixLePlusBasPasseAvantTout() {
        // L'exemple de la spécification : B est moins cher mais livre plus tard.
        Proforma a = proforma("A", "10000", AUJOURDHUI.plusDays(3), 60);
        Proforma b = proforma("B", "9500", AUJOURDHUI.plusDays(15), 30);

        assertSame(b, ComparaisonProforma.meilleurProforma(new Proforma[]{a, b}, AUJOURDHUI));
    }

    @Test
    void aPrixEgalLaLivraisonLaPlusProcheDepartage() {
        Proforma a = proforma("A", "9500", AUJOURDHUI.plusDays(10), 60);
        Proforma b = proforma("B", "9500", AUJOURDHUI.plusDays(4), 30);

        assertSame(b, ComparaisonProforma.meilleurProforma(new Proforma[]{a, b}, AUJOURDHUI));
    }

    @Test
    void aPrixEtLivraisonEgauxLeDelaiDePaiementLePlusLongDepartage() {
        Proforma a = proforma("A", "9500", AUJOURDHUI.plusDays(4), 30);
        Proforma b = proforma("B", "9500", AUJOURDHUI.plusDays(4), 60);

        assertSame(b, ComparaisonProforma.meilleurProforma(new Proforma[]{a, b}, AUJOURDHUI));
    }

    @Test
    void desPrixEgauxEcritsDifferemmentSontBienEgaux() {
        Proforma a = proforma("A", "9500.00", AUJOURDHUI.plusDays(10), 30);
        Proforma b = proforma("B", "9500", AUJOURDHUI.plusDays(4), 30);

        assertSame(b, ComparaisonProforma.meilleurProforma(new Proforma[]{a, b}, AUJOURDHUI));
    }

    @Test
    void lesFraisDeTransportComptentDansLePrix() {
        Proforma a = proforma("A", "9500", AUJOURDHUI.plusDays(4), 30);
        a.ajouterFrais("Transport", new BigDecimal("100000"));   // 9 500 + 1 000 par unité
        Proforma b = proforma("B", "10000", AUJOURDHUI.plusDays(4), 30);

        assertSame(b, ComparaisonProforma.meilleurProforma(new Proforma[]{a, b}, AUJOURDHUI));
    }

    @Test
    void laTvaCompteDansLePrix() {
        Proforma a = proforma("A", "9500", AUJOURDHUI.plusDays(4), 30);
        a.setTauxTva(new BigDecimal("20"));                      // 11 400 TTC par unité
        Proforma b = proforma("B", "10000", AUJOURDHUI.plusDays(4), 30);

        assertSame(b, ComparaisonProforma.meilleurProforma(new Proforma[]{a, b}, AUJOURDHUI));
    }

    @Test
    void leCoutEstCompareParUniteQuandLesQuantitesDifferent() {
        Proforma a = proforma("A", "9500", AUJOURDHUI.plusDays(4), 30);
        a.setQuantite(50);                                       // total plus petit, mais moitié moins d'unités
        Proforma b = proforma("B", "9000", AUJOURDHUI.plusDays(4), 30);

        assertSame(b, ComparaisonProforma.meilleurProforma(new Proforma[]{a, b}, AUJOURDHUI));
    }

    @Test
    void unProformaExpireEstEcarteMemeSIlEstLeMoinsCher() {
        Proforma expire = proforma("A", "5000", AUJOURDHUI.plusDays(4), 30);
        expire.setDateValidite(AUJOURDHUI.minusDays(1));
        Proforma b = proforma("B", "9500", AUJOURDHUI.plusDays(4), 30);

        assertSame(b, ComparaisonProforma.meilleurProforma(new Proforma[]{expire, b}, AUJOURDHUI));
    }

    @Test
    void valableJusquAujourdhuiInclus() {
        Proforma a = proforma("A", "9500", AUJOURDHUI.plusDays(4), 30);
        a.setDateValidite(AUJOURDHUI);

        assertSame(a, ComparaisonProforma.meilleurProforma(new Proforma[]{a}, AUJOURDHUI));
    }

    @Test
    void aEgaliteParfaiteLePremierEstGarde() {
        Proforma a = proforma("A", "9500", AUJOURDHUI.plusDays(4), 30);
        Proforma b = proforma("B", "9500", AUJOURDHUI.plusDays(4), 30);

        assertSame(a, ComparaisonProforma.meilleurProforma(new Proforma[]{a, b}, AUJOURDHUI));
    }

    @Test
    void sansProformaValableLaFonctionRenvoieNull() {
        Proforma expire = proforma("A", "9500", AUJOURDHUI.plusDays(4), 30);
        expire.setDateValidite(AUJOURDHUI.minusDays(1));

        assertNull(ComparaisonProforma.meilleurProforma(new Proforma[]{}, AUJOURDHUI));
        assertNull(ComparaisonProforma.meilleurProforma(null, AUJOURDHUI));
        assertNull(ComparaisonProforma.meilleurProforma(new Proforma[]{expire, null}, AUJOURDHUI));
    }
}
