package com.mrtovo.backend.service;

import com.mrtovo.backend.entity.Proforma;
import com.mrtovo.backend.repository.ProformaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
}