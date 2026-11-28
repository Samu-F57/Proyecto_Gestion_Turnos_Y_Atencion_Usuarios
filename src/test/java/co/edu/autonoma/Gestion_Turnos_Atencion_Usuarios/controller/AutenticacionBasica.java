package co.edu.autonoma.Gestion_Turnos_Atencion_Usuarios.controller;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

// Ayuda para las pruebas: arma el encabezado Authorization de HTTP Basic
final class AutenticacionBasica {

    private AutenticacionBasica() {
    }

    static String basic(String usuario, String clave) {
        String credenciales = usuario + ":" + clave;
        return "Basic " + Base64.getEncoder().encodeToString(credenciales.getBytes(StandardCharsets.UTF_8));
    }
}
