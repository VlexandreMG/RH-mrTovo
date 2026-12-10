package com.mrtovo.backend.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Year;

@Service
public class IdentifiantService {

    private final JdbcTemplate jdbcTemplate;

    public IdentifiantService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public String prochainMatricule() {
        return "EMP-" + Year.now().getValue() + "-" + suffixeSequence("mrtovo.seq_matricule", "EMP");
    }

    public String prochaineReferenceContrat() {
        return "CTR-" + Year.now().getValue() + "-" + suffixeSequence("mrtovo.seq_contrat_reference", "CTR");
    }

    /** Numero interne d'un bon de reception, ex. BR-2026-0001. */
    public String prochainNumeroBonReception() {
        creerSequenceSiAbsente("mrtovo.seq_bon_reception");
        return "BR-" + Year.now().getValue() + "-" + suffixeSequence("mrtovo.seq_bon_reception", "BR");
    }

    /** Reference interne d'un paiement, ex. PAY-2026-0001. */
    public String prochaineReferencePaiement() {
        creerSequenceSiAbsente("mrtovo.seq_paiement");
        return "PAY-" + Year.now().getValue() + "-" + suffixeSequence("mrtovo.seq_paiement", "PAY");
    }

    private void creerSequenceSiAbsente(String sequence) {
        jdbcTemplate.execute("create sequence if not exists " + sequence);
    }

    private String suffixeSequence(String sequence, String prefixe) {
        Long valeur = jdbcTemplate.queryForObject("select nextval('" + sequence + "')", Long.class);
        if (valeur == null) {
            throw new IllegalStateException("Sequence " + sequence + " indisponible");
        }
        return String.format("%04d", valeur);
    }
}
