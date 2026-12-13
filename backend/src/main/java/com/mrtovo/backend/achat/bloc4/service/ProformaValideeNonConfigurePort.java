package com.mrtovo.backend.achat.bloc4.service;

import com.mrtovo.backend.achat.bloc4.dto.Bloc4Requests.ProformaValide;
import com.mrtovo.backend.exception.ApiException;
import org.springframework.http.HttpStatus;
import java.util.List;

/** Safe default outside dev: never accepts or fabricates supplier data when Bloc 3 is not connected. */
public class ProformaValideeNonConfigurePort implements ProformaValideePort {
    private ApiException indisponible() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PROFORMA_NON_CONNECTE",
                "Le contrat Bloc 3 n'est pas connecté. Activez l'adaptateur dev uniquement pour utiliser les fixtures isolées.");
    }

    @Override
    public List<ProformaValide> listerValidees() {
        throw indisponible();
    }

    @Override
    public ProformaValide chargerValidee(String reference) {
        throw indisponible();
    }
}
