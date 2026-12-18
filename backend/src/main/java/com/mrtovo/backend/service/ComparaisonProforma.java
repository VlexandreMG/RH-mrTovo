package com.mrtovo.backend.service;

import com.mrtovo.backend.entity.Proforma;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Choisit le meilleur pro-forma, par ordre de priorité :
 *   1. le coût le plus bas (par unité, frais et TVA compris) ;
 *   2. en cas d'égalité, la livraison la plus proche ;
 *   3. en cas d'égalité encore, le délai de paiement le plus long.
 * Classe sans base de données : elle se teste seule.
 */
public final class ComparaisonProforma {

    private ComparaisonProforma() {
    }

    /**
     * Le meilleur pro-forma du tableau, ou null s'il n'y en a aucun de valable.
     * Un pro-forma expiré à la date « aujourdhui » est écarté (règle PF-08).
     */
    public static Proforma meilleurProforma(Proforma[] proformas, LocalDate aujourdhui) {
        if (proformas == null) {
            return null;
        }
        Proforma meilleur = null;
        for (Proforma candidat : proformas) {
            if (candidat == null || candidat.getQuantite() <= 0 || candidat.estExpire(aujourdhui)) {
                continue;
            }
            if (meilleur == null || estMeilleur(candidat, meilleur)) {
                meilleur = candidat;
            }
        }
        return meilleur;
    }

    /** Vrai si « a » passe devant « b ». À égalité parfaite, le premier rencontré est gardé. */
    static boolean estMeilleur(Proforma a, Proforma b) {
        // 1. Le coût par unité : le plus bas gagne
        int comparaisonPrix = coutUnitaire(a).compareTo(coutUnitaire(b));
        if (comparaisonPrix != 0) {
            return comparaisonPrix < 0;
        }
        // 2. La date de livraison : la plus proche gagne
        int comparaisonLivraison = a.getDateLivraison().compareTo(b.getDateLivraison());
        if (comparaisonLivraison != 0) {
            return comparaisonLivraison < 0;
        }
        // 3. Le délai de paiement : le plus long gagne
        return a.getDelaiPaiement() > b.getDelaiPaiement();
    }

    /**
     * Ce que coûte réellement une unité : total TTC (marchandise + frais + TVA) ÷ quantité.
     * Ainsi, un fournisseur qui propose moins d'unités ou de gros frais de transport est comparé équitablement.
     */
    static BigDecimal coutUnitaire(Proforma proforma) {
        return proforma.getTotalTtc().divide(BigDecimal.valueOf(proforma.getQuantite()), 2, RoundingMode.HALF_UP);
    }
}
