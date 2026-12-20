package com.caminando.paciente.service;

import com.caminando.audit.ServicioAuditoria;
import com.caminando.cita.repository.CitaRepository;
import com.caminando.cita.repository.CitaRepository.UltimaCitaPorPaciente;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.especialista.service.EspecialistaNoEncontradoException;
import com.caminando.historiaclinica.service.ServicioHistoriaClinica;
import com.caminando.paciente.domain.Paciente;
import com.caminando.paciente.domain.TipoDocumento;
import com.caminando.paciente.mapper.PacienteMapper;
import com.caminando.paciente.repository.PacienteRepository;
import com.caminando.paciente.repository.PacienteRepository.PacienteConUltimaCita;
import com.caminando.paciente.web.DatosPersonalesPaciente;
import com.caminando.paciente.web.PacienteDetalle;
import com.caminando.paciente.web.PaginaPacientes;
import com.caminando.paciente.web.SolicitudMarcarProblematico;
import com.caminando.paciente.web.SolicitudRegistrarPaciente;
import com.caminando.security.ContextoSeguridad;
import com.caminando.sede.domain.Sede;
import com.caminando.sede.repository.SedeRepository;
import com.caminando.sede.service.SedeNoEncontradaException;
import com.caminando.sede.service.ServicioSede;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Operaciones de negocio sobre pacientes: alta, busqueda, consulta y edicion
 * (ADR-067). No existe eliminacion.
 *
 * <p>La regla por rol (RF-21, ADR-117) se declara en
 * {@code PacienteController}. Lo que se comprueba aqui es el alcance por
 * sede en el alta (ADR-066).
 */
@Service
public class ServicioPaciente {

    /** Tope de resultados por pagina, para que una peticion no arrastre la tabla entera. */
    private static final int TAMANO_MAXIMO = 100;

    /** Indice unico parcial del DNI por grupo, creado por {@code V32__grupo_pacientes.sql} (ADR-127). */
    private static final String INDICE_DNI = "uq_paciente_grupo_documento";

    private static final int TAMANO_POR_DEFECTO = 20;

    /**
     * Orden estable del listado. Se ordena por codigo porque nunca es nulo y
     * agrupa a cada paciente con su sede de registro; los datos personales son
     * opcionales y no sirven como criterio fiable (ADR-068).
     */
    private static final Sort ORDEN = Sort.by(Sort.Direction.ASC, "codigo");

    private final PacienteRepository pacientes;
    private final SedeRepository sedes;
    private final CitaRepository citas;
    private final GeneradorCodigoPaciente generador;
    private final GeneradorCodigoArchivo archivo;
    private final EspecialistaRepository especialistas;
    private final PacienteMapper mapper;
    private final ContextoSeguridad contexto;
    private final AlcancePacientes alcance;
    private final ServicioHistoriaClinica historias;
    private final ServicioAuditoria auditoria;

    public ServicioPaciente(
            PacienteRepository pacientes,
            SedeRepository sedes,
            CitaRepository citas,
            GeneradorCodigoPaciente generador,
            GeneradorCodigoArchivo archivo,
            EspecialistaRepository especialistas,
            PacienteMapper mapper,
            ContextoSeguridad contexto,
            AlcancePacientes alcance,
            ServicioHistoriaClinica historias,
            ServicioAuditoria auditoria) {
        this.pacientes = pacientes;
        this.sedes = sedes;
        this.citas = citas;
        this.generador = generador;
        this.archivo = archivo;
        this.especialistas = especialistas;
        this.mapper = mapper;
        this.contexto = contexto;
        this.alcance = alcance;
        this.historias = historias;
        this.auditoria = auditoria;
    }

    /**
     * Registra un paciente en la sede indicada.
     *
     * <p>El usuario debe tener acceso a esa sede; el Administrador puede en
     * cualquiera (ADR-055, ADR-066). El codigo se genera dentro de esta misma
     * transaccion, sobre la sede bloqueada, de modo que dos altas simultaneas en
     * la misma sede reciban correlativos distintos (ADR-050, ADR-065).
     *
     * <p>El alta abre tambien la historia clinica del paciente, en esta misma
     * transaccion, de modo que ninguno quede sin ella (ADR-038).
     */
    @Transactional
    public PacienteDetalle registrar(SolicitudRegistrarPaciente solicitud) {
        Long idSede = solicitud.idSedeRegistro();
        contexto.exigirAccesoASede(idSede);

        Sede sede = sedes.bloquearParaCorrelativo(idSede)
                .orElseThrow(() -> new SedeNoEncontradaException(idSede));
        // Una sede desactivada conserva sus pacientes pero no registra nuevos (ADR-111).
        ServicioSede.exigirActiva(sede);
        // Unico dentro del grupo de la sede: otro grupo puede tener a la misma persona (ADR-127).
        exigirDniDisponible(solicitud.tipoDocumento(), solicitud.dni(), sede.getGrupoPacientes().getId(), null);

        Paciente paciente = new Paciente(generador.siguienteCodigo(sede), sede);
        mapper.aplicarDatosPersonales(paciente, solicitud.datosPersonales());
        paciente.setEspecialistaPreferido(especialistaPreferido(solicitud.idEspecialistaPreferido()));
        // Sobre la misma sede bloqueada: el correlativo del folder tampoco se repite.
        archivo.asignarSiCorresponde(paciente);
        Paciente registrado = guardar(paciente);
        historias.abrirPara(registrado);
        return detalle(registrado);
    }

    /**
     * Busca pacientes por un unico texto libre sobre codigo, DNI, nombres,
     * apellidos, telefono y celular (ADR-069; los telefonos los pidio el
     * cliente el 2026-09-04 para encontrar al paciente al agendar). Sin texto,
     * devuelve el listado completo.
     *
     * <p>Solo trae pacientes de los grupos que el usuario ve (ADR-127): un
     * paciente puede atenderse en cualquier sede de su grupo y debe poder
     * encontrarse desde todas ellas, pero no desde las de otro grupo.
     * {@code idSedeRegistro} es un filtro opcional del listado por la sede de
     * registro, elegido por quien consulta; nulo no acota nada.
     *
     * <p>{@code ordenUltimaCita} es una bandera puntual para ordenar por la
     * ultima cita del paciente (RB-18, ADR-033), no un mecanismo de orden
     * general: "asc" o "desc" (sin distinguir mayusculas); cualquier otro
     * valor, incluido nulo, cae al orden por defecto, con el mismo criterio
     * laxo que ya usan {@code pagina}/{@code tamano} fuera de rango.
     */
    @Transactional(readOnly = true)
    public PaginaPacientes buscar(
            String busqueda, Long idSedeRegistro, Integer pagina, Integer tamano, String ordenUltimaCita) {
        String texto = busqueda == null ? "" : busqueda.trim();
        String patron = texto.isEmpty() ? null : patron(texto);
        Boolean ascendente = interpretarOrdenUltimaCita(ordenUltimaCita);
        Optional<Set<Long>> grupos = alcance.gruposVisibles();
        if (grupos.isPresent() && grupos.get().isEmpty()) {
            // Sin sedes no ve a nadie; y una lista vacia no vale en un `in`.
            return mapper.aPagina(Page.empty(paginacion(pagina, tamano)), Map.of(), Set.of());
        }
        boolean todos = grupos.isEmpty();
        Set<Long> idsGrupos = grupos.orElse(Set.of(0L));

        if (ascendente != null) {
            Pageable paginacion = paginacionSinOrden(pagina, tamano);
            Page<PacienteConUltimaCita> resultados = ascendente
                    ? pacientes.buscarOrdenadoPorUltimaCitaAsc(patron, idSedeRegistro, todos, idsGrupos, paginacion)
                    : pacientes.buscarOrdenadoPorUltimaCitaDesc(patron, idSedeRegistro, todos, idsGrupos, paginacion);
            return mapper.aPaginaOrdenadaPorUltimaCita(
                    resultados,
                    yaAtendidos(resultados.getContent().stream()
                            .map(fila -> fila.getPaciente().getId())
                            .toList()));
        }

        Pageable paginacion = paginacion(pagina, tamano);
        Page<Paciente> resultados = pacientes.buscar(patron, idSedeRegistro, todos, idsGrupos, paginacion);

        return mapper.aPagina(
                resultados,
                ultimasCitasDe(resultados.getContent()),
                yaAtendidos(resultados.getContent().stream().map(Paciente::getId).toList()));
    }

    /** Los que ya tuvieron alguna atencion, aqui o en el sistema anterior; el resto son nuevos. */
    private Set<Long> yaAtendidos(List<Long> ids) {
        return ids.isEmpty() ? Set.of() : new HashSet<>(pacientes.conAlgunaAtencion(ids));
    }

    private PacienteDetalle detalle(Paciente paciente) {
        return mapper.aDetalle(paciente, pacientes.conAlgunaAtencion(List.of(paciente.getId())).isEmpty());
    }

    private static Boolean interpretarOrdenUltimaCita(String valor) {
        if (valor == null) {
            return null;
        }
        return switch (valor.trim().toLowerCase(Locale.ROOT)) {
            case "asc" -> Boolean.TRUE;
            case "desc" -> Boolean.FALSE;
            default -> null;
        };
    }

    /** Ultima cita de los pacientes de esta pagina (hasta 100), en una sola consulta agrupada (RB-18, ADR-033). */
    private Map<Long, Instant> ultimasCitasDe(List<Paciente> paginaDePacientes) {
        List<Long> ids = paginaDePacientes.stream().map(Paciente::getId).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return citas.buscarUltimaCitaDe(ids).stream()
                .collect(Collectors.toMap(UltimaCitaPorPaciente::getIdPaciente, UltimaCitaPorPaciente::getUltimaCita));
    }

    @Transactional(readOnly = true)
    public PacienteDetalle consultar(Long id) {
        return detalle(buscarObligatorio(id));
    }

    /**
     * Actualiza los datos personales. El codigo y la sede de registro no se
     * tocan: son inmutables (ADR-025, ADR-065, ADR-067).
     */
    @Transactional
    public PacienteDetalle actualizar(Long id, DatosPersonalesPaciente datos) {
        Paciente paciente = buscarObligatorio(id);
        exigirDniDisponible(datos.tipoDocumento(), datos.dni(), paciente.getGrupoPacientes().getId(), id);
        mapper.aplicarDatosPersonales(paciente, datos);
        paciente.setEspecialistaPreferido(especialistaPreferido(datos.idEspecialistaPreferido()));
        asignarCodigoArchivoSiHaceFalta(paciente);
        return detalle(guardar(paciente));
    }

    /**
     * Pone o quita la marca de paciente problematico (reunion con el cliente
     * del 2026-09-04). Solo Administracion, que lo exige el controlador; todos
     * la ven. Con la marca puesta el motivo es obligatorio. Queda auditado
     * como cualquier cambio del paciente (RF-22).
     */
    @Transactional
    public PacienteDetalle marcarProblematico(Long id, SolicitudMarcarProblematico solicitud) {
        if (solicitud.problematico() && solicitud.motivo() == null) {
            throw new MotivoProblematicoObligatorioException();
        }
        Paciente paciente = buscarObligatorio(id);
        paciente.marcarProblematico(solicitud.problematico(), solicitud.motivo());
        Paciente guardado = guardar(paciente);
        auditoria.registrar(
                solicitud.problematico() ? "PACIENTE_MARCADO_PROBLEMATICO" : "PACIENTE_MARCA_PROBLEMATICO_RETIRADA",
                "PACIENTE",
                guardado.getId(),
                solicitud.problematico()
                        ? "Paciente " + guardado.getCodigo() + ": " + solicitud.motivo()
                        : "Paciente " + guardado.getCodigo() + ".");
        return detalle(guardado);
    }

    /**
     * El codigo de archivo se asigna la primera vez que el paciente tiene
     * apellidos, tambien si eso ocurre en una edicion. Se bloquea la sede de
     * registro, igual que en el alta, para que el correlativo no se repita.
     */
    private void asignarCodigoArchivoSiHaceFalta(Paciente paciente) {
        if (paciente.getLetraArchivo() != null || GeneradorCodigoArchivo.letraDe(paciente.getApellidos()) == null) {
            return;
        }
        Long idSede = paciente.getSedeRegistro().getId();
        sedes.bloquearParaCorrelativo(idSede).orElseThrow(() -> new SedeNoEncontradaException(idSede));
        archivo.asignarSiCorresponde(paciente);
    }

    /** Nulo quita la preferencia; un id que no existe es un error del cliente, no se ignora. */
    private Especialista especialistaPreferido(Long idEspecialista) {
        if (idEspecialista == null) {
            return null;
        }
        return especialistas.findById(idEspecialista)
                .orElseThrow(() -> new EspecialistaNoEncontradoException(idEspecialista));
    }

    /** Un paciente de otro grupo responde como inexistente (ADR-127). */
    private Paciente buscarObligatorio(Long id) {
        return alcance.exigirVisible(
                pacientes.findConSedeById(id).orElseThrow(() -> new PacienteNoEncontradoException(id)));
    }

    /**
     * El DNI es opcional, pero cuando se informa no puede repetirse dentro del
     * grupo de pacientes (ADR-073, ADR-127). En la edicion, {@code idActual}
     * excluye al propio paciente.
     *
     * <p>Se comprueba antes de volcar los datos sobre la entidad: la consulta
     * provocaria el vaciado automatico de la sesion y el choque saldria del
     * indice, no de aqui.
     */
    private void exigirDniDisponible(TipoDocumento tipo, String dni, Long idGrupo, Long idActual) {
        if (dni == null) {
            return;
        }
        boolean duplicado = idActual == null
                ? pacientes.existsByGrupoPacientes_IdAndTipoDocumentoAndDni(idGrupo, tipo, dni)
                : pacientes.existsByGrupoPacientes_IdAndTipoDocumentoAndDniAndIdNot(idGrupo, tipo, dni, idActual);
        if (duplicado) {
            throw new DniPacienteDuplicadoException(tipo, dni);
        }
    }

    /**
     * Escribe vaciando la sesion, de modo que el indice unico del DNI se
     * evalue aqui y no al cerrar la transaccion: dos altas simultaneas con el
     * mismo DNI pasan las dos la comprobacion previa y solo el indice las
     * distingue (ADR-073).
     */
    private Paciente guardar(Paciente paciente) {
        try {
            return pacientes.saveAndFlush(paciente);
        } catch (DataIntegrityViolationException e) {
            if (chocaConElIndiceDelDni(e)) {
                throw new DniPacienteDuplicadoException(paciente.getTipoDocumento(), paciente.getDni());
            }
            throw e;
        }
    }

    private static boolean chocaConElIndiceDelDni(DataIntegrityViolationException e) {
        for (Throwable causa = e; causa != null; causa = causa.getCause()) {
            if (causa.getMessage() != null && causa.getMessage().contains(INDICE_DNI)) {
                return true;
            }
            if (causa.getCause() == causa) {
                return false;
            }
        }
        return false;
    }

    private static Pageable paginacion(Integer pagina, Integer tamano) {
        return PageRequest.of(numeroDePagina(pagina), elementosPorPagina(tamano), ORDEN);
    }

    /**
     * Sin {@code Sort}: para las consultas ordenadas por ultima cita, cuyo
     * {@code order by} ya viene fijado en el propio JPQL. Un {@code Sort}
     * adicional aqui podria anexarse y duplicar la clausula.
     */
    private static Pageable paginacionSinOrden(Integer pagina, Integer tamano) {
        return PageRequest.of(numeroDePagina(pagina), elementosPorPagina(tamano));
    }

    private static int numeroDePagina(Integer pagina) {
        return pagina == null || pagina < 0 ? 0 : pagina;
    }

    private static int elementosPorPagina(Integer tamano) {
        return tamano == null || tamano < 1 ? TAMANO_POR_DEFECTO : Math.min(tamano, TAMANO_MAXIMO);
    }

    /** Prepara el texto para el {@code like}: minusculas y comodines a ambos lados. */
    private static String patron(String texto) {
        return "%" + texto.toLowerCase(Locale.ROOT) + "%";
    }
}
