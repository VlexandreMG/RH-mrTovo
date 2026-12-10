package com.mrtovo.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public record DemandeAchatDto(
        Long id,
        Long idTypeDemandeAchat,
        Long idProduit,
        BigDecimal quantite,
        Long idUnite,
        BigDecimal totalEstimatif,
        Long idDepartement,
        Long idUtilisateur,
        OffsetDateTime dateEtHeureDemande,
        LocalDate dateBesoin,
        String motif,
        Long idStatutDemande) {
}
