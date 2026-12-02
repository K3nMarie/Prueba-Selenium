package mymind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

/** Inicio de sesión (requisito transversal de las pruebas). */
class LoginTest extends BaseTest {

    @Test
    @Tag("feliz")
    @DisplayName("Login · Camino feliz: credenciales válidas entran a la app y se puede cerrar sesión")
    void loginCaminoFeliz() {
        iniciarSesionValida();

        assertUrlTermina("/tasks");
        assertEquals(USER, texto(By.id("current-user")));
        assertTrue(existe(By.id("main-nav")), "Debe verse el menú principal");

        cerrarSesion();
        assertUrlTermina("/login");
        assertTrue(mensajeExito().contains("Sesión cerrada"));
        assertFalse(existe(By.id("current-user")));
    }

    @Test
    @Tag("negativa")
    @DisplayName("Login · Negativa: credenciales incorrectas o inyección SQL son rechazadas")
    void loginNegativoCredencialesIncorrectas() {
        String[][] intentos = {
                { USER, "clave-incorrecta" },
                { "usuario-inexistente", PASS },
                { "' OR '1'='1", "' OR '1'='1" },
        };
        for (String[] intento : intentos) {
            iniciarSesion(intento[0], intento[1]);
            assertTrue(mensajeError().contains("Usuario o contraseña incorrectos"),
                    "Debe rechazar: " + intento[0]);
            assertUrlTermina("/login");
            assertFalse(existe(By.id("current-user")), "No debe haber sesión iniciada");
        }
    }

    @Test
    @Tag("negativa")
    @DisplayName("Login · Negativa: campos vacíos son rechazados")
    void loginNegativoCamposVacios() {
        iniciarSesion("", "");
        assertTrue(mensajeError().contains("obligatorios"));

        iniciarSesion(USER, "");
        assertTrue(mensajeError().contains("obligatorios"));

        iniciarSesion("", PASS);
        assertTrue(mensajeError().contains("obligatorios"));
        assertFalse(existe(By.id("current-user")));
    }

    @Test
    @Tag("negativa")
    @DisplayName("Login · Negativa: las vistas protegidas redirigen al login si no hay sesión")
    void loginNegativoRutasProtegidas() {
        for (String ruta : new String[] { "/tasks", "/mood", "/journal", "/timer", "/calendar" }) {
            abrir(ruta);
            assertUrlTermina("/login");
            assertTrue(mensajeError().contains("Debes iniciar sesión"), "Ruta sin proteger: " + ruta);
        }
    }

    @Test
    @Tag("limites")
    @DisplayName("Login · Límites: usuario de 64 caracteres pasa la validación (65 no); contraseña de 129 no")
    void loginLimitesLongitud() {
        // 64 = máximo permitido: llega a validar credenciales y falla por ser desconocido
        iniciarSesion("u".repeat(64), "x");
        assertTrue(mensajeError().contains("Usuario o contraseña incorrectos"));

        // 65 = excede el máximo
        iniciarSesion("u".repeat(65), "x");
        assertTrue(mensajeError().contains("64 caracteres"));

        // contraseña de 128 pasa la validación de longitud; 129 no
        iniciarSesion(USER, "p".repeat(128));
        assertTrue(mensajeError().contains("Usuario o contraseña incorrectos"));
        iniciarSesion(USER, "p".repeat(129));
        assertTrue(mensajeError().contains("128 caracteres"));
    }
}
