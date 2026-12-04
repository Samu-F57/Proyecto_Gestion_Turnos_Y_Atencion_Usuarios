package co.edu.autonoma.Gestion_Turnos_Atencion_Usuarios.controller;

import static co.edu.autonoma.Gestion_Turnos_Atencion_Usuarios.controller.AutenticacionBasica.basic;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import co.edu.autonoma.Gestion_Turnos_Atencion_Usuarios.config.SecurityConfig;
import co.edu.autonoma.Gestion_Turnos_Atencion_Usuarios.domain.EstadoTurno;
import co.edu.autonoma.Gestion_Turnos_Atencion_Usuarios.dto.EmitirTurnoRequest;
import co.edu.autonoma.Gestion_Turnos_Atencion_Usuarios.dto.TurnoEmitidoResponse;
import co.edu.autonoma.Gestion_Turnos_Atencion_Usuarios.dto.TurnoPublicoResponse;
import co.edu.autonoma.Gestion_Turnos_Atencion_Usuarios.service.EmisionTurnoService;
import co.edu.autonoma.Gestion_Turnos_Atencion_Usuarios.service.TurnoEstadoService;
import co.edu.autonoma.Gestion_Turnos_Atencion_Usuarios.service.TurnoService;

// Taller de seguridad, misión 7: demuestra 200, 401 y 403 sobre /api/turnos
@WebMvcTest(TurnoController.class)
@Import(SecurityConfig.class)
class SeguridadApiTest {

    private static final String CUERPO = "{\"servicioId\": 1, \"solicitante\": {\"tipoDocumento\": \"CC\","
            + " \"numeroDocumento\": \"1020304050\", \"nombreCompleto\": \"Ana Pérez\"}}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TurnoService turnoService;

    @MockitoBean
    private EmisionTurnoService emisionTurnoService;

    @MockitoBean
    private TurnoEstadoService turnoEstadoService;

    @Test
    void get_sinCredenciales_responde200() throws Exception {
        when(turnoService.consultarPorCodigo("ORI-261005-007")).thenReturn(new TurnoPublicoResponse(
                "ORI-261005-007", "Orientación", EstadoTurno.EN_ESPERA, null,
                LocalDateTime.of(2026, 10, 5, 8, 0)));

        mockMvc.perform(get("/api/turnos/ORI-261005-007"))
                .andExpect(status().isOk());
    }

    @Test
    void post_sinCredenciales_responde401() throws Exception {
        mockMvc.perform(post("/api/turnos").contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void post_conAnaYClaveCorrecta_responde201() throws Exception {
        when(emisionTurnoService.emitir(any(EmitirTurnoRequest.class))).thenReturn(new TurnoEmitidoResponse(
                7L, "ORI-261005-007", "Orientación", EstadoTurno.EN_ESPERA,
                LocalDate.of(2026, 10, 5), 7, LocalDateTime.of(2026, 10, 5, 8, 0)));

        mockMvc.perform(post("/api/turnos").header("Authorization", basic("ana", "ana123"))
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isCreated());
    }

    @Test
    void post_conAnaYClaveIncorrecta_responde401() throws Exception {
        mockMvc.perform(post("/api/turnos").header("Authorization", basic("ana", "ana999"))
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void patch_sinCredenciales_responde401() throws Exception {
        mockMvc.perform(patch("/api/turnos/7/estado").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\": \"EN_ATENCION\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void delete_sinCredenciales_responde401() throws Exception {
        mockMvc.perform(delete("/api/turnos/7"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void delete_conAnaConRolUsuario_responde403() throws Exception {
        mockMvc.perform(delete("/api/turnos/7").header("Authorization", basic("ana", "ana123")))
                .andExpect(status().isForbidden());
    }

    @Test
    void delete_conAdmin_pasaLaSeguridadYResponde204() throws Exception {
        mockMvc.perform(delete("/api/turnos/7").header("Authorization", basic("admin", "admin123")))
                .andExpect(status().isNoContent());
    }
}
