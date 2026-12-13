package com.mrtovo.backend.achat.bloc4.service;

import com.mrtovo.backend.achat.bloc4.dto.Bloc4Requests.LigneProforma;
import com.mrtovo.backend.achat.bloc4.dto.Bloc4Requests.ProformaValide;
import com.mrtovo.backend.exception.ApiException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Fixed, isolated development fixtures; no request payload can invent supplier prices or DA references. */
@Component
@Profile("dev")
public class DevProformaValideeAdapter implements ProformaValideePort {
    private final List<ProformaValide> fixtures = List.of(
            new ProformaValide("Fournisseur Démo A", "PF-DEMO-001", "DA-DEMO-001", true,
                    LocalDate.now().plusDays(14), 30, new BigDecimal("20"), null,
                    "Livraison magasin central", List.of(
                    new LigneProforma("PF-DEMO-001-L1", "ART-DEMO-001", "Papier A4", new BigDecimal("100"),
                            new BigDecimal("1200"), "ramette"))),
            new ProformaValide("Fournisseur Démo B", "PF-DEMO-002", "DA-DEMO-002", true,
                    LocalDate.now().plusDays(21), 45, new BigDecimal("20"), null,
                    "Livraison en deux lots", List.of(
                    new LigneProforma("PF-DEMO-002-L1", "ART-DEMO-002", "Cartouche imprimante", new BigDecimal("8"),
                            new BigDecimal("45000"), "unité"))));

    @Override
    public List<ProformaValide> listerValidees() {
        return fixtures;
    }

    @Override
    public ProformaValide chargerValidee(String reference) {
        return fixtures.stream().filter(p -> p.proformaRef().equals(reference)).findFirst()
                .orElseThrow(() -> ApiException.notFound("Aucun pro-forma de démonstration validé ne porte la référence " + reference + "."));
    }
}
