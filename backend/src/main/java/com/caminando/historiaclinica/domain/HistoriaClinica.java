package com.caminando.historiaclinica.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.paciente.domain.Paciente;
import com.caminando.usuario.domain.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Registro clinico del paciente (RF-11).
 *
 * <p>Un paciente tiene una unica historia clinica y una historia pertenece a un
 * unico paciente (ADR-038); el vinculo no cambia nunca, de ahi que
 * {@code paciente} no sea actualizable.
 *
 * <p>Desde Fase 2 (ADR-097, que sustituye a ADR-075) la historia lleva el
 * bloque de <b>antecedentes</b>: condiciones y alergias de listas fijas mas
 * texto libre por bloque, con quien y cuando lo modifico por ultima vez. El
 * resto del contenido clinico sigue colgando de los documentos (RB-19), las
 * atenciones y la evaluacion inicial. El podologo de la ultima cita no se
 * guarda aqui, porque se deriva de Cita/Atencion (RB-18, ADR-033).
 */
@Entity
@Table(name = "historia_clinica")
public class HistoriaClinica extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false, unique = true, updatable = false)
    private Paciente paciente;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "historia_clinica_condicion",
            joinColumns = @JoinColumn(name = "historia_clinica_id"),
            inverseJoinColumns = @JoinColumn(name = "condicion_clinica_id"))
    private Set<CondicionClinica> condiciones = new LinkedHashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "historia_clinica_alergia",
            joinColumns = @JoinColumn(name = "historia_clinica_id"),
            inverseJoinColumns = @JoinColumn(name = "tipo_alergia_id"))
    private Set<TipoAlergia> alergias = new LinkedHashSet<>();

    @Column(name = "alergia_otra")
    private String alergiaOtra;

    @Column(name = "medicacion_actual")
    private String medicacionActual;

    @Column(name = "antecedentes_otros")
    private String antecedentesOtros;

    @Column(name = "observaciones")
    private String observaciones;

    /** Kilos, con un decimal (ADR-126). */
    @Column(name = "peso")
    private BigDecimal peso;

    /** Metros, con dos decimales (ADR-126). */
    @Column(name = "estatura")
    private BigDecimal estatura;

    @Column(name = "antecedentes_modificado_en")
    private Instant antecedentesModificadoEn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "antecedentes_modificado_por_id")
    private Usuario antecedentesModificadoPor;

    protected HistoriaClinica() {
        // Requerido por JPA.
    }

    public HistoriaClinica(Paciente paciente) {
        this.paciente = paciente;
    }

    /** Deja constancia de quien toco los antecedentes y cuando (RF-22). */
    public void marcarAntecedentesModificados(Usuario por, Instant en) {
        this.antecedentesModificadoPor = por;
        this.antecedentesModificadoEn = en;
    }

    public Long getId() {
        return id;
    }

    public Paciente getPaciente() {
        return paciente;
    }

    public Set<CondicionClinica> getCondiciones() {
        return condiciones;
    }

    public Set<TipoAlergia> getAlergias() {
        return alergias;
    }

    public String getAlergiaOtra() {
        return alergiaOtra;
    }

    public void setAlergiaOtra(String alergiaOtra) {
        this.alergiaOtra = alergiaOtra;
    }

    public String getMedicacionActual() {
        return medicacionActual;
    }

    public void setMedicacionActual(String medicacionActual) {
        this.medicacionActual = medicacionActual;
    }

    public String getAntecedentesOtros() {
        return antecedentesOtros;
    }

    public void setAntecedentesOtros(String antecedentesOtros) {
        this.antecedentesOtros = antecedentesOtros;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public void setObservaciones(String observaciones) {
        this.observaciones = observaciones;
    }

    public BigDecimal getPeso() {
        return peso;
    }

    public void setPeso(BigDecimal peso) {
        this.peso = peso;
    }

    public BigDecimal getEstatura() {
        return estatura;
    }

    public void setEstatura(BigDecimal estatura) {
        this.estatura = estatura;
    }

    public Instant getAntecedentesModificadoEn() {
        return antecedentesModificadoEn;
    }

    public Usuario getAntecedentesModificadoPor() {
        return antecedentesModificadoPor;
    }
}
