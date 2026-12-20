package com.caminando.caja.service;

import com.caminando.caja.web.CierreCajaDetalle;
import com.caminando.caja.web.TotalPorMetodo;
import com.caminando.caja.web.TotalPorTipo;
import com.caminando.pago.web.PagoDetalle;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.ZoneId;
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
 * Dibuja el PDF del cierre de caja con membrete (RF-18, ADR-115) con
 * OpenPDF, en la misma paleta y tipografia que la receta (ADR-101). Es la
 * unica clase de Caja que conoce la libreria.
 *
 * <p>Una hoja A4: membrete con logo, clinica, sede (direccion y telefono si
 * los tiene) y fecha; el arqueo en cuatro cifras grandes; totales por metodo
 * y por concepto; los pagos del dia con su estado; observaciones y quien
 * cerro al pie. Las cifras van a la derecha para que cuadren a ojo.
 */
@Component
public class GeneradorPdfCierre {

    private static final String RUTA_LOGO = "/receta/logo-caminando.jpg";
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-PE"));
    private static final DateTimeFormatter FORMATO_FECHA_HORA =
            DateTimeFormatter.ofPattern("d/MM/yyyy HH:mm", Locale.forLanguageTag("es-PE"));
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final Color TEAL = new Color(11, 93, 99);
    private static final Color GRIS = new Color(75, 102, 99);
    private static final Color FONDO_CABECERA = new Color(223, 238, 238);
    private static final Color ROJO = new Color(153, 27, 27);
    private static final Color VERDE = new Color(21, 128, 61);

    private final Font fuenteClinica = fuente(FontFactory.HELVETICA_BOLD, 18, TEAL);
    private final Font fuenteTitulo = fuente(FontFactory.HELVETICA_BOLD, 14, TEAL);
    private final Font fuenteSeccion = fuente(FontFactory.HELVETICA_BOLD, 11, TEAL);
    private final Font fuenteEtiqueta = fuente(FontFactory.HELVETICA_BOLD, 9, GRIS);
    private final Font fuenteTexto = fuente(FontFactory.HELVETICA, 10, Color.BLACK);
    private final Font fuenteTextoPequeno = fuente(FontFactory.HELVETICA, 8.5f, Color.BLACK);
    private final Font fuenteSuave = fuente(FontFactory.HELVETICA, 9, GRIS);
    private final Font fuenteNegrita = fuente(FontFactory.HELVETICA_BOLD, 10, Color.BLACK);
    private final byte[] logo;

    public GeneradorPdfCierre() {
        this.logo = cargarLogo();
    }

    public byte[] generar(CierreCajaDetalle datos, String clinica, String direccionSede, String telefonoSede, ZoneId zona) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document documento = new Document(PageSize.A4, 48, 48, 40, 48);
        try {
            PdfWriter.getInstance(documento, salida);
            documento.open();
            documento.add(membrete(datos, clinica, direccionSede, telefonoSede));
            documento.add(separador());
            documento.add(titulo("CIERRE DE CAJA"));
            documento.add(arqueo(datos));
            documento.add(seccion("Por método de pago"));
            documento.add(tablaPorMetodo(datos));
            documento.add(seccion("Por concepto"));
            documento.add(tablaPorTipo(datos));
            documento.add(seccion("Pagos del día"));
            documento.add(tablaDePagos(datos, zona));
            if (datos.observaciones() != null) {
                documento.add(parrafo("OBSERVACIONES", datos.observaciones()));
            }
            documento.add(firma(datos, zona));
            documento.close();
        } catch (DocumentException | IOException e) {
            throw new IllegalStateException("No se pudo generar el PDF del cierre de caja.", e);
        }
        return salida.toByteArray();
    }

    private PdfPTable membrete(CierreCajaDetalle datos, String clinica, String direccion, String telefono)
            throws IOException {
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
        celdaTexto.addElement(new Paragraph(clinica, fuenteClinica));
        celdaTexto.addElement(new Paragraph("Sede " + datos.sede().nombre(), fuenteSuave));
        if (direccion != null) {
            celdaTexto.addElement(new Paragraph(direccion, fuenteSuave));
        }
        if (telefono != null) {
            celdaTexto.addElement(new Paragraph("Tel. " + telefono, fuenteSuave));
        }
        String fecha = FORMATO_FECHA.format(datos.fecha());
        celdaTexto.addElement(new Paragraph(
                Character.toUpperCase(fecha.charAt(0)) + fecha.substring(1), fuenteSuave));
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

    private Paragraph titulo(String texto) {
        Paragraph parrafo = new Paragraph(texto, fuenteTitulo);
        parrafo.setSpacingAfter(10);
        return parrafo;
    }

    private Paragraph seccion(String texto) {
        Paragraph parrafo = new Paragraph(texto, fuenteSeccion);
        parrafo.setSpacingBefore(6);
        parrafo.setSpacingAfter(6);
        return parrafo;
    }

    /** Las cuatro cifras del arqueo, grandes, con la diferencia en verde si cuadra o sobra y en rojo si falta. */
    private PdfPTable arqueo(CierreCajaDetalle datos) {
        PdfPTable tabla = new PdfPTable(4);
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(12);
        tabla.addCell(cifra("Total cobrado", datos.totalCobrado(), Color.BLACK));
        tabla.addCell(cifra("Efectivo esperado", datos.efectivoEsperado(), Color.BLACK));
        tabla.addCell(cifra("Efectivo contado", datos.efectivoContado(), Color.BLACK));
        int signo = datos.diferencia().signum();
        String etiqueta = signo == 0 ? "Diferencia · cuadra" : signo < 0 ? "Diferencia · falta" : "Diferencia · sobra";
        // El signo ya lo dice la etiqueta ("falta"/"sobra"); el valor absoluto evita un "-" redundante.
        tabla.addCell(cifra(etiqueta, datos.diferencia().abs(), signo < 0 ? ROJO : VERDE));
        return tabla;
    }

    private PdfPCell cifra(String etiqueta, BigDecimal valor, Color color) {
        PdfPCell celda = new PdfPCell();
        celda.setBackgroundColor(FONDO_CABECERA);
        celda.setBorderColor(Color.WHITE);
        celda.setBorderWidth(2);
        celda.setPadding(8);
        celda.addElement(new Paragraph(etiqueta.toUpperCase(Locale.ROOT), fuenteEtiqueta));
        celda.addElement(new Paragraph(soles(valor), fuente(FontFactory.HELVETICA_BOLD, 16, color)));
        return celda;
    }

    private PdfPTable tablaPorMetodo(CierreCajaDetalle datos) {
        PdfPTable tabla = new PdfPTable(new float[] {4, 1.5f, 2});
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(10);
        cabecera(tabla, "Método", "Pagos", "Monto");
        for (TotalPorMetodo metodo : datos.totales().porMetodo()) {
            tabla.addCell(celdaTexto(metodo.etiqueta(), fuenteTexto, Element.ALIGN_LEFT));
            tabla.addCell(celdaTexto(String.valueOf(metodo.cantidad()), fuenteTexto, Element.ALIGN_RIGHT));
            tabla.addCell(celdaTexto(soles(metodo.monto()), fuenteTexto, Element.ALIGN_RIGHT));
        }
        if (datos.totales().porMetodo().isEmpty()) {
            tabla.addCell(celdaAncha("Sin pagos vigentes ese día.", 3));
        }
        tabla.addCell(celdaTexto("Total", fuenteNegrita, Element.ALIGN_LEFT));
        tabla.addCell(celdaTexto(String.valueOf(datos.totales().cantidadPagos()), fuenteNegrita, Element.ALIGN_RIGHT));
        tabla.addCell(celdaTexto(soles(datos.totales().totalCobrado()), fuenteNegrita, Element.ALIGN_RIGHT));
        return tabla;
    }

    private PdfPTable tablaPorTipo(CierreCajaDetalle datos) {
        PdfPTable tabla = new PdfPTable(new float[] {3, 1.2f, 2, 2, 2});
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(10);
        cabecera(tabla, "Concepto", "Pagos", "Importe original", "Descuento", "Monto");
        for (TotalPorTipo tipo : datos.totales().porTipo()) {
            tabla.addCell(celdaTexto(tipo.etiqueta(), fuenteTexto, Element.ALIGN_LEFT));
            tabla.addCell(celdaTexto(String.valueOf(tipo.cantidad()), fuenteTexto, Element.ALIGN_RIGHT));
            tabla.addCell(celdaTexto(soles(tipo.importeOriginal()), fuenteTexto, Element.ALIGN_RIGHT));
            tabla.addCell(celdaTexto(soles(tipo.descuento()), fuenteTexto, Element.ALIGN_RIGHT));
            tabla.addCell(celdaTexto(soles(tipo.monto()), fuenteTexto, Element.ALIGN_RIGHT));
        }
        if (datos.totales().porTipo().isEmpty()) {
            tabla.addCell(celdaAncha("Sin pagos vigentes ese día.", 5));
        }
        tabla.addCell(celdaTexto("Total", fuenteNegrita, Element.ALIGN_LEFT));
        tabla.addCell(celdaTexto(String.valueOf(datos.totales().cantidadPagos()), fuenteNegrita, Element.ALIGN_RIGHT));
        tabla.addCell(celdaTexto(soles(datos.totales().importeOriginal()), fuenteNegrita, Element.ALIGN_RIGHT));
        tabla.addCell(celdaTexto(soles(datos.totales().descuentos()), fuenteNegrita, Element.ALIGN_RIGHT));
        tabla.addCell(celdaTexto(soles(datos.totales().totalCobrado()), fuenteNegrita, Element.ALIGN_RIGHT));
        if (datos.totales().cantidadAnulados() > 0) {
            PdfPCell nota = celdaAncha(
                    datos.totales().cantidadAnulados() + (datos.totales().cantidadAnulados() == 1 ? " pago anulado" : " pagos anulados")
                            + " ese día por " + soles(datos.totales().montoAnulado()) + ", fuera de los totales.",
                    5);
            tabla.addCell(nota);
        }
        return tabla;
    }

    private PdfPTable tablaDePagos(CierreCajaDetalle datos, ZoneId zona) {
        PdfPTable tabla = new PdfPTable(new float[] {1, 5, 2.2f, 2, 2, 1.8f});
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(10);
        cabecera(tabla, "Hora", "Concepto", "Método", "Descuento", "Monto", "Estado");
        for (PagoDetalle pago : datos.totales().pagos()) {
            Font fuente = pago.estado().name().equals("ANULADO") ? fuente(FontFactory.HELVETICA, 8.5f, GRIS) : fuenteTextoPequeno;
            tabla.addCell(celdaTexto(HORA.format(pago.registradoEn().atZone(zona)), fuente, Element.ALIGN_LEFT));
            tabla.addCell(celdaTexto(pago.concepto(), fuente, Element.ALIGN_LEFT));
            tabla.addCell(celdaTexto(pago.descripcionMetodo(), fuente, Element.ALIGN_LEFT));
            tabla.addCell(celdaTexto(pago.descuento().signum() > 0 ? soles(pago.descuento()) : "—", fuente, Element.ALIGN_RIGHT));
            tabla.addCell(celdaTexto(soles(pago.monto()), fuente, Element.ALIGN_RIGHT));
            tabla.addCell(celdaTexto(pago.estado().etiqueta(), fuente, Element.ALIGN_LEFT));
        }
        if (datos.totales().pagos().isEmpty()) {
            tabla.addCell(celdaAncha("No se registró ningún pago ese día.", 6));
        }
        return tabla;
    }

    private void cabecera(PdfPTable tabla, String... titulos) {
        for (int i = 0; i < titulos.length; i++) {
            PdfPCell celda = new PdfPCell(new Phrase(titulos[i], fuenteEtiqueta));
            celda.setBackgroundColor(FONDO_CABECERA);
            celda.setBorderColor(FONDO_CABECERA);
            celda.setPadding(6);
            // La primera columna (y las de texto) a la izquierda; las cifras, a la derecha.
            boolean cifra = titulos[i].equals("Pagos") || titulos[i].equals("Monto") || titulos[i].equals("Descuento")
                    || titulos[i].equals("Importe original");
            celda.setHorizontalAlignment(cifra ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            tabla.addCell(celda);
        }
    }

    private PdfPCell celdaTexto(String valor, Font fuente, int alineacion) {
        PdfPCell celda = new PdfPCell(new Phrase(valor == null ? "—" : valor, fuente));
        celda.setBorder(Rectangle.BOTTOM);
        celda.setBorderColorBottom(FONDO_CABECERA);
        celda.setPadding(5);
        celda.setHorizontalAlignment(alineacion);
        return celda;
    }

    private PdfPCell celdaAncha(String texto, int columnas) {
        PdfPCell celda = new PdfPCell(new Phrase(texto, fuenteSuave));
        celda.setColspan(columnas);
        celda.setBorder(Rectangle.BOTTOM);
        celda.setBorderColorBottom(FONDO_CABECERA);
        celda.setPadding(6);
        return celda;
    }

    private Paragraph parrafo(String etiqueta, String texto) {
        Paragraph parrafo = new Paragraph();
        parrafo.add(new Phrase(etiqueta + "\n", fuenteEtiqueta));
        parrafo.add(new Phrase(texto, fuenteTexto));
        parrafo.setSpacingBefore(6);
        parrafo.setSpacingAfter(14);
        return parrafo;
    }

    private PdfPTable firma(CierreCajaDetalle datos, ZoneId zona) {
        PdfPTable tabla = new PdfPTable(new float[] {3, 2});
        tabla.setWidthPercentage(100);
        tabla.setSpacingBefore(30);
        PdfPCell vacia = new PdfPCell(new Phrase(""));
        vacia.setBorder(Rectangle.NO_BORDER);
        tabla.addCell(vacia);

        PdfPCell celda = new PdfPCell();
        celda.setBorder(Rectangle.TOP);
        celda.setBorderColorTop(GRIS);
        celda.setPaddingTop(6);
        Paragraph nombre = new Paragraph(datos.cerradoPor(), fuenteTexto);
        nombre.setAlignment(Element.ALIGN_CENTER);
        celda.addElement(nombre);
        Paragraph detalle = new Paragraph(
                "Cierre de caja · " + FORMATO_FECHA_HORA.format(datos.cerradoEn().atZone(zona)), fuenteSuave);
        detalle.setAlignment(Element.ALIGN_CENTER);
        celda.addElement(detalle);
        tabla.addCell(celda);
        return tabla;
    }

    private static String soles(BigDecimal valor) {
        return "S/ " + valor.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    private static Font fuente(String nombre, float tamano, Color color) {
        return FontFactory.getFont(nombre, BaseFont.WINANSI, tamano, Font.NORMAL, color);
    }

    private static byte[] cargarLogo() {
        try (InputStream entrada = GeneradorPdfCierre.class.getResourceAsStream(RUTA_LOGO)) {
            if (entrada == null) {
                throw new IllegalStateException("Falta el logo de la clínica en " + RUTA_LOGO + ".");
            }
            return entrada.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer el logo de la clínica.", e);
        }
    }
}
