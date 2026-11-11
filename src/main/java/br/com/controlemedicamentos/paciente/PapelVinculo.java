package br.com.controlemedicamentos.paciente;

public enum PapelVinculo {
    /** Quem cadastrou e administra o paciente. Só um ativo por paciente. */
    RESPONSAVEL,
    CUIDADOR,
    FAMILIAR,
    /** O próprio idoso, quando tem login. */
    PROPRIO_PACIENTE
}
