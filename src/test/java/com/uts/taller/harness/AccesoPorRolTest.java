package com.uts.taller.harness;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/** Verificación de acceso por rol (matriz de la sección 11). Usa H2 en memoria (perfil dev). */
@ActiveProfiles("dev")
@SpringBootTest
@AutoConfigureMockMvc
class AccesoPorRolTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void sin_sesion_se_redirige_al_login() throws Exception {
        mvc.perform(get("/inicio")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(get("/auditoria")).andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void admin_ve_usuarios_y_vehiculos_pero_no_patio_ni_ordenes() throws Exception {
        mvc.perform(get("/inicio")).andExpect(status().isOk());
        mvc.perform(get("/usuarios")).andExpect(status().isOk());
        mvc.perform(get("/vehiculos")).andExpect(status().isOk());
        mvc.perform(get("/patio")).andExpect(status().isForbidden());
        mvc.perform(get("/ordenes")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ASESOR_SERVICIO")
    void asesor_ve_vehiculos_y_ordenes_pero_no_usuarios_ni_patio() throws Exception {
        mvc.perform(get("/vehiculos")).andExpect(status().isOk());
        mvc.perform(get("/vehiculos/nuevo")).andExpect(status().isOk());
        mvc.perform(get("/ordenes")).andExpect(status().isOk());
        mvc.perform(get("/ordenes/nueva")).andExpect(status().isOk());
        mvc.perform(get("/usuarios")).andExpect(status().isForbidden());
        mvc.perform(get("/patio")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "MECANICO")
    void mecanico_solo_consulta_ordenes() throws Exception {
        mvc.perform(get("/ordenes")).andExpect(status().isOk());
        mvc.perform(get("/ordenes/nueva")).andExpect(status().isForbidden());
        mvc.perform(get("/vehiculos")).andExpect(status().isForbidden());
        mvc.perform(get("/usuarios")).andExpect(status().isForbidden());
        mvc.perform(get("/patio")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ENCARGADO_PATIO")
    void encargado_de_patio_ve_patio_y_ordenes() throws Exception {
        mvc.perform(get("/patio")).andExpect(status().isOk());
        mvc.perform(get("/ordenes")).andExpect(status().isOk());
        mvc.perform(get("/vehiculos")).andExpect(status().isForbidden());
        mvc.perform(get("/usuarios")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "JEFE_TALLER")
    void jefe_consulta_vehiculos_ordenes_y_patio_sin_crear() throws Exception {
        mvc.perform(get("/vehiculos")).andExpect(status().isOk());
        mvc.perform(get("/ordenes")).andExpect(status().isOk());
        mvc.perform(get("/patio")).andExpect(status().isOk());
        mvc.perform(get("/vehiculos/nuevo")).andExpect(status().isForbidden());
        mvc.perform(get("/usuarios")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "JEFE_TALLER")
    void un_post_sin_permiso_es_rechazado() throws Exception {
        mvc.perform(post("/vehiculos").with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ASESOR_SERVICIO")
    void un_post_sin_token_csrf_es_rechazado() throws Exception {
        mvc.perform(post("/vehiculos")).andExpect(status().isForbidden());
    }

    // ---------------- Sprint 2 ----------------

    @Test
    @WithMockUser(roles = "MECANICO")
    void mecanico_accede_a_evidencias_pero_no_asigna_bahias() throws Exception {
        // pasa la seguridad; la orden 999 no existe, así que responde la regla de negocio (422), no 403
        mvc.perform(get("/evidencias/orden/999")).andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/patio/asignar").with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "JEFE_TALLER")
    void jefe_no_sube_evidencias_ni_opera_el_patio() throws Exception {
        mvc.perform(get("/evidencias/orden/1")).andExpect(status().isForbidden());
        mvc.perform(post("/patio/asignar").with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ASESOR_SERVICIO")
    void asesor_no_opera_el_diagnostico() throws Exception {
        mvc.perform(post("/ordenes/1/diagnostico/iniciar").with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/ordenes/1/reparacion/iniciar").with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ENCARGADO_PATIO")
    void encargado_de_patio_asigna_y_traslada_pero_no_diagnostica() throws Exception {
        // pasa la seguridad: falta de parámetros = 400, no 403
        mvc.perform(post("/patio/asignar").with(csrf())).andExpect(status().isBadRequest());
        mvc.perform(post("/patio/trasladar").with(csrf())).andExpect(status().isBadRequest());
        mvc.perform(post("/ordenes/1/diagnostico/iniciar").with(csrf())).andExpect(status().isForbidden());
    }

    // ---------------- Sprint 3 ----------------

    @Test
    void la_pagina_de_aterrizaje_es_publica() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ASESOR_SERVICIO")
    void asesor_no_aprueba_ni_cierra_ni_audita() throws Exception {
        mvc.perform(post("/ordenes/1/aprobar").with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/ordenes/1/cierre").with(csrf())).andExpect(status().isForbidden());
        mvc.perform(get("/auditoria")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "MECANICO")
    void mecanico_arma_presupuesto_pero_no_aprueba_ni_cierra() throws Exception {
        // pasa la seguridad: la orden 999 no existe (regla de negocio 422), no 403
        mvc.perform(post("/ordenes/999/reparacion/presupuesto").with(csrf()))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/ordenes/1/aprobar").with(csrf())).andExpect(status().isForbidden());
        mvc.perform(get("/ordenes/1/cierre")).andExpect(status().isForbidden());
        mvc.perform(post("/patio/entregar").with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "JEFE_TALLER")
    void jefe_aprueba_cierra_y_audita() throws Exception {
        mvc.perform(post("/ordenes/999/aprobar").with(csrf())).andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/ordenes/999/cierre")).andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/auditoria")).andExpect(status().isOk());
        mvc.perform(post("/ordenes/1/reparacion/presupuesto").with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void admin_audita_pero_no_cierra() throws Exception {
        mvc.perform(get("/auditoria")).andExpect(status().isOk());
        mvc.perform(post("/ordenes/1/cierre").with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ENCARGADO_PATIO")
    void patio_registra_la_entrega_pero_no_cierra() throws Exception {
        mvc.perform(post("/patio/entregar").with(csrf())).andExpect(status().isBadRequest());
        mvc.perform(post("/ordenes/1/cierre").with(csrf())).andExpect(status().isForbidden());
    }
}
