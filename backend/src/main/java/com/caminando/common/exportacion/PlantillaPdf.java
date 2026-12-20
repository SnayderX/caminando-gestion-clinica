package com.caminando.common.exportacion;

import com.caminando.reporte.web.ColumnaReporte;
import com.caminando.reporte.web.IndicadorReporte;
import com.caminando.reporte.web.ReporteDetalle;
import com.caminando.reporte.web.SeccionReporte;
import com.caminando.reporte.web.TipoValor;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.FontFactory;
import org.openpdf.text.Image;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

/**
 * Plantilla generica de PDF con membrete para cualquier {@link
 * ReporteDetalle} (RF-19, RF-20; ADR-116), en la misma paleta y tipografia
 * que la receta y el cierre de caja (ADR-101, ADR-115): un unico dibujo para
 * los cinco reportes, sin que cada uno conozca OpenPDF.
 *
 * <p>Una hoja A4: membrete con logo, clinica, la sede (o "Todas las sedes")
 * con direccion y telefono cuando el reporte es de una sola, y el rango de
 * fechas; titulo; indicadores; una seccion por tabla, con las columnas
 * numericas o monetarias alineadas a la derecha y una fila de totales en
 * negrita; pie con quien lo genero y cuando.
 */
@Component
public class PlantillaPdf {

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("d/MM/yyyy");
    private static final DateTimeFormatter FORMATO_FECHA_HORA = DateTimeFormatter.ofPattern("d/MM/yyyy HH:mm");
    private static final DateTimeFormatter FORMATO_FECHA_HORA_COMPLETA =
            DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy, HH:mm", Locale.forLanguageTag("es-PE"));

    private static final String RUTA_LOGO = "/receta/logo-caminando.jpg";
    private static final Color TEAL = new Color(11, 93, 99);
    private static final Color GRIS = new Color(75, 102, 99);
    private static final Color FONDO_CABECERA = new Color(223, 238, 238);

    private final Font fuenteClinica = fuente(FontFactory.HELVETICA_BOLD, 18, TEAL);
    private final Font fuenteTitulo = fuente(FontFactory.HELVETICA_BOLD, 14, TEAL);
    private final Font fuenteSeccion = fuente(FontFactory.HELVETICA_BOLD, 11, TEAL);
    private final Font fuenteEtiqueta = fuente(FontFactory.HELVETICA_BOLD, 9, GRIS);
    private final Font fuenteTexto = fuente(FontFactory.HELVETICA, 9.5f, Color.BLACK);
    private final Font fuenteSuave = fuente(FontFactory.HELVETICA, 9, GRIS);
    private final Font fuenteNegrita = fuente(FontFactory.HELVETICA_BOLD, 9.5f, Color.BLACK);
    private final Font fuenteIndicadorValor = fuente(FontFactory.HELVETICA_BOLD, 15, TEAL);
    private final byte[] logo;

    public PlantillaPdf() {
        this.logo = cargarLogo();
    }

    public byte[] generar(ReporteDetalle datos, String clinica, String direccionSede, String telefonoSede, ZoneId zona) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document documento = new Document(PageSize.A4, 40, 40, 40, 40);
        try {
            PdfWriter.getInstance(documento, salida);
            documento.open();
            documento.add(membrete(datos, clinica, direccionSede, telefonoSede));
            documento.add(separador());
            documento.add(titulo(datos));
            documento.add(indicadores(datos, zona));
            for (SeccionReporte seccion : datos.secciones()) {
                documento.add(seccionTitulo(seccion.titulo()));
                documento.add(seccionTabla(seccion, zona));
            }
            documento.add(pie(datos, zona));
            documento.close();
        } catch (DocumentException | IOException e) {
            throw new IllegalStateException("No se pudo generar el PDF del reporte.", e);
        }
        return salida.toByteArray();
    }

    // --- Membrete y titulo --------------------------------------------------------------

    private PdfPTable membrete(ReporteDetalle datos, String clinica, String direccion, String telefono) throws IOException {
        PdfPTable tabla = new PdfPTable(new float[] {1, 4});
        tabla.setWidthPercentage(100);

        Image imagen = Image.getInstance(logo);
        imagen.scaleToFit(60, 60);
        PdfPCell celdaLogo = new PdfPCell(imagen, false);
        celdaLogo.setBorder(Rectangle.NO_BORDER);
        celdaLogo.setVerticalAlignment(Element.ALIGN_MIDDLE);
        tabla.addCell(celdaLogo);

        PdfPCell celdaTexto = new PdfPCell();
        celdaTexto.setBorder(Rectangle.NO_BORDER);
        celdaTexto.setVerticalAlignment(Element.ALIGN_MIDDLE);
        celdaTexto.setPaddingLeft(12);
        celdaTexto.addElement(new Paragraph(clinica, fuenteClinica));

        List<com.caminando.sede.web.SedeResumen> sedes = datos.filtros().sedes();
        if (sedes.size() == 1) {
            celdaTexto.addElement(new Paragraph("Sede " + sedes.get(0).nombre(), fuenteSuave));
            if (direccion != null) {
                celdaTexto.addElement(new Paragraph(direccion, fuenteSuave));
            }
            if (telefono != null) {
                celdaTexto.addElement(new Paragraph("Tel. " + telefono, fuenteSuave));
            }
        } else {
            celdaTexto.addElement(new Paragraph("Todas las sedes", fuenteSuave));
        }
        celdaTexto.addElement(new Paragraph(
                "Del " + FORMATO_FECHA.format(datos.filtros().desde()) + " al " + FORMATO_FECHA.format(datos.filtros().hasta()),
                fuenteSuave));
        if (datos.filtros().especialista() != null) {
            celdaTexto.addElement(new Paragraph("Especialista: " + datos.filtros().especialista(), fuenteSuave));
        }
        tabla.addCell(celdaTexto);
        return tabla;
    }

    private PdfPTable separador() {
        PdfPTable linea = new PdfPTable(1);
        linea.setWidthPercentage(100);
        linea.setSpacingBefore(8);
        linea.setSpacingAfter(12);
        PdfPCell celda = new PdfPCell(new Phrase(""));
        celda.setBorder(Rectangle.BOTTOM);
        celda.setBorderColorBottom(TEAL);
        celda.setBorderWidthBottom(1.2f);
        celda.setFixedHeight(2);
        linea.addCell(celda);
        return linea;
    }

    private Paragraph titulo(ReporteDetalle datos) {
        Paragraph parrafo = new Paragraph(datos.titulo(), fuenteTitulo);
        parrafo.setSpacingAfter(4);
        if (datos.descripcion() != null) {
            Paragraph descripcion = new Paragraph(datos.descripcion(), fuenteSuave);
            descripcion.setSpacingAfter(10);
            parrafo.add(descripcion);
        } else {
            parrafo.setSpacingAfter(10);
        }
        return parrafo;
    }

    // --- Indicadores --------------------------------------------------------------

    private PdfPTable indicadores(ReporteDetalle datos, ZoneId zona) {
        List<IndicadorReporte> lista = datos.indicadores();
        int columnas = Math.min(Math.max(lista.size(), 1), 4);
        PdfPTable tabla = new PdfPTable(columnas);
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(14);
        for (IndicadorReporte indicador : lista) {
            PdfPCell celda = new PdfPCell();
            celda.setBackgroundColor(FONDO_CABECERA);
            celda.setBorderColor(Color.WHITE);
            celda.setBorderWidth(2);
            celda.setPadding(8);
            celda.addElement(new Paragraph(indicador.etiqueta().toUpperCase(Locale.ROOT), fuenteEtiqueta));
            celda.addElement(new Paragraph(formatoValor(indicador.valor(), indicador.tipo(), zona), fuenteIndicadorValor));
            if (indicador.detalle() != null) {
                celda.addElement(new Paragraph(indicador.detalle(), fuenteSuave));
            }
            tabla.addCell(celda);
        }
        int resto = lista.size() % columnas;
        if (resto != 0) {
            for (int i = resto; i < columnas; i++) {
                PdfPCell vacia = new PdfPCell(new Phrase(""));
                vacia.setBorder(Rectangle.NO_BORDER);
                tabla.addCell(vacia);
            }
        }
        return tabla;
    }

    // --- Secciones --------------------------------------------------------------

    private Paragraph seccionTitulo(String texto) {
        Paragraph parrafo = new Paragraph(texto, fuenteSeccion);
        parrafo.setSpacingBefore(6);
        parrafo.setSpacingAfter(6);
        return parrafo;
    }

    private PdfPTable seccionTabla(SeccionReporte seccion, ZoneId zona) {
        List<ColumnaReporte> columnas = seccion.columnas();
        PdfPTable tabla = new PdfPTable(columnas.size());
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(10);

        for (ColumnaReporte columna : columnas) {
            PdfPCell celda = new PdfPCell(new Phrase(columna.etiqueta(), fuenteEtiqueta));
            celda.setBackgroundColor(FONDO_CABECERA);
            celda.setBorderColor(FONDO_CABECERA);
            celda.setPadding(6);
            celda.setHorizontalAlignment(alineacion(columna.tipo()));
            tabla.addCell(celda);
        }

        if (seccion.filas().isEmpty()) {
            PdfPCell vacia = new PdfPCell(new Phrase(seccion.textoVacio(), fuenteSuave));
            vacia.setColspan(columnas.size());
            vacia.setBorder(Rectangle.BOTTOM);
            vacia.setBorderColorBottom(FONDO_CABECERA);
            vacia.setPadding(6);
            tabla.addCell(vacia);
            return tabla;
        }

        for (Map<String, Object> fila : seccion.filas()) {
            for (ColumnaReporte columna : columnas) {
                Object valor = fila.get(columna.clave());
                PdfPCell celda = new PdfPCell(new Phrase(formatoValor(valor, columna.tipo(), zona), fuenteTexto));
                celda.setBorder(Rectangle.BOTTOM);
                celda.setBorderColorBottom(FONDO_CABECERA);
                celda.setPadding(5);
                celda.setHorizontalAlignment(alineacion(columna.tipo()));
                tabla.addCell(celda);
            }
        }

        if (seccion.totales() != null && !seccion.totales().isEmpty()) {
            for (int i = 0; i < columnas.size(); i++) {
                ColumnaReporte columna = columnas.get(i);
                String texto = i == 0 ? "Total" : formatoValor(seccion.totales().get(columna.clave()), columna.tipo(), zona);
                PdfPCell celda = new PdfPCell(new Phrase(texto, fuenteNegrita));
                celda.setBorder(Rectangle.TOP);
                celda.setBorderColorTop(GRIS);
                celda.setPadding(5);
                celda.setHorizontalAlignment(i == 0 ? Element.ALIGN_LEFT : alineacion(columna.tipo()));
                tabla.addCell(celda);
            }
        }
        return tabla;
    }

    // --- Pie --------------------------------------------------------------

    private Paragraph pie(ReporteDetalle datos, ZoneId zona) {
        Paragraph parrafo = new Paragraph(
                "Generado por " + datos.generadoPor() + " el "
                        + FORMATO_FECHA_HORA_COMPLETA.format(datos.generadoEn().atZone(zona)),
                fuenteSuave);
        parrafo.setSpacingBefore(18);
        return parrafo;
    }

    // --- Utilidades --------------------------------------------------------------

    private static int alineacion(TipoValor tipo) {
        return (tipo == TipoValor.NUMERO || tipo == TipoValor.MONEDA) ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT;
    }

    private static String formatoValor(Object valor, TipoValor tipo, ZoneId zona) {
        if (valor == null) {
            return "—";
        }
        return switch (tipo) {
            case MONEDA -> "S/ " + numero(valor).setScale(2, RoundingMode.HALF_UP).toPlainString();
            case NUMERO -> valor instanceof BigDecimal decimal ? decimal.toPlainString() : valor.toString();
            case FECHA -> valor instanceof Instant instante
                    ? FORMATO_FECHA_HORA.format(instante.atZone(zona == null ? ZoneId.systemDefault() : zona))
                    : valor instanceof LocalDate fecha ? FORMATO_FECHA.format(fecha) : valor.toString();
            case TEXTO, ETIQUETA -> valor.toString();
        };
    }

    private static BigDecimal numero(Object valor) {
        return valor instanceof BigDecimal decimal ? decimal : new BigDecimal(valor.toString());
    }

    private static Font fuente(String nombre, float tamano, Color color) {
        return FontFactory.getFont(nombre, BaseFont.WINANSI, tamano, Font.NORMAL, color);
    }

    private static byte[] cargarLogo() {
        try (InputStream entrada = PlantillaPdf.class.getResourceAsStream(RUTA_LOGO)) {
            if (entrada == null) {
                throw new IllegalStateException("Falta el logo de la clínica en " + RUTA_LOGO + ".");
            }
            return entrada.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer el logo de la clínica.", e);
        }
    }
}
