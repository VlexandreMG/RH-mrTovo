package com.mrtovo.backend.entity;

/** Règle PF-09 : un seul pro-forma retenu par consultation, les autres passent à « Non retenu ». */
public enum StatutProforma {
    EN_ATTENTE,
    RETENU,
    NON_RETENU
}