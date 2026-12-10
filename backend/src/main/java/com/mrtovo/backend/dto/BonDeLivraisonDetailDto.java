package com.mrtovo.backend.dto;
import com.mrtovo.backend.entity.BonDeLivraison;
import com.mrtovo.backend.entity.Produit;
public record BonDeLivraisonDetailDto(
    Long id,
    BonDeLivraison bonDeLivraison,
    Produit produit,
    Integer quantite
){

}