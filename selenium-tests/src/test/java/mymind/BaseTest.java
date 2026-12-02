package mymind;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * Base de todas las pruebas: abre/cierra Chrome, deja la base de datos limpia
 * y ofrece utilidades de espera, escritura y navegación.
 *
 * Propiedades (-D): mymind.baseUrl, mymind.user, mymind.pass, mymind.headless
 */
public abstract class BaseTest {

    protected static final String BASE_URL = System.getProperty("mymind.baseUrl", "http://localhost:5000");
    protected static final String USER = System.getProperty("mymind.user", "estudiante");
    protected static final String PASS = System.getProperty("mymind.pass", "MyMind2026!");

    private static final HttpClient HTTP = HttpClient.newHttpClient();

    protected WebDriver driver;
    protected WebDriverWait wait;

    // ------------------------------------------------------------------ ciclo de vida

    @BeforeEach
    void iniciarNavegador() {
        control("/__test__/reset"); // BD de datos vacía y sin fallos simulados

        ChromeOptions options = new ChromeOptions();
        if (Boolean.parseBoolean(System.getProperty("mymind.headless", "true"))) {
            options.addArguments("--headless=new");
        }
        options.addArguments("--window-size=1280,900", "--no-sandbox", "--disable-dev-shm-usage");

        driver = new ChromeDriver(options);
        wait = new WebDriverWait(driver, Duration.ofSeconds(10));
    }

    @AfterEach
    void cerrarNavegador() {
        try {
            control("/__test__/db-fail/off");
        } catch (RuntimeException ignorada) {
            // el servidor pudo haberse detenido; no debe ocultar el resultado de la prueba
        }
        if (driver != null) {
            driver.quit();
        }
    }

    // ------------------------------------------------------------ control del servidor

    /** Llama a los endpoints de soporte (solo existen con MYMIND_TEST_MODE=1). */
    protected static void control(String ruta) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(BASE_URL + ruta)).GET().build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("La ruta " + ruta + " respondió " + response.statusCode()
                        + ". ¿Iniciaste la app con MYMIND_TEST_MODE=1?");
            }
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo contactar " + BASE_URL + ". ¿Está corriendo la app?", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrumpido mientras se llamaba a " + ruta, e);
        }
    }

    /** Simula la caída (true) o recuperación (false) de la conexión a la base de datos. */
    protected void simularFalloBd(boolean activo) {
        control("/__test__/db-fail/" + (activo ? "on" : "off"));
    }

    // ------------------------------------------------------------------- utilidades UI

    protected void abrir(String ruta) {
        driver.get(BASE_URL + ruta);
    }

    protected WebElement esperarVisible(By by) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(by));
    }

    protected boolean existe(By by) {
        return !driver.findElements(by).isEmpty();
    }

    protected String texto(By by) {
        return esperarVisible(by).getText().trim();
    }

    protected void click(By by) {
        wait.until(ExpectedConditions.elementToBeClickable(by)).click();
    }

    /** Borra el campo y escribe el texto (si es vacío, solo lo borra). */
    protected void escribir(By by, String texto) {
        WebElement campo = esperarVisible(by);
        campo.clear();
        if (!texto.isEmpty()) {
            campo.sendKeys(texto);
        }
    }

    /** Asigna el valor por JavaScript: mucho más rápido para textos de miles de caracteres. */
    protected void escribirRapido(By by, String texto) {
        WebElement campo = esperarVisible(by);
        ((JavascriptExecutor) driver).executeScript("arguments[0].value = arguments[1];", campo, texto);
    }

    /** Pulsa un botón que envía un formulario y espera a que la página se recargue. */
    protected void enviar(By boton) {
        WebElement paginaAnterior = driver.findElement(By.tagName("html"));
        click(boton);
        wait.until(ExpectedConditions.stalenessOf(paginaAnterior));
    }

    /** Pulsa un botón (selector CSS) dentro de un contenedor, p. ej. una fila de tabla, y espera la recarga. */
    protected void enviarDentro(By contenedor, String cssBoton) {
        WebElement paginaAnterior = driver.findElement(By.tagName("html"));
        WebElement boton = driver.findElement(contenedor).findElement(By.cssSelector(cssBoton));
        wait.until(ExpectedConditions.elementToBeClickable(boton)).click();
        wait.until(ExpectedConditions.stalenessOf(paginaAnterior));
    }

    protected String mensajeError() {
        return texto(By.id("msg-error"));
    }

    protected String mensajeExito() {
        return texto(By.id("msg-success"));
    }

    protected List<WebElement> elementos(String css) {
        return driver.findElements(By.cssSelector(css));
    }

    // ------------------------------------------------------------------ flujos comunes

    protected void iniciarSesion(String usuario, String clave) {
        abrir("/login");
        escribir(By.id("username"), usuario);
        escribir(By.id("password"), clave);
        enviar(By.id("btn-login"));
    }

    protected void iniciarSesionValida() {
        iniciarSesion(USER, PASS);
        esperarVisible(By.id("current-user"));
    }

    protected void cerrarSesion() {
        enviar(By.id("btn-logout"));
        esperarVisible(By.id("login-form"));
    }

    protected void crearTarea(String nombre, String fecha) {
        abrir("/tasks");
        escribir(By.id("task-name"), nombre);
        escribir(By.id("task-date"), fecha);
        enviar(By.id("btn-add-task"));
    }

    protected void crearEntrada(String fecha, String titulo, String contenido) {
        abrir("/journal");
        escribir(By.id("entry-date"), fecha);
        escribir(By.id("entry-title"), titulo);
        escribir(By.id("entry-content"), contenido);
        enviar(By.id("btn-save-entry"));
    }

    protected void assertUrlTermina(String sufijo) {
        String url = driver.getCurrentUrl();
        assertTrue(url.endsWith(sufijo), "URL esperada con sufijo " + sufijo + " pero fue " + url);
    }
}
