package com.mrtovo.backend.entity;
import jakarta.persistence.*;
@Entity
@Table(name = "livraisonInterneDetail", schema = "public")
public class LivraisonInterneDetail {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne
    @JoinColumn(name = "idLivraisonInterne", referencedColumnName = "id")
    private LivraisonInterne livraisonInterne;

    @ManyToOne
    @JoinColumn(name = "idProduit", referencedColumnName = "id")
    private Produit produit;

    @Column(name = "quantite")
    private Integer quantite;

    public LivraisonInterneDetail() {
    }

    public LivraisonInterneDetail(LivraisonInterne livraisonInterne, Produit produit, Integer quantite) {
        this.livraisonInterne = livraisonInterne;
        this.produit = produit;
        this.quantite = quantite;
    }

    public LivraisonInterneDetail(Long id, LivraisonInterne livraisonInterne, Produit produit, Integer quantite) {
        this.id = id;
        this.livraisonInterne = livraisonInterne;
        this.produit = produit;
        this.quantite = quantite;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LivraisonInterne getLivraisonInterne() {
        return livraisonInterne;
    }

    public void setLivraisonInterne(LivraisonInterne livraisonInterne) {
        this.livraisonInterne = livraisonInterne;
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