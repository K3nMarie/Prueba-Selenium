package mymind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

/** HU5 · Consultar actividades en el calendario. */
class Hu5CalendarioTest extends BaseTest {

    @BeforeEach
    void entrar() {
        iniciarSesionValida();
    }

    private By dia(String fecha) {
        return By.id("day-" + fecha);
    }

    private void irAFecha(String fecha) {
        abrir("/calendar");
        escribir(By.id("goto-date"), fecha);
        enviar(By.id("btn-goto"));
    }

    private String mesMostrado() {
        return esperarVisible(By.id("month-title")).getAttribute("data-month");
    }

    private boolean tieneActividades(String fecha) {
        return driver.findElement(dia(fecha)).getAttribute("class").contains("has-activities");
    }

    private List<String> actividadesListadas() {
        return elementos("#activity-list .activity").stream()
                .map(e -> e.getText().trim()).collect(Collectors.toList());
    }

    // ------------------------------------------------------------------ camino feliz

    @Test
    @Tag("feliz")
    @DisplayName("HU5 · Camino feliz: las actividades creadas aparecen en el calendario, marcadas y al seleccionar el día")
    void hu5CaminoFelizActividadesAparecenTrasCrearlas() {
        crearTarea("Entregar informe", "2031-03-15");
        crearEntrada("2031-03-20", "Reflexión del mes", "Fue un mes intenso.");

        irAFecha("2031-03-15");

        assertEquals("2031-03", mesMostrado());
        assertEquals("Actividades del 2031-03-15", texto(By.id("selected-day-title")));
        assertEquals(List.of("Tarea: Entregar informe (pendiente)"), actividadesListadas());

        // Identificación visual de los días con actividades
        assertTrue(tieneActividades("2031-03-15"));
        assertTrue(tieneActividades("2031-03-20"));
        assertFalse(tieneActividades("2031-03-16"));
        assertTrue(existe(By.cssSelector("#day-2031-03-15 .dot")), "El día con actividades muestra un marcador");

        // Seleccionar otro día muestra solo lo de ese día
        enviar(dia("2031-03-20"));
        assertEquals(List.of("Diario: Reflexión del mes"), actividadesListadas());
    }

    @Test
    @Tag("feliz")
    @DisplayName("HU5 · Camino feliz: se puede navegar entre meses y seleccionar un día específico")
    void hu5CaminoFelizNavegarMesesYSeleccionarDia() {
        crearTarea("Tarea de abril", "2031-04-02");
        irAFecha("2031-03-10");
        assertEquals("2031-03", mesMostrado());

        enviar(By.id("next-month"));
        assertEquals("2031-04", mesMostrado());
        assertTrue(tieneActividades("2031-04-02"));

        enviar(dia("2031-04-02"));
        assertTrue(actividadesListadas().get(0).contains("Tarea de abril"));
        assertTrue(driver.findElement(dia("2031-04-02")).getAttribute("class").contains("selected"));

        enviar(By.id("prev-month"));
        enviar(By.id("prev-month"));
        assertEquals("2031-02", mesMostrado());
        assertFalse(tieneActividades("2031-02-02"));
    }

    // -------------------------------------------------------------------- negativas

    @Test
    @Tag("negativa")
    @DisplayName("HU5 · Negativa: no se permite seleccionar una fecha inválida")
    void hu5NegativaFechaInvalida() {
        for (String invalida : new String[] { "2026-02-30", "2026-13-01", "31/12/2026", "abc" }) {
            irAFecha(invalida);
            assertTrue(mensajeError().contains("Fecha inválida"), "Debió rechazar " + invalida);
            assertFalse(existe(By.id("day-details")), "No debe mostrar actividades de una fecha inválida");
        }
    }

    @Test
    @Tag("negativa")
    @DisplayName("HU5 · Negativa: sin actividades se muestra un mensaje informativo y no se ven tareas de otra fecha")
    void hu5NegativaSinActividadesYSinFiltrarOtrasFechas() {
        crearTarea("Solo el día 15", "2031-03-15");

        irAFecha("2031-03-16"); // el día siguiente no tiene nada
        assertEquals("No hay actividades para esta fecha.", texto(By.id("no-activities")));
        assertFalse(existe(By.id("activity-list")), "No debe haber una lista vacía sin explicación");
        assertFalse(driver.getPageSource().contains("Solo el día 15"),
                "No deben mostrarse tareas de una fecha distinta");

        irAFecha("2099-01-01"); // mes sin ningún dato
        assertEquals("No hay actividades para esta fecha.", texto(By.id("no-activities")));
    }

    @Test
    @Tag("negativa")
    @DisplayName("HU5 · Negativa: si no puede cargarse la información se muestra un error y ningún dato")
    void hu5NegativaFalloDeCarga() {
        crearTarea("Dato existente", "2031-03-15");

        simularFalloBd(true);
        abrir("/calendar?day=2031-03-15");

        assertTrue(mensajeError().contains("No se pudo cargar la información"));
        assertFalse(existe(By.id("calendar-grid")), "No se debe dibujar un calendario con datos incorrectos");
        assertEquals(0, elementos(".has-activities").size());
        assertEquals(0, elementos(".activity").size());
        assertFalse(driver.getPageSource().contains("Dato existente"));

        simularFalloBd(false);
        abrir("/calendar?day=2031-03-15");
        assertEquals(1, actividadesListadas().size(), "Al recuperarse la BD los datos vuelven");
    }

    // ----------------------------------------------------------------------- límites

    @Test
    @Tag("limites")
    @DisplayName("HU5 · Límites: la navegación cruza el cambio de año (dic 2027 ↔ ene 2028)")
    void hu5LimitesCambioDeAnio() {
        abrir("/calendar?month=2027-12");
        assertEquals("2027-12", mesMostrado());
        assertEquals("Diciembre 2027", texto(By.id("month-title")));

        enviar(By.id("next-month"));
        assertEquals("2028-01", mesMostrado());
        assertEquals("Enero 2028", texto(By.id("month-title")));

        enviar(By.id("prev-month"));
        assertEquals("2027-12", mesMostrado());
    }

    @Test
    @Tag("limites")
    @DisplayName("HU5 · Límites: febrero tiene 29 días en 2028 y 28 en 2027; primer y último día del mes se marcan")
    void hu5LimitesFinesDeMes() {
        abrir("/calendar?month=2028-02");
        assertTrue(existe(dia("2028-02-29")), "2028 es bisiesto");
        abrir("/calendar?month=2027-02");
        assertTrue(existe(dia("2027-02-28")));
        assertFalse(existe(dia("2027-02-29")), "2027 no es bisiesto");

        crearTarea("Primer día", "2031-03-01");
        crearTarea("Último día", "2031-03-31");
        abrir("/calendar?month=2031-03");
        assertTrue(tieneActividades("2031-03-01"));
        assertTrue(tieneActividades("2031-03-31"));
        assertEquals(2, elementos("#calendar-grid a.has-activities").size());

        WebElement ultimo = driver.findElement(dia("2031-03-31"));
        assertEquals("1", ultimo.getAttribute("data-count"));
    }
}
