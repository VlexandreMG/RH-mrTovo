package com.mrtovo.backend.entity;
import jakarta.persistence.*;
@Entity
@Table(name = "produit", schema = "mrtovo")
public class Produit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(nullable = false, unique = true, length = 100)
    private String nom;
    public Produit() {
    }
    public Produit(String nom) {
        this.nom = nom;
    }
    public Produit(Long id, String nom) {
        this.id = id;
        this.nom = nom;
    }
    public String getNom() {
        return nom;
    }
    public void setNom(String nom) {
        this.nom = nom;
    }
    public Long getId() {
        return id;
    }
    public void setId(Long id) {
        this.id = id;
    }

}