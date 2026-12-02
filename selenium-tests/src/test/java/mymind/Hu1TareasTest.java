package mymind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WindowType;

/** HU1 · Gestionar tareas personales (CRUD completo sobre la vista de tareas). */
class Hu1TareasTest extends BaseTest {

    @BeforeEach
    void entrar() {
        iniciarSesionValida();
    }

    private By fila(String nombre) {
        return By.xpath("//tr[contains(@class,'task-row')][td[contains(@class,'task-name')]"
                + "[normalize-space(.)='" + nombre + "']]");
    }

    private int cuantas(String nombre) {
        return driver.findElements(fila(nombre)).size();
    }

    private String estado(String nombre) {
        return driver.findElement(fila(nombre)).findElement(By.cssSelector(".task-status")).getText().trim();
    }

    // ------------------------------------------------------------------ camino feliz

    @Test
    @Tag("feliz")
    @DisplayName("HU1 · Camino feliz (CRUD): crear, leer, completar, persistir y eliminar una tarea")
    void hu1CaminoFelizCrud() {
        // CREATE: aparece inmediatamente en la lista
        crearTarea("Estudiar Selenium", "2030-05-10");
        assertTrue(mensajeExito().contains("Tarea creada"));

        // READ
        assertEquals(1, cuantas("Estudiar Selenium"));
        assertEquals("pendiente", estado("Estudiar Selenium"));
        assertEquals("2030-05-10",
                driver.findElement(fila("Estudiar Selenium")).findElement(By.cssSelector(".task-date")).getText().trim());

        // UPDATE: marcar como completada
        enviarDentro(fila("Estudiar Selenium"), ".btn-complete");
        assertTrue(mensajeExito().contains("Tarea completada"));
        assertEquals("completada", estado("Estudiar Selenium"));
        assertFalse(driver.findElement(fila("Estudiar Selenium")).findElements(By.cssSelector(".btn-complete")).size() > 0,
                "Una tarea completada ya no ofrece el botón Completar");

        // Persistencia: cerrar sesión y volver a entrar (sesión nueva) conserva la tarea
        cerrarSesion();
        iniciarSesionValida();
        abrir("/tasks");
        assertEquals(1, cuantas("Estudiar Selenium"));
        assertEquals("completada", estado("Estudiar Selenium"));

        // DELETE
        enviarDentro(fila("Estudiar Selenium"), ".btn-delete");
        assertTrue(mensajeExito().contains("Tarea eliminada"));
        assertEquals(0, cuantas("Estudiar Selenium"));
        assertTrue(existe(By.id("tasks-empty")));
    }

    // -------------------------------------------------------------------- negativas

    @Test
    @Tag("negativa")
    @DisplayName("HU1 · Negativa: se rechaza una tarea con nombre vacío o solo espacios")
    void hu1NegativaNombreVacio() {
        crearTarea("", "2030-05-10");
        assertTrue(mensajeError().contains("no puede estar vacío"));

        crearTarea("     ", "2030-05-10");
        assertTrue(mensajeError().contains("no puede estar vacío"));

        assertTrue(existe(By.id("tasks-empty")), "No debe haberse creado ninguna tarea");
    }

    @Test
    @Tag("negativa")
    @DisplayName("HU1 · Negativa: no se crea una tarea duplicada (mismo nombre y estado)")
    void hu1NegativaDuplicado() {
        crearTarea("Pagar la luz", "2030-05-10");
        assertTrue(mensajeExito().contains("Tarea creada"));

        crearTarea("Pagar la luz", "2030-05-10");
        assertTrue(mensajeError().contains("Ya existe"));
        assertEquals(1, cuantas("Pagar la luz"));

        // Mismo nombre con otra capitalización también es duplicado
        crearTarea("PAGAR LA LUZ", "2030-05-10");
        assertTrue(mensajeError().contains("Ya existe"));
        assertEquals(1, driver.findElements(By.cssSelector(".task-row")).size());
    }

    @Test
    @Tag("negativa")
    @DisplayName("HU1 · Negativa: eliminar una tarea que ya no existe informa el error sin romper la app")
    void hu1NegativaEliminarInexistente() {
        crearTarea("Tarea fantasma", "2030-05-10");
        crearTarea("Tarea que sobrevive", "2030-05-10");
        abrir("/tasks");

        // Esta pestaña queda con la lista "vieja" cargada
        String pestanaVieja = driver.getWindowHandle();

        // En otra pestaña se elimina la tarea
        driver.switchTo().newWindow(WindowType.TAB);
        abrir("/tasks");
        enviarDentro(fila("Tarea fantasma"), ".btn-delete");
        assertEquals(0, cuantas("Tarea fantasma"));
        driver.close();

        // De vuelta en la pestaña vieja se intenta borrar la que ya no existe
        driver.switchTo().window(pestanaVieja);
        enviarDentro(fila("Tarea fantasma"), ".btn-delete");

        assertTrue(mensajeError().contains("La tarea no existe"));
        assertEquals(1, cuantas("Tarea que sobrevive"), "Las demás tareas se conservan");
        assertTrue(existe(By.id("main-nav")), "La aplicación sigue funcionando");
    }

    @Test
    @Tag("negativa")
    @DisplayName("HU1 · Negativa: si falla la BD al modificar, se avisa y no se pierden las tareas")
    void hu1NegativaFalloBdAlModificar() {
        crearTarea("Tarea A", "2030-05-10");
        crearTarea("Tarea B", "2030-05-11");
        abrir("/tasks");

        simularFalloBd(true);
        enviarDentro(fila("Tarea A"), ".btn-complete");

        assertTrue(mensajeError().contains("No se pudo modificar la tarea"));
        assertTrue(existe(By.id("main-nav")), "La aplicación no se cierra ni queda inutilizable");
        assertFalse(existe(By.id("msg-success")), "No debe anunciarse éxito");

        simularFalloBd(false);
        abrir("/tasks");
        assertEquals(1, cuantas("Tarea A"));
        assertEquals(1, cuantas("Tarea B"));
        assertEquals("pendiente", estado("Tarea A"), "El cambio fallido no debe haberse aplicado");
    }

    // ----------------------------------------------------------------------- límites

    @Test
    @Tag("limites")
    @DisplayName("HU1 · Límites: nombre de 1 y 100 caracteres se acepta; de 101 se rechaza")
    void hu1LimitesLongitudNombre() {
        String uno = "x";
        String cien = "a".repeat(100);
        String cientoUno = "b".repeat(101);

        crearTarea(uno, "2030-05-10");
        assertTrue(mensajeExito().contains("Tarea creada"));
        crearTarea(cien, "2030-05-10");
        assertTrue(mensajeExito().contains("Tarea creada"));
        assertEquals(1, cuantas(cien));

        crearTarea(cientoUno, "2030-05-10");
        assertTrue(mensajeError().contains("100 caracteres"));
        assertEquals(0, cuantas(cientoUno));
        assertEquals(2, driver.findElements(By.cssSelector(".task-row")).size());
    }

    @Test
    @Tag("limites")
    @DisplayName("HU1 · Límites: fecha límite 29-feb en año bisiesto se acepta; en año no bisiesto o inexistente se rechaza")
    void hu1LimitesFechas() {
        crearTarea("Bisiesto", "2028-02-29");
        assertTrue(mensajeExito().contains("Tarea creada"));

        for (String invalida : new String[] { "2027-02-29", "2026-02-30", "2026-13-01", "10/05/2030", "abc" }) {
            crearTarea("Fecha " + invalida.replace("/", "-"), invalida);
            assertTrue(mensajeError().contains("Fecha inválida"), "Debió rechazar la fecha " + invalida);
        }
        assertEquals(1, driver.findElements(By.cssSelector(".task-row")).size());
    }
}
