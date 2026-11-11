package br.com.controlemedicamentos.dose;

public enum StatusDose {
    PENDENTE,
    TOMADA,
    PULADA,
    /** Atribuído só pelo job, após a tolerância sem confirmação. */
    PERDIDA
}
