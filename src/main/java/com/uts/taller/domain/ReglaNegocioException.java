package com.uts.taller.domain;

/** Se lanza cuando una operación viola una regla de negocio (RN-01 a RN-05). */
public class ReglaNegocioException extends RuntimeException {

    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
