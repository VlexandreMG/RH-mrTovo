package com.mrtovo.backend.entity;
import jakarta.persistence.*;
@Entity
@Table(name = "bonDeLivraisonDetail", schema = "public")
public class BonDeLivraisonDetail {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne
    @JoinColumn(name = "idBonDeLivraison", referencedColumnName = "id")
    private BonDeLivraison bonDeLivraison;

    @ManyToOne
    @JoinColumn(name = "idProduit", referencedColumnName = "id")
    private Produit produit;

    @Column(name = "quantite")
    private Integer quantite;

    public BonDeLivraisonDetail() {
    }

    public BonDeLivraisonDetail(BonDeLivraison bonDeLivraison, Produit produit, Integer quantite) {
        this.bonDeLivraison = bonDeLivraison;
        this.produit = produit;
        this.quantite = quantite;
    }

    public BonDeLivraisonDetail(Long id, BonDeLivraison bonDeLivraison, Produit produit, Integer quantite) {
        this.id = id;
        this.bonDeLivraison = bonDeLivraison;
        this.produit = produit;
        this.quantite = quantite;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public BonDeLivraison getBonDeLivraison() {
        return bonDeLivraison;
    }

    public void setBonDeLivraison(BonDeLivraison bonDeLivraison) {
        this.bonDeLivraison = bonDeLivraison;
    }

    public Produit getProduit() {
        return produit;
    }

    public void setProduit(Produit produit) {
        this.produit = produit;
    }

    public Integer getQuantite() {
        return quantite;
    }

    public void setQuantite(Integer quantite) {
        this.quantite = quantite;
    }
}