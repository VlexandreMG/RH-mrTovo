package com.mrtovo.backend.service;

import com.mrtovo.backend.dto.FournisseurAchatRequest;
import com.mrtovo.backend.dto.FournisseurDto;
import com.mrtovo.backend.dto.ProduitAchatRequest;
import com.mrtovo.backend.dto.ProduitDto;
import com.mrtovo.backend.entity.Fournisseur;
import com.mrtovo.backend.entity.Produit;
import com.mrtovo.backend.exception.RegleMetierException;
import com.mrtovo.backend.exception.RessourceIntrouvableException;
import com.mrtovo.backend.repository.FournisseurRepository;
import com.mrtovo.backend.repository.ProduitRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Referentiels du module achat : produits et fournisseurs. */
@Service
@Transactional
public class AchatReferentielService {

    private final ProduitRepository produitRepository;
    private final FournisseurRepository fournisseurRepository;

    public AchatReferentielService(ProduitRepository produitRepository, FournisseurRepository fournisseurRepository) {
        this.produitRepository = produitRepository;
        this.fournisseurRepository = fournisseurRepository;
    }

    @Transactional(readOnly = true)
    public List<ProduitDto> produits() {
        return produitRepository.findAll().stream()
                .sorted((a, b) -> a.getNom().compareToIgnoreCase(b.getNom()))
                .map(p -> new ProduitDto(p.getId(), p.getNom()))
                .toList();
    }

    public ProduitDto creerProduit(ProduitAchatRequest request) {
        String nom = request == null || request.nom() == null ? "" : request.nom().trim();
        if (nom.isEmpty()) {
            throw new RegleMetierException("Le nom du produit est obligatoire.");
        }
        if (produitRepository.existsByNomIgnoreCase(nom)) {
            throw new RegleMetierException("Le produit « " + nom + " » existe déjà.");
        }
        Produit produit = new Produit(nom);
        produit = produitRepository.save(produit);
        return new ProduitDto(produit.getId(), produit.getNom());
    }

    @Transactional(readOnly = true)
    public List<FournisseurDto> fournisseurs() {
        return fournisseurRepository.findAll().stream()
                .sorted((a, b) -> (a.getNom() + " " + a.getPrenom()).compareToIgnoreCase(b.getNom() + " " + b.getPrenom()))
                .map(f -> new FournisseurDto(f.getId(), f.getNom(), f.getPrenom(), f.getNumero()))
                .toList();
    }

    public FournisseurDto creerFournisseur(FournisseurAchatRequest request) {
        if (request == null) {
            throw new RegleMetierException("Le fournisseur est obligatoire.");
        }
        String nom = valeur(request.nom(), "Le nom du fournisseur est obligatoire.");
        String prenom = valeur(request.prenom(), "Le prénom du fournisseur est obligatoire.");
        String numero = valeur(request.numero(), "Le numéro du fournisseur est obligatoire.");
        Fournisseur fournisseur = new Fournisseur(nom, prenom, numero);
        fournisseur = fournisseurRepository.save(fournisseur);
        return new FournisseurDto(fournisseur.getId(), fournisseur.getNom(), fournisseur.getPrenom(),
                fournisseur.getNumero());
    }

    @Transactional(readOnly = true)
    public Produit produit(Long id) {
        return produitRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Produit #" + id + " introuvable."));
    }

    @Transactional(readOnly = true)
    public Fournisseur fournisseur(Long id) {
        return fournisseurRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Fournisseur #" + id + " introuvable."));
    }

    private String valeur(String valeur, String message) {
        String propre = valeur == null ? "" : valeur.trim();
        if (propre.isEmpty()) {
            throw new RegleMetierException(message);
        }
        return propre;
    }
}
