package com.mrtovo.backend.entity;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "bonDeLivraison", schema = "mrtovo") 
public class BonDeLivraison{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "dateLivraison", nullable = false)
    private LocalDateTime dateLivraison;
    @OneToOne
    @JoinColumn(name = "idDepartement", referencedColumnName = "id")
    private Departement departement;
    @OneToOne
    @JoinColumn(name = "idFournisseur", referencedColumnName = "id")
    private Fournisseur fournisseur;
    public BonDeLivraison() { 
    }
    public BonDeLivraison(LocalDateTime dateLivraison, Departement departement,Fournisseur fournisseur) {
        this.dateLivraison = dateLivraison;
        this.departement = departement;
        this.fournisseur = fournisseur;
    }
    public BonDeLivraison(Long id, LocalDateTime dateLivraison, Departement departement, Fournisseur fournisseur) {
        this.id = id;
        this.dateLivraison = dateLivraison;
        this.departement = departement;
        this.fournisseur = fournisseur;
    }
    public Long getId() {
        return id;
    }
    public void setId(Long id) {
        this.id = id;   
    }
    public LocalDateTime getDateLivraison() {
        return dateLivraison;
    }
    public void setDateLivraison(LocalDateTime dateLivraison) {
        this.dateLivraison = dateLivraison;
    }
    public Departement getDepartement() {
        return departement;
    }
    public void setDepartement(Departement departement) {
        this.departement = departement;
    }
    public Fournisseur getFournisseur() {
        return fournisseur;
    }
    public void setFournisseur(Fournisseur fournisseur) {
        this.fournisseur = fournisseur;
    }


}