package com.mrtovo.backend.entity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Id;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
@Entity
@Table(name = "stock", schema = "mrtovo")
public class Stock{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @OneToOne
    @JoinColumn(name = "idProduit", referencedColumnName = "id")
    private Produit produit;
    @Column(name = "quantite")
    private Integer quantite;
    public Stock() {
    }
    public Stock(Produit produit, Integer quantite) {
        this.produit = produit;
        this.quantite = quantite;
    }
    public Stock(Long id, Produit produit, Integer quantite) {
        this.id = id;
        this.produit = produit;
        this.quantite = quantite;
    }
    public Long getId() {
        return id;  
    }
    public void setId(Long id) {
        this.id = id;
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