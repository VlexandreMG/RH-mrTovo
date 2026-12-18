package com.mrtovo.backend.service;

import com.mrtovo.backend.entity.Proforma;
import com.mrtovo.backend.repository.ProformaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
public class ProformaService {

    private final ProformaRepository proformaRepository;

    public ProformaService(ProformaRepository proformaRepository) {
        this.proformaRepository = proformaRepository;
    }

    @Transactional(readOnly = true)
    public Proforma[] listProforma() {
        return proformaRepository.findAll().toArray(new Proforma[0]);
    }

    /**
     * Le meilleur pro-forma parmi ceux de la base, ou null s'il n'y en a aucun de valable.
     * Dans la transaction : les frais, chargés à la demande, sont lus pour calculer les totaux.
     */
    @Transactional(readOnly = true)
    public Proforma meilleurProforma() {
        return ComparaisonProforma.meilleurProforma(listProforma(), LocalDate.now());
    }
}