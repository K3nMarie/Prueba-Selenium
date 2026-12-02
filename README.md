# MyMind Web + Pruebas Selenium (Java / JUnit 5)

La app MyMind original es de escritorio (Java Swing + SQLite) y **no tiene login**, así que
Selenium no puede controlarla. Este proyecto es una **versión web** de MyMind que implementa las
5 historias de usuario (con sus criterios de aceptación y rechazo) más un login, y una suite de
**38 pruebas Selenium** sobre ella.

```
MyMindWeb/
├── app/                  Aplicación web (Flask + SQLite, mismo esquema que mymind.db + tabla users)
├── selenium-tests/       Proyecto Maven con las pruebas (Selenium 4.52 + JUnit 5)
├── iniciar-app.sh / .bat Arranca la app en modo de pruebas
└── requirements.txt
```

## 1. Requisitos
- Python 3.10+ (para la app), JDK 17+ y Maven 3.9+ (para las pruebas), Google Chrome instalado.
- Selenium Manager (incluido en Selenium 4) descarga el chromedriver solo; necesita internet la primera vez.

## 2. Ejecutar
**Terminal 1 – la app** (déjala corriendo):
```
./iniciar-app.sh          # Linux/macOS      |      iniciar-app.bat   # Windows
```
Queda en http://localhost:5000. Usuario de prueba: **estudiante** / **MyMind2026!**

**Terminal 2 – las pruebas:**
```
cd selenium-tests
mvn test                                  # las 38 pruebas (Chrome sin ventana)
mvn test -Dmymind.headless=false          # viendo el navegador
mvn test -Dgroups=feliz                   # solo caminos felices (o: negativa, limites)
mvn test -Dtest=Hu1TareasTest             # una sola historia
mvn test -Dmymind.baseUrl=http://localhost:8080 -Dmymind.user=otro -Dmymind.pass=clave
```
> La app **debe** iniciarse con `MYMIND_TEST_MODE=1` (lo hacen los scripts). Eso habilita dos
> endpoints solo para pruebas: `/__test__/reset` (vacía tareas, ánimos y diario antes de cada prueba)
> y `/__test__/db-fail/on|off` (simula la caída de la base de datos, necesario para probar los
> criterios "si falla la conexión a la base de datos…"). Sin esa variable no existen.

## 3. Qué cubre
- **Login:** camino feliz, credenciales incorrectas / inyección SQL / campos vacíos / rutas protegidas, y límites de longitud.
- **CRUD:** completo sobre **Tareas** (crear, leer, completar, eliminar) y sobre **Diario** (crear, leer, editar).
- **5 historias × 3 tipos de prueba** (feliz, negativa, límites). Cada prueba lleva `@Tag` para filtrarlas.

| Clase | Tipo | Método | Qué verifica |
|---|---|---|---|
| `Hu1TareasTest` | ✅ Camino feliz | `hu1CaminoFelizCrud` | crear, leer, completar, persistir y eliminar una tarea |
| `Hu1TareasTest` | ❌ Negativa | `hu1NegativaNombreVacio` | se rechaza una tarea con nombre vacío o solo espacios |
| `Hu1TareasTest` | ❌ Negativa | `hu1NegativaDuplicado` | no se crea una tarea duplicada (mismo nombre y estado) |
| `Hu1TareasTest` | ❌ Negativa | `hu1NegativaEliminarInexistente` | eliminar una tarea que ya no existe informa el error sin romper la app |
| `Hu1TareasTest` | ❌ Negativa | `hu1NegativaFalloBdAlModificar` | si falla la BD al modificar, se avisa y no se pierden las tareas |
| `Hu1TareasTest` | 📏 Límites | `hu1LimitesLongitudNombre` | nombre de 1 y 100 caracteres se acepta; de 101 se rechaza |
| `Hu1TareasTest` | 📏 Límites | `hu1LimitesFechas` | fecha límite 29-feb en año bisiesto se acepta; en año no bisiesto o inexistente se rechaza |
| `Hu2AnimoTest` | ✅ Camino feliz | `hu2CaminoFeliz` | registrar 'feliz' guarda fecha y hora automáticas y queda en el historial |
| `Hu2AnimoTest` | ❌ Negativa | `hu2NegativaSinSeleccion` | no se registra un estado sin haber seleccionado una emoción |
| `Hu2AnimoTest` | ❌ Negativa | `hu2NegativaValorManipulado` | un valor fuera de feliz/triste/enojado (formulario manipulado) se rechaza |
| `Hu2AnimoTest` | ❌ Negativa | `hu2NegativaFalloBd` | si falla la BD se informa al usuario y el registro NO aparece como guardado |
| `Hu2AnimoTest` | 📏 Límites | `hu2LimitesVariosRegistrosMismoDia` | varios registros el mismo día (incluidas repeticiones), el más reciente primero |
| `Hu3DiarioTest` | ✅ Camino feliz | `hu3CaminoFelizCrearYEditar` | la entrada se guarda, se lista, se edita y persiste |
| `Hu3DiarioTest` | ❌ Negativa | `hu3NegativaSinTitulo` | se rechaza guardar sin título (y se conserva lo escrito) |
| `Hu3DiarioTest` | ❌ Negativa | `hu3NegativaSinContenido` | se rechaza guardar con contenido vacío o solo espacios |
| `Hu3DiarioTest` | ❌ Negativa | `hu3NegativaFechaInvalida` | no se permite una fecha inválida |
| `Hu3DiarioTest` | ❌ Negativa | `hu3NegativaFalloBd` | si falla la BD al guardar, se muestra error y la entrada NO aparece guardada |
| `Hu3DiarioTest` | 📏 Límites | `hu3LimitesLongitudes` | título de 100 y contenido de 2000 caracteres se aceptan; 101 y 2001 se rechazan |
| `Hu3DiarioTest` | 📏 Límites | `hu3LimitesFechas` | fechas extremas (1900-01-01, 2100-12-31, 29-feb bisiesto) sí; 1899-12-31, 2101-01-01, 29-feb no bisiesto no |
| `Hu4TemporizadorTest` | ✅ Camino feliz | `hu4CaminoFelizPausarReanudarReiniciar` | iniciar, ver el tiempo restante bajar, pausar, reanudar y reiniciar |
| `Hu4TemporizadorTest` | ✅ Camino feliz | `hu4CaminoFelizNotificacionAlFinalizar` | al terminar la sesión se muestra la notificación |
| `Hu4TemporizadorTest` | ❌ Negativa | `hu4NegativaDuracionCeroONegativa` | no se inicia con duración cero o negativa |
| `Hu4TemporizadorTest` | ❌ Negativa | `hu4NegativaCaracteresNoNumericos` | no se admiten caracteres no numéricos como duración |
| `Hu4TemporizadorTest` | ❌ Negativa | `hu4NegativaPausarDosVeces` | pausar dos veces seguidas no altera el estado ni produce errores |
| `Hu4TemporizadorTest` | 📏 Límites | `hu4LimitesDuracionMinimaYNoNegativos` | duración mínima (0:01) termina en 00:00 y nunca cuenta hacia negativos |
| `Hu4TemporizadorTest` | 📏 Límites | `hu4LimitesDuracionMaxima` | 999 min 59 s se acepta; 1000 minutos o 60 segundos se rechazan |
| `Hu5CalendarioTest` | ✅ Camino feliz | `hu5CaminoFelizActividadesAparecenTrasCrearlas` | las actividades creadas aparecen en el calendario, marcadas y al seleccionar el día |
| `Hu5CalendarioTest` | ✅ Camino feliz | `hu5CaminoFelizNavegarMesesYSeleccionarDia` | se puede navegar entre meses y seleccionar un día específico |
| `Hu5CalendarioTest` | ❌ Negativa | `hu5NegativaFechaInvalida` | no se permite seleccionar una fecha inválida |
| `Hu5CalendarioTest` | ❌ Negativa | `hu5NegativaSinActividadesYSinFiltrarOtrasFechas` | sin actividades se muestra un mensaje informativo y no se ven tareas de otra fecha |
| `Hu5CalendarioTest` | ❌ Negativa | `hu5NegativaFalloDeCarga` | si no puede cargarse la información se muestra un error y ningún dato |
| `Hu5CalendarioTest` | 📏 Límites | `hu5LimitesCambioDeAnio` | la navegación cruza el cambio de año (dic 2027 ↔ ene 2028) |
| `Hu5CalendarioTest` | 📏 Límites | `hu5LimitesFinesDeMes` | febrero tiene 29 días en 2028 y 28 en 2027; primer y último día del mes se marcan |
| `LoginTest` | ✅ Camino feliz | `loginCaminoFeliz` | credenciales válidas entran a la app y se puede cerrar sesión |
| `LoginTest` | ❌ Negativa | `loginNegativoCredencialesIncorrectas` | credenciales incorrectas o inyección SQL son rechazadas |
| `LoginTest` | ❌ Negativa | `loginNegativoCamposVacios` | campos vacíos son rechazados |
| `LoginTest` | ❌ Negativa | `loginNegativoRutasProtegidas` | las vistas protegidas redirigen al login si no hay sesión |
| `LoginTest` | 📏 Límites | `loginLimitesLongitud` | usuario de 64 caracteres pasa la validación (65 no); contraseña de 129 no |

## 4. Decisiones de diseño (los límites los definí yo)
Las historias no fijan límites numéricos, pero las pruebas de límites los necesitan. Están en
`app/app.py` (constantes al inicio); si cambias uno, cambia la prueba correspondiente:

| Dato | Límite |
|---|---|
| Nombre de tarea | 1–100 caracteres (se recorta con `strip`; duplicado = mismo nombre sin distinguir mayúsculas y estado "pendiente") |
| Título / contenido de diario | 1–100 / 1–2000 caracteres |
| Fechas | formato `AAAA-MM-DD` estricto, entre 1900-01-01 y 2100-12-31 (valida bisiestos) |
| Temporizador | minutos 0–999, segundos 0–59, total > 0, solo enteros |
| Login | usuario ≤ 64, contraseña ≤ 128 |
| Ánimo | solo feliz / triste / enojado; varios por día permitidos |

Otras decisiones: los formularios llevan `novalidate` para que las validaciones las haga el servidor
y las pruebas vean el mensaje real; los campos de fecha son de texto (los `input type=date` son
frágiles con Selenium); una tarea sin fecha toma la de hoy; el diario permite varias entradas por fecha.

## 5. Qué NO está verificado (léelo antes de entregar)
- **No pude ejecutar Selenium aquí** (sin navegador ni acceso a Maven Central). Lo que sí verifiqué:
  1. El backend con 55 comprobaciones HTTP que reproducen cada criterio de aceptación/rechazo: todas pasan.
  2. La lógica del temporizador (`timer.js`) con 22 comprobaciones en Node y un reloj simulado: todas pasan.
  3. Que las 38 pruebas **compilan** contra las firmas de la API de Selenium/JUnit, sin advertencias.
  4. Que los 41 `By.id` y todos los selectores CSS/XPath existen en el HTML real que sirve la app.
  
  Lo que queda sin comprobar es la ejecución real en Chrome. Si alguna prueba falla por tiempos,
  el primer sospechoso son las esperas del temporizador (`Hu4TemporizadorTest`).
- "Las tareas permanecen tras reiniciar la aplicación" se prueba cerrando e iniciando sesión de nuevo
  (Selenium no puede reiniciar el servidor). Los datos están en SQLite, así que también sobreviven a reiniciarlo.
- La hora del ánimo se compara con la del equipo que corre las pruebas (tolerancia 2 min): app y pruebas
  deben estar en la misma zona horaria.
- Es una app **didáctica**: sin CSRF ni configuración de producción.

## 6. Diferencias con la app Swing original
La versión web sí implementa criterios que el Swing no cumple (el Swing guarda diarios sin título/contenido,
acepta texto libre como ánimo, no evita tareas duplicadas ni tiene pausa en el temporizador). Si tu entrega
exige probar la app Swing original, esas pruebas negativas fallarían contra ella.
#   P r u e b a - S e l e n i u m  
 