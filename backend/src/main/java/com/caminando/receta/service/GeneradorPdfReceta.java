package com.caminando.receta.service;

import com.caminando.receta.domain.LineaReceta;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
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
 * Dibuja el PDF de la receta con membrete (RF-16, ADR-101) con OpenPDF. Es
 * la unica clase que conoce la libreria: el servicio le entrega
 * {@link DatosReceta} y recibe los bytes.
 *
 * <p>Una hoja A4: logo y nombre de la clinica arriba, sede y fecha, datos del
 * paciente (con su edad), diagnostico, tabla de medicamentos, indicaciones,
 * recomendaciones y la firma del especialista al pie. Fuentes estandar del
 * PDF con codificacion WinAnsi, que cubre los acentos y la enie sin
 * incrustar tipografias.
 */
@Component
public class GeneradorPdfReceta {

    private static final String RUTA_LOGO = "/receta/logo-caminando.jpg";
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-PE"));
    private static final Color TEAL = new Color(11, 93, 99);
    private static final Color GRIS = new Color(75, 102, 99);
    private static final Color FONDO_CABECERA = new Color(223, 238, 238);

    private final Font fuenteClinica = fuente(FontFactory.HELVETICA_BOLD, 18, TEAL);
    private final Font fuenteTitulo = fuente(FontFactory.HELVETICA_BOLD, 14, TEAL);
    private final Font fuenteEtiqueta = fuente(FontFactory.HELVETICA_BOLD, 9, GRIS);
    private final Font fuenteTexto = fuente(FontFactory.HELVETICA, 10, Color.BLACK);
    private final Font fuenteSuave = fuente(FontFactory.HELVETICA, 9, GRIS);
    private final byte[] logo;

    public GeneradorPdfReceta() {
        this.logo = cargarLogo();
    }

    public byte[] generar(DatosReceta datos) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document documento = new Document(PageSize.A4, 48, 48, 40, 48);
        try {
            PdfWriter.getInstance(documento, salida);
            documento.open();
            documento.add(membrete(datos));
            documento.add(separador());
            documento.add(titulo());
            documento.add(datosDelPaciente(datos));
            if (datos.diagnostico() != null) {
                documento.add(parrafo("DIAGNÓSTICO", datos.diagnostico(), 14));
            }
            documento.add(tablaDeLineas(datos));
            if (datos.indicaciones() != null) {
                documento.add(parrafo("INDICACIONES GENERALES", datos.indicaciones(), 14));
            }
            if (datos.recomendaciones() != null) {
                documento.add(parrafo("RECOMENDACIONES", datos.recomendaciones(), 14));
            }
            documento.add(firma(datos));
            documento.close();
        } catch (DocumentException | IOException e) {
            throw new IllegalStateException("No se pudo generar el PDF de la receta.", e);
        }
        return salida.toByteArray();
    }

    private PdfPTable membrete(DatosReceta datos) throws IOException {
        PdfPTable tabla = new PdfPTable(new float[] {1, 4});
        tabla.setWidthPercentage(100);

        Image imagen = Image.getInstance(logo);
        imagen.scaleToFit(64, 64);
        PdfPCell celdaLogo = new PdfPCell(imagen, false);
        celdaLogo.setBorder(Rectangle.NO_BORDER);
        celdaLogo.setVerticalAlignment(Element.ALIGN_MIDDLE);
        tabla.addCell(celdaLogo);

        PdfPCell celdaTexto = new PdfPCell();
        celdaTexto.setBorder(Rectangle.NO_BORDER);
        celdaTexto.setVerticalAlignment(Element.ALIGN_MIDDLE);
        celdaTexto.setPaddingLeft(12);
        celdaTexto.addElement(new Paragraph(datos.clinica(), fuenteClinica));
        celdaTexto.addElement(new Paragraph("Sede " + datos.sede(), fuenteSuave));
        // Direccion y telefono de la sede solo si el Administrador los registro (ADR-111).
        if (datos.direccionSede() != null) {
            celdaTexto.addElement(new Paragraph(datos.direccionSede(), fuenteSuave));
        }
        if (datos.telefonoSede() != null) {
            celdaTexto.addElement(new Paragraph("Tel. " + datos.telefonoSede(), fuenteSuave));
        }
        celdaTexto.addElement(new Paragraph(FORMATO_FECHA.format(datos.fecha()), fuenteSuave));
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

    private Paragraph titulo() {
        Paragraph parrafo = new Paragraph("RECETA", fuenteTitulo);
        parrafo.setSpacingAfter(10);
        return parrafo;
    }

    private PdfPTable datosDelPaciente(DatosReceta datos) {
        PdfPTable tabla = new PdfPTable(new float[] {3, 1, 1, 1});
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(14);
        tabla.addCell(dato("Paciente", datos.paciente()));
        tabla.addCell(dato("Código", datos.codigoPaciente()));
        tabla.addCell(dato("DNI", datos.dni() == null ? "—" : datos.dni()));
        tabla.addCell(dato("Edad", datos.edad() == null ? "—" : datos.edad() + " años"));
        return tabla;
    }

    private PdfPCell dato(String etiqueta, String valor) {
        PdfPCell celda = new PdfPCell();
        celda.setBorder(Rectangle.NO_BORDER);
        celda.setPaddingBottom(4);
        celda.addElement(new Paragraph(etiqueta.toUpperCase(Locale.ROOT), fuenteEtiqueta));
        celda.addElement(new Paragraph(valor, fuenteTexto));
        return celda;
    }

    private PdfPTable tablaDeLineas(DatosReceta datos) {
        PdfPTable tabla = new PdfPTable(new float[] {3, 2, 2, 2});
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(14);
        for (String cabecera : new String[] {"Medicamento", "Dosis", "Frecuencia", "Duración"}) {
            PdfPCell celda = new PdfPCell(new Phrase(cabecera, fuenteEtiqueta));
            celda.setBackgroundColor(FONDO_CABECERA);
            celda.setBorderColor(FONDO_CABECERA);
            celda.setPadding(6);
            tabla.addCell(celda);
        }
        for (LineaReceta linea : datos.lineas()) {
            tabla.addCell(celdaLinea(linea.descripcion()));
            tabla.addCell(celdaLinea(linea.getDosis()));
            tabla.addCell(celdaLinea(linea.getFrecuencia()));
            tabla.addCell(celdaLinea(linea.getDuracion()));
        }
        return tabla;
    }

    private PdfPCell celdaLinea(String valor) {
        PdfPCell celda = new PdfPCell(new Phrase(valor == null ? "—" : valor, fuenteTexto));
        celda.setBorder(Rectangle.BOTTOM);
        celda.setBorderColorBottom(FONDO_CABECERA);
        celda.setPadding(6);
        return celda;
    }

    /** Un bloque de texto con su etiqueta encima: diagnostico, indicaciones o recomendaciones. */
    private Paragraph parrafo(String etiqueta, String texto, float espacioDespues) {
        Paragraph parrafo = new Paragraph();
        parrafo.add(new Phrase(etiqueta + "\n", fuenteEtiqueta));
        parrafo.add(new Phrase(texto, fuenteTexto));
        parrafo.setSpacingAfter(espacioDespues);
        return parrafo;
    }

    private PdfPTable firma(DatosReceta datos) {
        PdfPTable tabla = new PdfPTable(new float[] {3, 2});
        tabla.setWidthPercentage(100);
        tabla.setSpacingBefore(36);
        PdfPCell vacia = new PdfPCell(new Phrase(""));
        vacia.setBorder(Rectangle.NO_BORDER);
        tabla.addCell(vacia);

        PdfPCell celda = new PdfPCell();
        celda.setBorder(Rectangle.TOP);
        celda.setBorderColorTop(GRIS);
        celda.setPaddingTop(6);
        celda.setHorizontalAlignment(Element.ALIGN_CENTER);
        Paragraph nombre = new Paragraph(datos.especialista(), fuenteTexto);
        nombre.setAlignment(Element.ALIGN_CENTER);
        celda.addElement(nombre);
        String especialidades = datos.especialidades().isEmpty()
                ? "Especialista"
                : String.join(" · ", datos.especialidades());
        Paragraph detalle = new Paragraph(especialidades, fuenteSuave);
        detalle.setAlignment(Element.ALIGN_CENTER);
        celda.addElement(detalle);
        tabla.addCell(celda);
        return tabla;
    }

    private static Font fuente(String nombre, float tamano, Color color) {
        return FontFactory.getFont(nombre, BaseFont.WINANSI, tamano, Font.NORMAL, color);
    }

    private static byte[] cargarLogo() {
        try (InputStream entrada = GeneradorPdfReceta.class.getResourceAsStream(RUTA_LOGO)) {
            if (entrada == null) {
                throw new IllegalStateException("Falta el logo de la clínica en " + RUTA_LOGO + ".");
            }
            return entrada.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer el logo de la clínica.", e);
        }
    }
}
