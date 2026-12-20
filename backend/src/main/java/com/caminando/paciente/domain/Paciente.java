package com.caminando.paciente.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.especialista.domain.Especialista;
import com.caminando.sede.domain.GrupoPacientes;
import com.caminando.sede.domain.Sede;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

/**
 * Paciente de la clinica.
 *
 * <p>Conserva la sede donde fue registrado; sus citas posteriores en otras
 * sedes no la modifican (ADR-025, RB-23). Por eso {@code sedeRegistro} no es
 * actualizable. Tampoco su grupo de pacientes, que es el de esa sede y decide
 * quien puede verlo (ADR-127).
 *
 * <p>Los datos clinicos se definiran junto con Historia Clinica y Atencion; no
 * forman parte de esta entidad.
 */
@Entity
@Table(name = "paciente")
public class Paciente extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Codigo generado por el sistema segun la sede de registro (RB-14). */
    @Column(name = "codigo", nullable = false, unique = true)
    private String codigo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sede_registro_id", nullable = false, updatable = false)
    private Sede sedeRegistro;

    /**
     * Grupo de la sede de registro (ADR-127), copiado para que la base exija
     * el DNI unico dentro del grupo. Una clave foranea compuesta impide que
     * difiera del de la sede.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "grupo_pacientes_id", nullable = false, updatable = false)
    private GrupoPacientes grupoPacientes;

    @Column(name = "nombres")
    private String nombres;

    @Column(name = "apellidos")
    private String apellidos;

    @Column(name = "dni")
    private String dni;

    /** Que documento es {@code dni} (decision del 2026-12-10). */
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_documento", nullable = false)
    private TipoDocumento tipoDocumento = TipoDocumento.DNI;

    @Column(name = "domicilio")
    private String domicilio;

    @Column(name = "telefono")
    private String telefono;

    @Column(name = "celular")
    private String celular;

    @Column(name = "email")
    private String email;

    @Column(name = "fecha_nacimiento")
    private LocalDate fechaNacimiento;

    /**
     * Codigo de archivo fisico (reunion del 2026-09-04): letra del apellido y
     * correlativo por letra y sede de registro. Se guarda en dos columnas para
     * calcular el siguiente con un max(); {@link #getCodigoArchivo()} los
     * compone. Nulos hasta que el paciente tenga apellidos.
     */
    @Column(name = "letra_archivo")
    private String letraArchivo;

    @Column(name = "numero_archivo")
    private Integer numeroArchivo;

    /**
     * Codigo de archivo del sistema anterior (decision del 2026-12-12), el que
     * llevan las carpetas fisicas de antes. Solo lectura: lo pone la migracion.
     */
    @Column(name = "codigo_archivo_anterior", updatable = false, insertable = false)
    private String codigoArchivoAnterior;

    /** Opcional y solo informativo: se muestra en la ficha, no preselecciona nada. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "especialista_preferido_id")
    private Especialista especialistaPreferido;

    /** Marca que solo Administracion pone y quita; todos la ven, con su motivo. */
    @Column(name = "problematico", nullable = false)
    private boolean problematico;

    @Column(name = "motivo_problematico")
    private String motivoProblematico;

    protected Paciente() {
        // Requerido por JPA.
    }

    public Paciente(String codigo, Sede sedeRegistro) {
        this.codigo = codigo;
        this.sedeRegistro = sedeRegistro;
        this.grupoPacientes = sedeRegistro.getGrupoPacientes();
    }

    public Long getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public Sede getSedeRegistro() {
        return sedeRegistro;
    }

    public GrupoPacientes getGrupoPacientes() {
        return grupoPacientes;
    }

    public String getNombres() {
        return nombres;
    }

    public void setNombres(String nombres) {
        this.nombres = nombres;
    }

    public String getApellidos() {
        return apellidos;
    }

    public void setApellidos(String apellidos) {
        this.apellidos = apellidos;
    }

    public String getDni() {
        return dni;
    }

    public void setDni(String dni) {
        this.dni = dni;
    }

    public TipoDocumento getTipoDocumento() {
        return tipoDocumento;
    }

    public void setTipoDocumento(TipoDocumento tipoDocumento) {
        this.tipoDocumento = tipoDocumento;
    }

    public String getDomicilio() {
        return domicilio;
    }

    public void setDomicilio(String domicilio) {
        this.domicilio = domicilio;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public String getCelular() {
        return celular;
    }

    public void setCelular(String celular) {
        this.celular = celular;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public LocalDate getFechaNacimiento() {
        return fechaNacimiento;
    }

    public void setFechaNacimiento(LocalDate fechaNacimiento) {
        this.fechaNacimiento = fechaNacimiento;
    }

    public String getLetraArchivo() {
        return letraArchivo;
    }

    public Integer getNumeroArchivo() {
        return numeroArchivo;
    }

    /** Codigo de archivo del sistema anterior; nulo en los pacientes de Caminando. */
    public String getCodigoArchivoAnterior() {
        return codigoArchivoAnterior;
    }

    /** Etiqueta del folder, {@code Q-1}; nula mientras el paciente no tenga apellidos. */
    public String getCodigoArchivo() {
        return letraArchivo == null ? null : letraArchivo + "-" + numeroArchivo;
    }

    /**
     * El codigo de archivo se asigna una sola vez (reunion del 2026-09-04):
     * aunque se corrija el apellido, la etiqueta ya esta en el folder.
     */
    public void asignarCodigoArchivo(String letra, int numero) {
        if (this.letraArchivo != null) {
            throw new IllegalStateException("El paciente " + codigo + " ya tiene codigo de archivo.");
        }
        this.letraArchivo = letra;
        this.numeroArchivo = numero;
    }

    public Especialista getEspecialistaPreferido() {
        return especialistaPreferido;
    }

    public void setEspecialistaPreferido(Especialista especialistaPreferido) {
        this.especialistaPreferido = especialistaPreferido;
    }

    public boolean isProblematico() {
        return problematico;
    }

    public String getMotivoProblematico() {
        return motivoProblematico;
    }

    /** Pone o quita la marca; sin marca no queda motivo. */
    public void marcarProblematico(boolean problematico, String motivo) {
        this.problematico = problematico;
        this.motivoProblematico = problematico ? motivo : null;
    }
}
