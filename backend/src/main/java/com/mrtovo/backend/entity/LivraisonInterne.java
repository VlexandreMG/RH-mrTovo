package com.mrtovo.backend.entity;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "livraisonInterne", schema = "public") 
public class LivraisonInterne{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "dateLivraison", nullable = false)
    private LocalDateTime dateLivraison;
    @OneToOne
    @JoinColumn(name = "idDepartement", referencedColumnName = "id")
    private Departement departement;
    public LivraisonInterne() { 
    }
    public LivraisonInterne(LocalDateTime dateLivraison, Departement departement) {
        this.dateLivraison = dateLivraison;
        this.departement = departement;
    }
    public LivraisonInterne(Long id, LocalDateTime dateLivraison, Departement departement) {
        this.id = id;
        this.dateLivraison = dateLivraison;
        this.departement = departement;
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


}