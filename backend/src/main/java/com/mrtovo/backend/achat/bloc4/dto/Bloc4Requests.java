package com.mrtovo.backend.achat.bloc4.dto;
import jakarta.validation.Valid; import jakarta.validation.constraints.*; import java.math.BigDecimal; import java.time.LocalDate; import java.time.LocalDateTime; import java.util.List;
public final class Bloc4Requests { private Bloc4Requests(){}
 public record LigneProforma(@NotBlank String ligneRef,@NotBlank String produitRef,@NotBlank String designation,@NotNull @DecimalMin(value="0.001") BigDecimal quantite,@NotNull @DecimalMin("0.00") BigDecimal prixUnitaire,String unite){}
 public record ProformaValide(@NotBlank String fournisseur,@NotBlank String proformaRef,@NotBlank String daRef,@NotNull Boolean validee,LocalDate dateLivraison,Integer delaiPaiement,BigDecimal taxes,String conditions,@NotEmpty List<@Valid LigneProforma> lignes){}
 public record Budget(@NotNull Boolean disponible,String commentaire){}
 public record LigneReception(@NotNull Long ligneCommandeId,@NotNull @DecimalMin("0.000") BigDecimal recue,@NotNull @DecimalMin("0.000") BigDecimal acceptee,@NotNull @DecimalMin("0.000") BigDecimal refusee,BigDecimal surplus,BigDecimal surplusPrix,Integer surplusDelai,String observations){}
 public record Reception(@NotNull LocalDateTime arriveeLe,String numeroBl,@NotBlank String receptionnaire,String observations,@NotEmpty List<@Valid LigneReception> lignes){}
 public record DecisionSurplus(@NotNull Boolean accepter,String motif){}
}
