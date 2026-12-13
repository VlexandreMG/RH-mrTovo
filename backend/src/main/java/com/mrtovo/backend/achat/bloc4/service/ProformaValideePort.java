package com.mrtovo.backend.achat.bloc4.service;

import com.mrtovo.backend.achat.bloc4.dto.Bloc4Requests.ProformaValide;
import java.util.List;

/** Anti-corruption boundary to Bloc 3: returns only supplier pro-formas already validated upstream. */
public interface ProformaValideePort {
    List<ProformaValide> listerValidees();
    ProformaValide chargerValidee(String reference);
}
