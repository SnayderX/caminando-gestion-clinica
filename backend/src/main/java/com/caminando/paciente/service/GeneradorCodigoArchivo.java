package com.caminando.paciente.service;

import com.caminando.paciente.domain.Paciente;
import com.caminando.paciente.repository.PacienteRepository;
import java.text.Normalizer;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Asigna el codigo de archivo fisico del paciente (reunion con el cliente del
 * 2026-09-04): la etiqueta del folder en la sede de registro.
 *
 * <p>Formato {@code {LETRA}-{CORRELATIVO}}: la primera letra de {@code
 * apellidos} tal como esta escrito (se asume que Recepcion pone primero el
 * paterno), en mayuscula, sin tilde y con la Ñ como letra propia, y la CH
 * y la LL tambien, como en el sistema anterior (2026-12-14 y 2026-12-15;
 * V46 y V48 recodificaron a los existentes), y un
 * correlativo por letra y por sede de registro. Q-1, Q-2... en America y
 * Q-1, Q-2... en Kids son folderes distintos.
 *
 * <p>El codigo se asigna una sola vez, la primera vez que el paciente se
 * guarda con apellidos, y no cambia aunque el apellido se corrija: la
 * etiqueta ya esta pegada al folder. Un paciente sin apellidos queda sin
 * codigo hasta tenerlos.
 *
 * <p>El correlativo se calcula sobre la sede ya bloqueada por {@code
 * SedeRepository.bloquearParaCorrelativo}, igual que el codigo de paciente
 * (ADR-065): dos altas simultaneas en la misma sede reciben numeros
 * distintos. Fuera de esa transaccion no ofrece ninguna garantia; el indice
 * unico de la migracion V21 es la ultima red.
 */
@Component
public class GeneradorCodigoArchivo {

    private final PacienteRepository pacientes;

    public GeneradorCodigoArchivo(PacienteRepository pacientes) {
        this.pacientes = pacientes;
    }

    /**
     * Da codigo al paciente si aun no lo tiene y ya tiene apellidos. Debe
     * llamarse con la sede de registro bloqueada en la transaccion actual.
     *
     * @return si se asigno un codigo en esta llamada
     */
    public boolean asignarSiCorresponde(Paciente paciente) {
        if (paciente.getLetraArchivo() != null) {
            return false;
        }
        String letra = letraDe(paciente.getApellidos());
        if (letra == null) {
            return false;
        }
        int siguiente = pacientes.ultimoNumeroArchivo(paciente.getSedeRegistro().getId(), letra) + 1;
        paciente.asignarCodigoArchivo(letra, siguiente);
        return true;
    }

    /**
     * Letra del folder a partir de los apellidos: la primera, en mayuscula y
     * sin tilde; la Ñ se conserva, «Ch» es la CH y «Ll» la LL. Nula si no hay
     * apellidos.
     */
    public static String letraDe(String apellidos) {
        if (apellidos == null || apellidos.isBlank()) {
            return null;
        }
        String limpio = apellidos.strip();
        if (limpio.length() > 1) {
            String dos = limpio.substring(0, 2).toUpperCase(Locale.ROOT);
            if (dos.equals("CH") || dos.equals("LL")) {
                return dos;
            }
        }
        String primera = limpio.substring(0, 1);
        if (primera.equalsIgnoreCase("ñ")) {
            return "Ñ";
        }
        String sinTilde = Normalizer.normalize(primera, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTilde.toUpperCase(Locale.ROOT);
    }
}
