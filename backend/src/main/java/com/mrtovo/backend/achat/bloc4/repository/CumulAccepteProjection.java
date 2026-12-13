package com.mrtovo.backend.achat.bloc4.repository;

import java.math.BigDecimal;

public interface CumulAccepteProjection {
    Long getBonCommandeId();
    Long getLigneCommandeId();
    BigDecimal getQuantiteAcceptee();
}
