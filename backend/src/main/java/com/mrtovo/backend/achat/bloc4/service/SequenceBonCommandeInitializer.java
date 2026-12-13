package com.mrtovo.backend.achat.bloc4.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Aligns the BC number/id sequence with existing rows after Hibernate has updated the schema. */
@Component
public class SequenceBonCommandeInitializer implements ApplicationRunner {
    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        entityManager.createNativeQuery("""
                select setval('mrtovo.b4_bon_commande_seq',
                    greatest(coalesce((select max(id) + 1 from mrtovo.b4_bon_commande), 1),
                             (select last_value from mrtovo.b4_bon_commande_seq)),
                    false)
                """).getSingleResult();
    }
}
