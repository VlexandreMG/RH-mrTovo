package com.mrtovo.backend.dto;
import com.mrtovo.backend.entity.Departement;
import java.time.LocalDate;
public record BonDeLivraisonDto(
    Long id, 
    LocalDate dateLivraison,
    Departement departement
){}