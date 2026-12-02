package mymind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;

/** HU2 · Registrar el estado de ánimo. */
class Hu2AnimoTest extends BaseTest {

    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @BeforeEach
    void entrar() {
        iniciarSesionValida();
        abrir("/mood");
    }

    private void registrar(String clave) {
        click(By.id("mood-" + clave));
        enviar(By.id("btn-save-mood"));
    }

    private List<String> etiquetas() {
        return elementos("#mood-table .mood-label").stream()
                .map(e -> e.getText().trim()).collect(Collectors.toList());
    }

    // ------------------------------------------------------------------ camino feliz

    @Test
    @Tag("feliz")
    @DisplayName("HU2 · Camino feliz: registrar 'feliz' guarda fecha y hora automáticas y queda en el historial")
    void hu2CaminoFeliz() {
        registrar("feliz");
        assertTrue(mensajeExito().contains("Estado de ánimo registrado"));

        List<WebElement> filas = elementos("#mood-table .mood-row");
        assertEquals(1, filas.size());
        assertEquals("Feliz", filas.get(0).findElement(By.cssSelector(".mood-label")).getText().trim());

        // Fecha y hora automáticas y correctas (tolerancia de 2 minutos)
        String marca = filas.get(0).findElement(By.cssSelector(".mood-datetime")).getText().trim();
        LocalDateTime registro = LocalDateTime.parse(marca, FORMATO);
        long segundos = Math.abs(Duration.between(registro, LocalDateTime.now()).getSeconds());
        assertTrue(segundos < 120, "Fecha/hora registrada incorrecta: " + marca);

        // Consulta de registros anteriores: sigue ahí tras recargar y tras una sesión nueva
        cerrarSesion();
        iniciarSesionValida();
        abrir("/mood");
        assertEquals(List.of("Feliz"), etiquetas());
    }

    // -------------------------------------------------------------------- negativas

    @Test
    @Tag("negativa")
    @DisplayName("HU2 · Negativa: no se registra un estado sin haber seleccionado una emoción")
    void hu2NegativaSinSeleccion() {
        enviar(By.id("btn-save-mood"));

        assertTrue(mensajeError().contains("Selecciona un estado de ánimo"));
        assertFalse(existe(By.id("msg-success")));
        assertTrue(existe(By.id("mood-empty")), "No debe haberse creado ningún registro");
    }

    @Test
    @Tag("negativa")
    @DisplayName("HU2 · Negativa: un valor fuera de feliz/triste/enojado (formulario manipulado) se rechaza")
    void hu2NegativaValorManipulado() {
        ((JavascriptExecutor) driver).executeScript(
                "var r = document.getElementById('mood-feliz'); r.value = 'furioso'; r.checked = true;");
        enviar(By.id("btn-save-mood"));

        assertTrue(mensajeError().contains("inválido"));
        assertTrue(existe(By.id("mood-empty")));
    }

    @Test
    @Tag("negativa")
    @DisplayName("HU2 · Negativa: si falla la BD se informa al usuario y el registro NO aparece como guardado")
    void hu2NegativaFalloBd() {
        simularFalloBd(true);
        registrar("triste");

        assertTrue(mensajeError().contains("No se pudo guardar el registro"));
        assertFalse(existe(By.id("msg-success")), "No debe mostrarse como guardado");
        assertEquals(0, elementos("#mood-table .mood-row").size());

        simularFalloBd(false);
        abrir("/mood");
        assertTrue(existe(By.id("mood-empty")), "Nada se guardó realmente");
    }

    // ----------------------------------------------------------------------- límites

    @Test
    @Tag("limites")
    @DisplayName("HU2 · Límites: varios registros el mismo día (incluidas repeticiones), el más reciente primero")
    void hu2LimitesVariosRegistrosMismoDia() {
        registrar("feliz");
        registrar("triste");
        registrar("enojado");
        registrar("feliz"); // repetir la misma emoción también es válido

        assertEquals(List.of("Feliz", "Enojado", "Triste", "Feliz"), etiquetas());

        String hoy = LocalDate.now().toString();
        for (WebElement celda : elementos("#mood-table .mood-datetime")) {
            String fecha = celda.getText().trim().substring(0, 10);
            // tolerancia por si la prueba cruza la medianoche
            assertTrue(fecha.equals(hoy) || fecha.equals(LocalDate.now().toString()),
                    "Fecha incorrecta en el historial: " + fecha);
        }
    }
}
