package com.caminando.paciente.mapper;

import com.caminando.especialista.web.EspecialistaResumen;
import com.caminando.paciente.domain.Paciente;
import com.caminando.paciente.repository.PacienteRepository.PacienteConUltimaCita;
import com.caminando.paciente.web.DatosPersonalesPaciente;
import com.caminando.paciente.web.PacienteDetalle;
import com.caminando.paciente.web.PacienteResumen;
import com.caminando.paciente.web.PaginaPacientes;
import com.caminando.paciente.web.RestriccionesPaciente;
import com.caminando.sede.web.SedeResumen;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

/** Traduccion entre la entidad Paciente y los objetos de la API. */
@Component
public class PacienteMapper {

    /**
     * Vuelca los datos personales sobre la entidad. Nunca toca el codigo ni la
     * sede de registro: son inmutables (ADR-065, ADR-066).
     *
     * <p>Los textos se recortan y los que quedan vacios se guardan como nulos,
     * para no distinguir entre "sin dato" y "cadena vacia".
     */
    public void aplicarDatosPersonales(Paciente paciente, DatosPersonalesPaciente datos) {
        paciente.setNombres(normalizar(datos.nombres()));
        paciente.setApellidos(normalizar(datos.apellidos()));
        paciente.setDni(normalizar(datos.dni()));
        paciente.setTipoDocumento(datos.tipoDocumento());
        paciente.setDomicilio(normalizar(datos.domicilio()));
        paciente.setTelefono(normalizar(datos.telefono()));
        paciente.setCelular(normalizar(datos.celular()));
        paciente.setEmail(normalizar(datos.email()));
        paciente.setFechaNacimiento(datos.fechaNacimiento());
    }

    /** Para las respuestas que no necesitan la ultima cita (una cita, la historia clinica). */
    public PacienteResumen aResumen(Paciente paciente) {
        return aResumen(paciente, null, null);
    }

    /**
     * Para el listado paginado, con la ultima cita y si ya se atendio alguna
     * vez resueltas en lote (RB-18, ADR-033; decision del 2026-12-08).
     */
    private PacienteResumen aResumen(Paciente paciente, Instant ultimaCita, Boolean nuevo) {
        return new PacienteResumen(
                paciente.getId(),
                paciente.getCodigo(),
                paciente.getCodigoArchivo(),
                paciente.getCodigoArchivoAnterior(),
                paciente.isProblematico(),
                paciente.getMotivoProblematico(),
                paciente.getNombres(),
                paciente.getApellidos(),
                paciente.getDni(),
                paciente.getTipoDocumento(),
                paciente.getCelular(),
                paciente.getFechaNacimiento(),
                SedeResumen.desde(paciente.getSedeRegistro()),
                ultimaCita,
                nuevo);
    }

    /** {@code nuevo}: el paciente nunca tuvo una atencion (decision del 2026-12-08). */
    public PacienteDetalle aDetalle(Paciente paciente, boolean nuevo) {
        return new PacienteDetalle(
                paciente.getId(),
                paciente.getCodigo(),
                paciente.getCodigoArchivo(),
                paciente.getCodigoArchivoAnterior(),
                SedeResumen.desde(paciente.getSedeRegistro()),
                paciente.getNombres(),
                paciente.getApellidos(),
                paciente.getDni(),
                paciente.getTipoDocumento(),
                paciente.getDomicilio(),
                paciente.getTelefono(),
                paciente.getCelular(),
                paciente.getEmail(),
                paciente.getFechaNacimiento(),
                paciente.getEspecialistaPreferido() == null
                        ? null
                        : EspecialistaResumen.desde(paciente.getEspecialistaPreferido()),
                paciente.isProblematico(),
                paciente.getMotivoProblematico(),
                nuevo);
    }

    /**
     * Pagina del listado en el orden por defecto (por codigo), con la ultima
     * cita de cada paciente ya resuelta en lote y pasada aqui como mapa
     * (RB-18, ADR-033) -- sin ninguna paciente falta la clave, no hay
     * problema: {@code Map.get} devuelve nulo. {@code yaAtendidos} son los
     * que tuvieron alguna atencion; los demas son nuevos.
     */
    public PaginaPacientes aPagina(Page<Paciente> pagina, Map<Long, Instant> ultimasCitas, Set<Long> yaAtendidos) {
        return new PaginaPacientes(
                pagina.getContent().stream()
                        .map(paciente -> aResumen(
                                paciente,
                                ultimasCitas.get(paciente.getId()),
                                !yaAtendidos.contains(paciente.getId())))
                        .toList(),
                pagina.getNumber(),
                pagina.getSize(),
                pagina.getTotalElements(),
                pagina.getTotalPages());
    }

    /** Pagina del listado ordenado por ultima cita (RB-18, ADR-033): la fecha ya viene resuelta en la propia fila. */
    public PaginaPacientes aPaginaOrdenadaPorUltimaCita(Page<PacienteConUltimaCita> pagina, Set<Long> yaAtendidos) {
        return new PaginaPacientes(
                pagina.getContent().stream()
                        .map(fila -> aResumen(
                                fila.getPaciente(),
                                fila.getUltimaCita(),
                                !yaAtendidos.contains(fila.getPaciente().getId())))
                        .toList(),
                pagina.getNumber(),
                pagina.getSize(),
                pagina.getTotalElements(),
                pagina.getTotalPages());
    }

    private static String normalizar(String valor) {
        return RestriccionesPaciente.normalizar(valor);
    }
}
