package com.mrtovo.backend.config;

import com.mrtovo.backend.entity.Fournisseur;
import com.mrtovo.backend.entity.Produit;
import com.mrtovo.backend.entity.Stock;
import com.mrtovo.backend.repository.FournisseurRepository;
import com.mrtovo.backend.repository.ProduitRepository;
import com.mrtovo.backend.repository.StockRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Referentiels de demonstration du module achat, inseres uniquement si les tables sont vides. */
@Configuration
public class AchatDataInitializer {

    @Bean
    @Transactional
    CommandLineRunner initAchatData(ProduitRepository produitRepository,
                                    FournisseurRepository fournisseurRepository,
                                    StockRepository stockRepository) {
        return args -> {
            if (produitRepository.count() == 0) {
                for (String nom : List.of("Ramette A4 80 g", "Cartouche d'encre noire",
                        "Ordinateur portable 14 pouces", "Chaise de bureau ergonomique")) {
                    produitRepository.save(new Produit(nom));
                }
            }
            if (fournisseurRepository.count() == 0) {
                fournisseurRepository.save(new Fournisseur("Rakoto", "Jean", "0340000101"));
                fournisseurRepository.save(new Fournisseur("Rabe", "Marie", "0340000102"));
                fournisseurRepository.save(new Fournisseur("Andria", "Luc", "0340000103"));
            }
            for (Produit produit : produitRepository.findAll()) {
                if (stockRepository.findStockByProduitId(produit.getId()).isEmpty()) {
                    stockRepository.save(new Stock(produit, 0));
                }
            }
        };
    }
}
