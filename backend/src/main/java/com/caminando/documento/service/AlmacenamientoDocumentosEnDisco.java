package com.caminando.documento.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Implementacion de {@link AlmacenamientoDocumentos} sobre el sistema de
 * archivos local, la aprobada para esta fase mientras el hosting siga sin
 * decidirse.
 *
 * <p>La referencia es un nombre generado por el sistema, nunca el que subio el
 * usuario: asi un nombre con rutas o caracteres especiales no puede escribir
 * fuera de la carpeta raiz. Del nombre original solo se conserva la extension,
 * y unicamente si es alfanumerica.
 */
@Component
public class AlmacenamientoDocumentosEnDisco implements AlmacenamientoDocumentos {

    /** Extension mas larga que se acepta conservar; evita nombres desmedidos. */
    private static final int MAX_EXTENSION = 10;

    private final Path raiz;

    public AlmacenamientoDocumentosEnDisco(DocumentosProperties propiedades) {
        this.raiz = Path.of(propiedades.raiz()).toAbsolutePath().normalize();
    }

    @Override
    public String guardar(InputStream contenido, String nombreOriginal) {
        String referencia = UUID.randomUUID() + extension(nombreOriginal);
        try {
            Files.createDirectories(raiz);
            Files.copy(contenido, rutaDe(referencia), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar el documento clínico.", e);
        }
        return referencia;
    }

    @Override
    public InputStream leer(String referencia) {
        try {
            return Files.newInputStream(rutaDe(referencia));
        } catch (NoSuchFileException e) {
            throw new ContenidoDocumentoNoDisponibleException(referencia);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer el documento clínico.", e);
        }
    }

    @Override
    public void eliminar(String referencia) {
        try {
            Files.deleteIfExists(rutaDe(referencia));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo eliminar el documento clínico.", e);
        }
    }

    /**
     * Resuelve la referencia dentro de la raiz y comprueba que no se salga de
     * ella. Es una red de seguridad: las referencias las genera esta clase, pero
     * llegan desde la base de datos.
     */
    private Path rutaDe(String referencia) {
        Path ruta = raiz.resolve(referencia).normalize();
        if (!ruta.startsWith(raiz)) {
            throw new IllegalArgumentException("Referencia de documento fuera de la carpeta raíz.");
        }
        return ruta;
    }

    private static String extension(String nombreOriginal) {
        if (nombreOriginal == null) {
            return "";
        }
        int punto = nombreOriginal.lastIndexOf('.');
        if (punto < 0 || punto == nombreOriginal.length() - 1) {
            return "";
        }
        String extension = nombreOriginal.substring(punto + 1).toLowerCase(Locale.ROOT);
        boolean admisible =
                extension.length() <= MAX_EXTENSION && extension.chars().allMatch(Character::isLetterOrDigit);
        return admisible ? "." + extension : "";
    }
}
