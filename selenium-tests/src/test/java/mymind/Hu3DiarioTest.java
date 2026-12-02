package mymind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

/** HU3 · Escribir entradas en el diario (crear, leer y editar). */
class Hu3DiarioTest extends BaseTest {

    @BeforeEach
    void entrar() {
        iniciarSesionValida();
    }

    private By enlace(String titulo) {
        return By.xpath("//a[contains(@class,'entry-link')][normalize-space(.)='" + titulo + "']");
    }

    private int entradasListadas() {
        return elementos("#journal-table .journal-row").size();
    }

    private void guardarConValores(String fecha, String titulo, String contenido) {
        abrir("/journal");
        escribir(By.id("entry-date"), fecha);
        escribirRapido(By.id("entry-title"), titulo);
        escribirRapido(By.id("entry-content"), contenido);
        enviar(By.id("btn-save-entry"));
    }

    // ------------------------------------------------------------------ camino feliz

    @Test
    @Tag("feliz")
    @DisplayName("HU3 · Camino feliz (crear, leer, editar): la entrada se guarda, se lista, se edita y persiste")
    void hu3CaminoFelizCrearYEditar() {
        // CREATE
        crearEntrada("2030-06-15", "Un buen día", "Hoy aprendí a automatizar pruebas.");
        assertTrue(mensajeExito().contains("Entrada guardada"));

        // READ: aparece en la lista con su fecha
        assertEquals(1, entradasListadas());
        assertTrue(existe(enlace("Un buen día")));
        assertEquals("2030-06-15", texto(By.cssSelector("#journal-table .entry-date")));

        // UPDATE: abrirla, comprobar que se precarga, cambiarla y guardar
        enviar(enlace("Un buen día"));
        assertEquals("Editando entrada", texto(By.id("form-mode")));
        assertEquals("Un buen día", esperarVisible(By.id("entry-title")).getAttribute("value"));
        assertEquals("Hoy aprendí a automatizar pruebas.", esperarVisible(By.id("entry-content")).getAttribute("value"));

        escribir(By.id("entry-title"), "Un día genial");
        escribir(By.id("entry-content"), "Hoy también aprendí a escribir pruebas negativas.");
        enviar(By.id("btn-save-entry"));

        assertTrue(mensajeExito().contains("Entrada guardada"));
        assertEquals(1, entradasListadas(), "Editar no debe duplicar la entrada");
        assertTrue(existe(enlace("Un día genial")));
        assertFalse(existe(enlace("Un buen día")));

        // Persiste tras cerrar y volver a abrir sesión
        cerrarSesion();
        iniciarSesionValida();
        abrir("/journal");
        enviar(enlace("Un día genial"));
        assertEquals("Hoy también aprendí a escribir pruebas negativas.",
                esperarVisible(By.id("entry-content")).getAttribute("value"));
    }

    // -------------------------------------------------------------------- negativas

    @Test
    @Tag("negativa")
    @DisplayName("HU3 · Negativa: se rechaza guardar sin título (y se conserva lo escrito)")
    void hu3NegativaSinTitulo() {
        crearEntrada("2030-06-15", "", "Contenido sin título");

        assertTrue(mensajeError().contains("título es obligatorio"));
        assertFalse(existe(By.id("msg-success")));
        assertTrue(existe(By.id("journal-empty")), "No debe guardarse la entrada");
        assertEquals("Contenido sin título", esperarVisible(By.id("entry-content")).getAttribute("value"));
    }

    @Test
    @Tag("negativa")
    @DisplayName("HU3 · Negativa: se rechaza guardar con contenido vacío o solo espacios")
    void hu3NegativaSinContenido() {
        crearEntrada("2030-06-15", "Título sin contenido", "");
        assertTrue(mensajeError().contains("contenido no puede estar vacío"));

        crearEntrada("2030-06-15", "Título sin contenido", "     ");
        assertTrue(mensajeError().contains("contenido no puede estar vacío"));

        assertTrue(existe(By.id("journal-empty")));
    }

    @Test
    @Tag("negativa")
    @DisplayName("HU3 · Negativa: no se permite una fecha inválida")
    void hu3NegativaFechaInvalida() {
        for (String invalida : new String[] { "2026-02-30", "2026-13-01", "31/12/2026", "ayer", "" }) {
            crearEntrada(invalida, "Título", "Contenido");
            assertTrue(mensajeError().contains("Fecha inválida"), "Debió rechazar la fecha '" + invalida + "'");
        }
        assertTrue(existe(By.id("journal-empty")));
    }

    @Test
    @Tag("negativa")
    @DisplayName("HU3 · Negativa: si falla la BD al guardar, se muestra error y la entrada NO aparece guardada")
    void hu3NegativaFalloBd() {
        abrir("/journal");
        simularFalloBd(true);

        escribir(By.id("entry-date"), "2030-06-15");
        escribir(By.id("entry-title"), "No debería guardarse");
        escribir(By.id("entry-content"), "Contenido");
        enviar(By.id("btn-save-entry"));

        assertTrue(mensajeError().contains("No se pudo guardar la entrada"));
        assertFalse(existe(By.id("msg-success")), "No debe mostrarse como guardada");
        assertFalse(existe(enlace("No debería guardarse")));

        simularFalloBd(false);
        abrir("/journal");
        assertTrue(existe(By.id("journal-empty")), "Nada se guardó realmente");
    }

    // ----------------------------------------------------------------------- límites

    @Test
    @Tag("limites")
    @DisplayName("HU3 · Límites: título de 100 y contenido de 2000 caracteres se aceptan; 101 y 2001 se rechazan")
    void hu3LimitesLongitudes() {
        String titulo100 = "T".repeat(100);
        guardarConValores("2030-06-15", titulo100, "C".repeat(2000));
        assertTrue(mensajeExito().contains("Entrada guardada"));
        assertEquals(1, entradasListadas());

        guardarConValores("2030-06-15", "T".repeat(101), "contenido");
        assertTrue(mensajeError().contains("100 caracteres"));

        guardarConValores("2030-06-15", "Contenido largo", "C".repeat(2001));
        assertTrue(mensajeError().contains("2000 caracteres"));

        abrir("/journal");
        assertEquals(1, entradasListadas(), "Las entradas fuera de límite no se guardan");
    }

    @Test
    @Tag("limites")
    @DisplayName("HU3 · Límites: fechas extremas (1900-01-01, 2100-12-31, 29-feb bisiesto) sí; 1899-12-31, 2101-01-01, 29-feb no bisiesto no")
    void hu3LimitesFechas() {
        int esperadas = 0;
        for (String valida : new String[] { "1900-01-01", "2100-12-31", "2028-02-29" }) {
            crearEntrada(valida, "Entrada " + valida, "Contenido");
            assertTrue(mensajeExito().contains("Entrada guardada"), "Debió aceptar " + valida);
            esperadas++;
        }
        for (String invalida : new String[] { "1899-12-31", "2101-01-01", "2027-02-29" }) {
            crearEntrada(invalida, "Entrada " + invalida, "Contenido");
            assertTrue(mensajeError().contains("Fecha inválida"), "Debió rechazar " + invalida);
        }
        abrir("/journal");
        assertEquals(esperadas, entradasListadas());
    }
}
