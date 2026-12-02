package mymind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.WebDriverWait;

/** HU4 · Temporizador de concentración (lógica 100 % en el navegador). */
class Hu4TemporizadorTest extends BaseTest {

    private static final By INICIAR = By.id("btn-timer-start");
    private static final By PAUSAR = By.id("btn-timer-pause");
    private static final By REANUDAR = By.id("btn-timer-resume");
    private static final By REINICIAR = By.id("btn-timer-reset");

    @BeforeEach
    void entrar() {
        iniciarSesionValida();
        abrir("/timer");
    }

    private void configurar(String minutos, String segundos) {
        escribir(By.id("timer-minutes"), minutos);
        escribir(By.id("timer-seconds"), segundos);
    }

    private String estado() {
        return driver.findElement(By.id("timer-status")).getAttribute("data-state");
    }

    private String pantalla() {
        return driver.findElement(By.id("timer-display")).getText().trim();
    }

    private static int aSegundos(String mmss) {
        String[] partes = mmss.split(":");
        return Integer.parseInt(partes[0]) * 60 + Integer.parseInt(partes[1]);
    }

    private WebDriverWait espera(int segundos) {
        return new WebDriverWait(driver, Duration.ofSeconds(segundos));
    }

    private void assertRechazada(String minutos, String segundos, String fragmentoMensaje) {
        configurar(minutos, segundos);
        click(INICIAR);
        String mensaje = texto(By.id("timer-error"));
        assertTrue(mensaje.contains(fragmentoMensaje),
                "Con " + minutos + ":" + segundos + " se esperaba '" + fragmentoMensaje + "' pero fue '" + mensaje + "'");
        assertEquals("detenido", estado(), "No debe iniciarse con " + minutos + ":" + segundos);
    }

    // ------------------------------------------------------------------ camino feliz

    @Test
    @Tag("feliz")
    @DisplayName("HU4 · Camino feliz: iniciar, ver el tiempo restante bajar, pausar, reanudar y reiniciar")
    void hu4CaminoFelizPausarReanudarReiniciar() throws Exception {
        configurar("0", "8");
        click(INICIAR);
        assertEquals("corriendo", estado());
        assertTrue(aSegundos(pantalla()) <= 8);

        // El tiempo restante avanza
        espera(5).until(d -> aSegundos(pantalla()) <= 6);

        // Pausa: la cuenta se congela
        click(PAUSAR);
        assertEquals("pausado", estado());
        String congelado = pantalla();
        Thread.sleep(1500);
        assertEquals(congelado, pantalla(), "En pausa el tiempo no debe avanzar");

        // Reanudar: vuelve a bajar
        click(REANUDAR);
        assertEquals("corriendo", estado());
        espera(5).until(d -> aSegundos(pantalla()) < aSegundos(congelado));

        // Reiniciar: vuelve a la duración inicial
        click(REINICIAR);
        assertEquals("detenido", estado());
        assertEquals("00:08", pantalla());
    }

    @Test
    @Tag("feliz")
    @DisplayName("HU4 · Camino feliz: al terminar la sesión se muestra la notificación")
    void hu4CaminoFelizNotificacionAlFinalizar() {
        configurar("0", "3");
        click(INICIAR);
        assertFalse(driver.findElement(By.id("timer-notification")).isDisplayed());

        espera(10).until(d -> estado().equals("finalizado"));

        assertTrue(texto(By.id("timer-notification")).contains("Sesión terminada"));
        assertEquals("00:00", pantalla());
    }

    // -------------------------------------------------------------------- negativas

    @Test
    @Tag("negativa")
    @DisplayName("HU4 · Negativa: no se inicia con duración cero o negativa")
    void hu4NegativaDuracionCeroONegativa() {
        assertRechazada("0", "0", "mayor que cero");
        assertRechazada("-5", "0", "mayor que cero");
        assertRechazada("0", "-1", "mayor que cero");
        assertRechazada("", "", "mayor que cero");
    }

    @Test
    @Tag("negativa")
    @DisplayName("HU4 · Negativa: no se admiten caracteres no numéricos como duración")
    void hu4NegativaCaracteresNoNumericos() {
        for (String valor : List.of("abc", "1.5", "1e3", "5m", "1 2")) {
            assertRechazada(valor, "0", "solo admite números enteros");
        }
        assertRechazada("1", "x", "solo admite números enteros");
    }

    @Test
    @Tag("negativa")
    @DisplayName("HU4 · Negativa: pausar dos veces seguidas no altera el estado ni produce errores")
    void hu4NegativaPausarDosVeces() throws Exception {
        configurar("0", "10");
        click(INICIAR);

        click(PAUSAR);
        String primera = pantalla();
        assertEquals("pausado", estado());

        click(PAUSAR);
        Thread.sleep(1200);
        assertEquals("pausado", estado());
        assertEquals(primera, pantalla());
        assertFalse(driver.findElement(By.id("timer-error")).isDisplayed(), "No debe aparecer ningún error");

        click(REANUDAR); // y la cuenta sigue funcionando
        assertEquals("corriendo", estado());
    }

    // ----------------------------------------------------------------------- límites

    @Test
    @Tag("limites")
    @DisplayName("HU4 · Límites: duración mínima (0:01) termina en 00:00 y nunca cuenta hacia negativos")
    void hu4LimitesDuracionMinimaYNoNegativos() throws Exception {
        configurar("0", "1");
        click(INICIAR);
        assertEquals("corriendo", estado());

        espera(5).until(d -> estado().equals("finalizado"));
        assertEquals("00:00", pantalla());

        Thread.sleep(2000); // si siguiera contando aparecería un valor negativo
        assertEquals("00:00", pantalla());
        assertFalse(pantalla().contains("-"));
        assertEquals("finalizado", estado());
    }

    @Test
    @Tag("limites")
    @DisplayName("HU4 · Límites: 999 min 59 s se acepta; 1000 minutos o 60 segundos se rechazan")
    void hu4LimitesDuracionMaxima() {
        assertRechazada("1000", "0", "el máximo es 999");
        assertRechazada("0", "60", "el máximo es 59");

        configurar("999", "59");
        click(INICIAR);
        assertEquals("corriendo", estado());
        assertTrue(List.of("999:59", "999:58").contains(pantalla()), "Pantalla inicial: " + pantalla());
        assertFalse(driver.findElement(By.id("timer-error")).isDisplayed());
    }
}
