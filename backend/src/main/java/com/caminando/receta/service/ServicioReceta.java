package com.caminando.receta.service;

import com.caminando.config.ClinicaProperties;
import com.caminando.atencion.domain.Atencion;
import com.caminando.atencion.service.ServicioAtencion;
import com.caminando.audit.ServicioAuditoria;
import com.caminando.cita.domain.Cita;
import com.caminando.documento.domain.DocumentoClinico;
import com.caminando.documento.domain.TipoDocumentoClinico;
import com.caminando.documento.repository.DocumentoClinicoRepository;
import com.caminando.documento.service.AlmacenamientoDocumentos;
import com.caminando.especialista.domain.Especialidad;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.repository.EspecialistaRepository;
import com.caminando.historiaclinica.domain.HistoriaClinica;
import com.caminando.historiaclinica.service.ServicioHistoriaClinica;
import com.caminando.paciente.domain.Paciente;
import com.caminando.inventario.domain.Producto;
import com.caminando.inventario.service.ProductoNoAplicableException;
import com.caminando.inventario.service.ServicioInventario;
import com.caminando.receta.domain.LineaReceta;
import com.caminando.receta.domain.Receta;
import com.caminando.receta.mapper.RecetaMapper;
import com.caminando.receta.repository.RecetaRepository;
import com.caminando.receta.web.RecetaDetalle;
import com.caminando.receta.web.SolicitudEmitirReceta;
import com.caminando.security.ContextoSeguridad;
import com.caminando.usuario.domain.Usuario;
import com.caminando.usuario.repository.UsuarioRepository;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Emision y consulta de recetas (Fase 2, ADR-101; RF-16, CU-14).
 *
 * <p>La receta la firma el especialista de la cita. Cargarla la pueden hacer
 * el, Recepcion y Administracion (ADR-094): un especialista distinto del de la
 * cita no puede, porque nadie firma por otro. El PDF se guarda por la
 * abstraccion de almacenamiento (ADR-023) como documento clinico {@code
 * RECETA} de la historia, vinculado a la atencion; los datos estructurados
 * quedan en {@link Receta}. Una vez emitida es inmutable (RB-33).
 */
@Service
public class ServicioReceta {

    static final String RECURSO = "RECETA";
    static final String ACCION_EMITIR = "RECETA_EMITIDA";

    private static final String TIPO_CONTENIDO_PDF = "application/pdf";
    private static final DateTimeFormatter FORMATO_ARCHIVO = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm");

    private final RecetaRepository recetas;
    private final ServicioAtencion atenciones;
    private final ServicioHistoriaClinica historias;
    private final DocumentoClinicoRepository documentos;
    private final AlmacenamientoDocumentos almacenamiento;
    private final EspecialistaRepository especialistas;
    private final UsuarioRepository usuarios;
    private final ContextoSeguridad contexto;
    private final ServicioAuditoria auditoria;
    private final GeneradorPdfReceta generador;
    private final ClinicaProperties clinica;
    private final RecetaMapper mapper;
    private final ServicioInventario inventario;

    public ServicioReceta(
            RecetaRepository recetas,
            ServicioAtencion atenciones,
            ServicioHistoriaClinica historias,
            DocumentoClinicoRepository documentos,
            AlmacenamientoDocumentos almacenamiento,
            EspecialistaRepository especialistas,
            UsuarioRepository usuarios,
            ContextoSeguridad contexto,
            ServicioAuditoria auditoria,
            GeneradorPdfReceta generador,
            ClinicaProperties clinica,
            RecetaMapper mapper,
            ServicioInventario inventario) {
        this.recetas = recetas;
        this.atenciones = atenciones;
        this.historias = historias;
        this.documentos = documentos;
        this.almacenamiento = almacenamiento;
        this.especialistas = especialistas;
        this.usuarios = usuarios;
        this.contexto = contexto;
        this.auditoria = auditoria;
        this.generador = generador;
        this.clinica = clinica;
        this.mapper = mapper;
        this.inventario = inventario;
    }

    /**
     * Emite una receta para la atencion de la cita: genera el PDF, lo guarda
     * como documento clinico y persiste las lineas. El archivo se guarda
     * primero y las filas despues, como al subir un documento: si la
     * transaccion no confirma, queda como mucho un archivo huerfano.
     */
    @Transactional
    public RecetaDetalle emitir(Long idCita, SolicitudEmitirReceta solicitud) {
        Atencion atencion = atenciones.obtenerPorCita(idCita);
        Cita cita = atencion.getCita();
        Usuario quien = usuarioActual();
        exigirQuePuedaEmitir(cita, quien);

        Paciente paciente = cita.getPaciente();
        HistoriaClinica historia = historias.obtenerDe(paciente.getId());
        Especialista especialista = cita.getEspecialista();
        Instant ahora = Instant.now();
        ZonedDateTime fechaLocal = ahora.atZone(clinica.zona());
        List<LineaReceta> lineas = solicitud.lineas().stream().map(this::aLinea).toList();

        byte[] pdf = generador.generar(new DatosReceta(
                clinica.nombre(),
                cita.getSede().getNombre(),
                cita.getSede().getDireccion(),
                cita.getSede().getTelefono(),
                especialista.getNombre(),
                especialista.getEspecialidades().stream().map(Especialidad::getNombre).sorted().toList(),
                nombreDe(paciente),
                paciente.getCodigo(),
                paciente.getDni(),
                edadDe(paciente, fechaLocal.toLocalDate()),
                atencion.getDiagnostico(),
                fechaLocal.toLocalDate(),
                lineas,
                solicitud.indicaciones(),
                solicitud.recomendaciones()));

        String nombreArchivo = "receta-" + paciente.getCodigo() + "-" + FORMATO_ARCHIVO.format(fechaLocal) + ".pdf";
        String referencia = almacenamiento.guardar(new ByteArrayInputStream(pdf), nombreArchivo);
        DocumentoClinico documento = new DocumentoClinico(
                historia, TipoDocumentoClinico.RECETA, nombreArchivo, TIPO_CONTENIDO_PDF, pdf.length, referencia);
        documento.setAtencion(atencion);
        documentos.save(documento);

        Receta receta = recetas.save(
                new Receta(
                        atencion,
                        especialista,
                        quien,
                        documento,
                        solicitud.indicaciones(),
                        solicitud.recomendaciones(),
                        ahora,
                        lineas));
        auditoria.registrar(
                ACCION_EMITIR,
                RECURSO,
                receta.getId(),
                "Paciente " + paciente.getCodigo() + ", " + lineas.size() + " medicamentos, firmada por "
                        + especialista.getNombre() + ", cargada por " + quien.getNombreParaMostrar() + ".");
        return mapper.aDetalle(receta);
    }

    /** Recetas de la atencion de la cita, mas reciente primero. */
    @Transactional(readOnly = true)
    public List<RecetaDetalle> listarPorCita(Long idCita) {
        Atencion atencion = atenciones.obtenerPorCita(idCita);
        return recetas.findByAtencion_IdOrderByEmitidaEnDescIdDesc(atencion.getId()).stream()
                .map(mapper::aDetalle)
                .toList();
    }

    /**
     * Quien tiene perfil de especialista solo emite recetas de sus propias
     * citas (nadie firma por otro); quien no lo tiene (Recepcion,
     * Administracion) las carga en nombre del especialista de la cita.
     */
    private void exigirQuePuedaEmitir(Cita cita, Usuario quien) {
        especialistas.findByUsuario_Id(quien.getId()).ifPresent(perfil -> {
            if (!perfil.getId().equals(cita.getEspecialista().getId())) {
                throw new AccessDeniedException("Solo el especialista de la cita puede emitir su receta.");
            }
        });
    }

    /** Anos cumplidos a la fecha de emision, o nulo si la ficha no tiene fecha de nacimiento. */
    private static Integer edadDe(Paciente paciente, LocalDate fecha) {
        LocalDate nacimiento = paciente.getFechaNacimiento();
        return nacimiento == null ? null : Period.between(nacimiento, fecha).getYears();
    }

    private static String nombreDe(Paciente paciente) {
        String nombre = Stream.of(paciente.getNombres(), paciente.getApellidos())
                .filter(parte -> parte != null && !parte.isBlank())
                .reduce((a, b) -> a + " " + b)
                .orElse("");
        return nombre.isEmpty() ? "Paciente sin nombre registrado" : nombre;
    }

    /**
     * Una linea de texto libre o un producto de venta del catalogo (decision
     * del 2026-12-10). El producto debe venderse y estar activo; su nombre
     * reemplaza lo escrito, para que la receta y la venta digan lo mismo.
     */
    private LineaReceta aLinea(SolicitudEmitirReceta.LineaSolicitud linea) {
        if (linea.idProducto() == null) {
            return new LineaReceta(linea.medicamento(), linea.dosis(), linea.frecuencia(), linea.duracion());
        }
        Producto producto = inventario.obtener(linea.idProducto());
        if (!producto.isActivo()) {
            throw new ProductoNoAplicableException(producto.getNombre(), "está inactivo");
        }
        if (!producto.getUso().seVende()) {
            throw new ProductoNoAplicableException(producto.getNombre(), "no se vende");
        }
        return new LineaReceta(
                producto.getNombre(),
                linea.dosis(),
                linea.frecuencia(),
                linea.duracion(),
                producto.getId(),
                linea.cantidad());
    }

    private Usuario usuarioActual() {
        String identificador = contexto.exigirUsuarioActual().getUsername();
        return usuarios.findConAutorizacionByIdentificadorAcceso(identificador)
                .orElseThrow(() -> new IllegalStateException("El usuario autenticado " + identificador + " no existe."));
    }
}
