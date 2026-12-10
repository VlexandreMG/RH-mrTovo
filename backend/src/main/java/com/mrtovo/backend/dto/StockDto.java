package com.mrtovo.backend.dto;
import com.mrtovo.backend.entity.Produit;
public record StockDto( Long id, 
    Produit produit,
    int quantite){
   }