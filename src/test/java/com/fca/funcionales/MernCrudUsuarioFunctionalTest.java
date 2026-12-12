package com.fca.funcionales;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeDriverService;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * Pruebas funcionales end-to-end con Selenium 4.54.0 para el flujo CRUD
 * de usuarios en https://mern-crud-mpfr.onrender.com/.
 */
public class MernCrudUsuarioFunctionalTest {

    private static final String BASE_URL = "https://mern-crud-mpfr.onrender.com/";
    private static final Duration TIMEOUT = Duration.ofSeconds(90);
    private static final int WARMUP_MAX_INTENTOS = 3;

    private static final By ADD_NEW_BUTTON = By.xpath("//button[normalize-space()='Add New']");
    private static final By TABLE_BODY = By.cssSelector("table.ui.table tbody");
    private static final By LOADING_INDICATORS = By.cssSelector(".ui.loading, .ui.active.loader");
    private static final By MODAL_ACTIVE = By.cssSelector("div.ui.modal.transition.visible.active");
    private static final By MODAL_CLOSE_ICON = By.cssSelector("div.ui.modal.transition.visible.active i.close.icon");
    private static final By MODAL_DIMMER = By.cssSelector("div.ui.page.modals.dimmer.visible.active");

    private static final By NAME_INPUT = By.cssSelector("div.ui.modal.active input[name='name']");
    private static final By EMAIL_INPUT = By.cssSelector("div.ui.modal.active input[name='email']");
    private static final By AGE_INPUT = By.cssSelector("div.ui.modal.active input[name='age']");
    private static final By GENDER_DROPDOWN = By
            .cssSelector("div.ui.modal.active div[role='listbox'].ui.selection.dropdown");
    private static final By ADD_SUBMIT_BUTTON = By.xpath(
            "//div[contains(@class,'ui') and contains(@class,'modal') and contains(@class,'active')]//button[normalize-space()='Add']");
    private static final By SAVE_SUBMIT_BUTTON = By.xpath(
            "//div[contains(@class,'ui') and contains(@class,'modal') and contains(@class,'active')]//button[normalize-space()='Save']");

    private static final By SUCCESS_MESSAGE = By.cssSelector("div.ui.modal.active div.ui.green.success.message");
    private static final By WARNING_MESSAGE = By.cssSelector("div.ui.modal.active div.ui.yellow.warning.message");
    private static final By CONFIRM_DELETE_YES = By.xpath(
            "//div[contains(@class,'ui') and contains(@class,'modal') and contains(@class,'active')]//button[normalize-space()='Yes']");

    private static WebDriver driver;
    private static WebDriverWait wait;
    private List<String> emailsCreadosParaLimpiar;

    @BeforeAll
    static void initDriver() {
        ChromeOptions options = new ChromeOptions();
        if (Boolean.parseBoolean(System.getProperty("headless", "true"))) {
            options.addArguments("--headless=new");
        }
        options.addArguments("--window-size=1366,900");

        driver = crearChromeDriver(options);
        wait = new WebDriverWait(driver, TIMEOUT);
        calentarServidorConReintentos();
    }

    @AfterAll
    static void closeDriver() {
        if (driver != null) {
            driver.quit();
        }
    }

    @BeforeEach
    void setUp() {
        emailsCreadosParaLimpiar = new ArrayList<>();
        driver.get(BASE_URL);
        esperarCargaInicialTabla();
    }

    private static void calentarServidorConReintentos() {
        WebDriverException ultimoError = null;
        for (int intento = 1; intento <= WARMUP_MAX_INTENTOS; intento++) {
            try {
                driver.get(BASE_URL);
                esperarCargaInicialTabla();
                return;
            } catch (WebDriverException e) {
                ultimoError = e;
            }
        }
        throw ultimoError;
    }

    private static void esperarCargaInicialTabla() {
        wait.until(ExpectedConditions.elementToBeClickable(ADD_NEW_BUTTON));
        wait.until(ExpectedConditions.presenceOfElementLocated(TABLE_BODY));
        wait.until(ExpectedConditions.invisibilityOfElementLocated(LOADING_INDICATORS));
        wait.until(d -> Boolean.TRUE.equals(((JavascriptExecutor) d).executeScript(
                "return document.readyState === 'complete' && "
                        + "performance.getEntriesByType('resource').some(e => e.name.includes('/api/users') && e.responseEnd > 0);")));
    }

    @AfterEach
    void tearDown() {
        if (driver != null && emailsCreadosParaLimpiar != null) {
            for (String email : emailsCreadosParaLimpiar) {
                eliminarUsuarioSiExiste(email);
            }
        }
    }

    private static WebDriver crearChromeDriver(ChromeOptions options) {
        try {
            return new ChromeDriver(options);
        } catch (WebDriverException e) {
            Optional<Path> cachedDriver = buscarChromeDriverEnCache();
            if (cachedDriver.isPresent()) {
                ChromeDriverService service = new ChromeDriverService.Builder()
                        .usingDriverExecutable(cachedDriver.get().toFile())
                        .build();
                return new ChromeDriver(service, options);
            }
            throw e;
        }
    }

    private static Optional<Path> buscarChromeDriverEnCache() {
        Path cacheRoot = Paths.get(System.getProperty("user.home"), ".cache", "selenium", "chromedriver");
        if (!Files.isDirectory(cacheRoot)) {
            return Optional.empty();
        }
        try (Stream<Path> stream = Files.walk(cacheRoot, 4)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().equalsIgnoreCase("chromedriver.exe")
                            || p.getFileName().toString().equals("chromedriver"))
                    .max(Comparator.comparing(Path::toString));
        } catch (IOException ignored) {
            return Optional.empty();
        }
    }

    @Test
    void crearUsuarioCaminoFeliz() {
        String sufijo = generarSufijoUnico();
        String nombre = "Usuario Feliz " + sufijo;
        String email = "feliz_" + sufijo + "@correo.com";
        String edad = "26";
        String generoTexto = "Male";
        String generoValor = "m";

        abrirModalAgregarUsuario();
        llenarYEnviarFormularioUsuario(nombre, email, edad, generoTexto, ADD_SUBMIT_BUTTON);

        WebElement alertaExito = wait.until(ExpectedConditions.visibilityOfElementLocated(SUCCESS_MESSAGE));
        assertThat(alertaExito.getText())
                .contains("Nice one!")
                .contains("Successfully added!");

        emailsCreadosParaLimpiar.add(email);
        cerrarModal();

        verificarUsuarioEnTabla(nombre, email, edad, generoValor);
    }

    @Test
    void crearUsuarioConCorreoRepetido() {
        String sufijo = generarSufijoUnico();
        String nombreOriginal = "Usuario Base " + sufijo;
        String nombreRepetido = "Usuario Duplicado " + sufijo;
        String emailRepetido = "dup_" + sufijo + "@correo.com";

        // Precondición: registrar el usuario inicial con ese correo
        crearUsuarioBase(nombreOriginal, emailRepetido, "28", "Male");

        // Intento con correo repetido
        abrirModalAgregarUsuario();
        llenarYEnviarFormularioUsuario(nombreRepetido, emailRepetido, "31", "Female", ADD_SUBMIT_BUTTON);

        WebElement alertaAdvertencia = wait.until(ExpectedConditions.visibilityOfElementLocated(WARNING_MESSAGE));
        assertThat(alertaAdvertencia.getText())
                .contains("Woah!")
                .contains("That email is already taken.");
        assertThat(driver.findElements(SUCCESS_MESSAGE))
                .noneMatch(WebElement::isDisplayed);

        cerrarModal();

        List<WebElement> filasConEseEmail = driver.findElements(filaPorEmail(emailRepetido));
        assertThat(filasConEseEmail).hasSize(1);
        assertThat(filasConEseEmail.get(0).findElements(By.tagName("td")).get(0).getText())
                .isEqualToIgnoringCase(nombreOriginal);
    }

    @Test
    void actualizarUsuarioCaminoFeliz() {
        String sufijo = generarSufijoUnico();
        String nombreInicial = "Usuario Inicial " + sufijo;
        String emailInicial = "upd_" + sufijo + "@correo.com";

        String nombreActualizado = "Usuario Editado " + sufijo;
        String emailActualizado = "edit_" + sufijo + "@correo.com";
        String edadActualizada = "34";
        String generoActualizadoTexto = "Female";
        String generoActualizadoValor = "f";

        // Precondición: crear un usuario de prueba único para editarlo
        crearUsuarioBase(nombreInicial, emailInicial, "24", "Male");

        abrirModalEditarUsuario(emailInicial);
        llenarYEnviarFormularioUsuario(
                nombreActualizado,
                emailActualizado,
                edadActualizada,
                generoActualizadoTexto,
                SAVE_SUBMIT_BUTTON);

        WebElement alertaExito = wait.until(ExpectedConditions.visibilityOfElementLocated(SUCCESS_MESSAGE));
        assertThat(alertaExito.getText())
                .contains("Nice one!")
                .contains("Successfully updated!");

        emailsCreadosParaLimpiar.add(emailActualizado);
        cerrarModal();

        wait.until(ExpectedConditions.numberOfElementsToBe(filaPorEmail(emailInicial), 0));
        verificarUsuarioEnTabla(nombreActualizado, emailActualizado, edadActualizada, generoActualizadoValor);
    }

    @Test
    void actualizarUsuarioConCorreoInvalido() {
        String sufijo = generarSufijoUnico();
        String nombreInicial = "Usuario Valido " + sufijo;
        String emailInicial = "val_" + sufijo + "@correo.com";
        String edadInicial = "27";
        String generoInicialTexto = "Male";
        String generoInicialValor = "m";

        String nombreIntento = "Usuario Rechazado " + sufijo;
        String emailInvalido = "invalido_" + sufijo + "@dominio";

        // Precondición: crear un usuario de prueba único
        crearUsuarioBase(nombreInicial, emailInicial, edadInicial, generoInicialTexto);

        abrirModalEditarUsuario(emailInicial);
        llenarYEnviarFormularioUsuario(
                nombreIntento,
                emailInvalido,
                "39",
                "Female",
                SAVE_SUBMIT_BUTTON);

        WebElement alertaAdvertencia = wait.until(ExpectedConditions.visibilityOfElementLocated(WARNING_MESSAGE));
        assertThat(alertaAdvertencia.getText())
                .contains("Woah!")
                .contains("Email must be valid.");
        assertThat(driver.findElements(SUCCESS_MESSAGE))
                .noneMatch(WebElement::isDisplayed);

        cerrarModal();

        // Recargar para confirmar que tampoco hubo cambios persistidos en el servidor
        recargarYEsperarTabla();

        assertThat(driver.findElements(filaPorEmail(emailInvalido))).isEmpty();
        verificarUsuarioEnTabla(nombreInicial, emailInicial, edadInicial, generoInicialValor);
    }

    @Test
    void borrarUsuarioExistente() {
        String sufijo = generarSufijoUnico();
        String nombre = "Usuario Borrar " + sufijo;
        String email = "del_" + sufijo + "@correo.com";

        // Precondición: crear un usuario único en la tabla para eliminarlo
        crearUsuarioBase(nombre, email, "29", "Male");

        WebElement modalEliminar = abrirModalEliminarUsuario(email);
        assertThat(modalEliminar.getText())
                .contains("Delete User")
                .containsIgnoringCase("Are you sure you want to delete " + nombre + "?");

        confirmarEliminacionUsuario(email);
        assertThat(driver.findElements(filaPorEmail(email))).isEmpty();

        // Recargar para confirmar que la eliminación persistió en el servidor
        recargarYEsperarTabla();
        assertThat(driver.findElements(filaPorEmail(email))).isEmpty();
    }

    @Test
    void buscarUsuarioEnTabla() {
        String sufijo = generarSufijoUnico();
        String nombre = "Usuario Buscar " + sufijo;
        String email = "bus_" + sufijo + "@correo.com";
        String edad = "32";
        String generoTexto = "Female";
        String generoValor = "f";

        // Precondición: registrar un usuario único y recargar la tabla desde el
        // servidor
        crearUsuarioBase(nombre, email, edad, generoTexto);
        recargarYEsperarTabla();

        List<WebElement> filas = driver.findElements(By.cssSelector("table.ui.table tbody tr"));
        List<WebElement> coincidencias = filas.stream()
                .filter(fila -> {
                    List<WebElement> celdas = fila.findElements(By.tagName("td"));
                    return celdas.size() >= 2 && email.equals(celdas.get(1).getText().trim());
                })
                .toList();

        assertThat(coincidencias).hasSize(1);
        verificarCeldasUsuario(coincidencias.get(0), nombre, email, edad, generoValor);
    }

    private void recargarYEsperarTabla() {
        driver.navigate().refresh();
        esperarCargaInicialTabla();
    }

    private void crearUsuarioBase(String nombre, String email, String edad, String generoTexto) {
        abrirModalAgregarUsuario();
        llenarYEnviarFormularioUsuario(nombre, email, edad, generoTexto, ADD_SUBMIT_BUTTON);
        WebElement alertaExito = wait.until(ExpectedConditions.visibilityOfElementLocated(SUCCESS_MESSAGE));
        assertThat(alertaExito.getText()).contains("Successfully added!");
        emailsCreadosParaLimpiar.add(email);
        cerrarModal();
        wait.until(ExpectedConditions.visibilityOfElementLocated(filaPorEmail(email)));
    }

    private void verificarUsuarioEnTabla(String nombre, String email, String edad, String generoValor) {
        WebElement filaUsuario = wait.until(ExpectedConditions.visibilityOfElementLocated(filaPorEmail(email)));
        verificarCeldasUsuario(filaUsuario, nombre, email, edad, generoValor);
    }

    private void verificarCeldasUsuario(
            WebElement filaUsuario,
            String nombre,
            String email,
            String edad,
            String generoValor) {
        List<WebElement> celdas = filaUsuario.findElements(By.tagName("td"));
        assertThat(celdas).hasSizeGreaterThanOrEqualTo(4);
        assertThat(celdas.get(0).getText()).isEqualToIgnoringCase(nombre);
        assertThat(celdas.get(1).getText()).isEqualTo(email);
        assertThat(celdas.get(2).getText()).isEqualTo(edad);
        assertThat(celdas.get(3).getText()).isEqualTo(generoValor);
    }

    private void abrirModalAgregarUsuario() {
        wait.until(ExpectedConditions.elementToBeClickable(ADD_NEW_BUTTON)).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(MODAL_ACTIVE));
    }

    private void abrirModalEditarUsuario(String email) {
        WebElement fila = wait.until(ExpectedConditions.visibilityOfElementLocated(filaPorEmail(email)));
        WebElement botonEdit = fila.findElement(By.xpath(".//button[normalize-space()='Edit']"));
        wait.until(ExpectedConditions.elementToBeClickable(botonEdit)).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(MODAL_ACTIVE));
        // Esperar a que la carga asíncrona GET /api/users/{id} rellene el formulario
        // antes de editar
        wait.until(ExpectedConditions.attributeToBe(EMAIL_INPUT, "value", email));
    }

    private void llenarYEnviarFormularioUsuario(
            String nombre,
            String email,
            String edad,
            String generoTexto,
            By submitButton) {
        WebElement inputNombre = wait.until(ExpectedConditions.visibilityOfElementLocated(NAME_INPUT));
        reemplazarTexto(inputNombre, nombre);
        reemplazarTexto(driver.findElement(EMAIL_INPUT), email);
        reemplazarTexto(driver.findElement(AGE_INPUT), edad);

        WebElement dropdownGenero = wait.until(ExpectedConditions.elementToBeClickable(GENDER_DROPDOWN));
        dropdownGenero.click();

        By opcionGenero = By.xpath(
                "//div[contains(@class,'ui') and contains(@class,'modal') and contains(@class,'active')]"
                        + "//div[@role='option'][.//span[normalize-space()='" + generoTexto
                        + "'] or normalize-space()='" + generoTexto + "']");
        wait.until(ExpectedConditions.elementToBeClickable(opcionGenero)).click();

        wait.until(ExpectedConditions.elementToBeClickable(submitButton)).click();
    }

    private void reemplazarTexto(WebElement input, String valor) {
        input.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.BACK_SPACE);
        input.sendKeys(valor);
    }

    private void cerrarModal() {
        wait.until(ExpectedConditions.elementToBeClickable(MODAL_CLOSE_ICON)).click();
        wait.until(ExpectedConditions.invisibilityOfElementLocated(MODAL_DIMMER));
    }

    private WebElement abrirModalEliminarUsuario(String email) {
        WebElement fila = wait.until(ExpectedConditions.visibilityOfElementLocated(filaPorEmail(email)));
        WebElement botonDelete = fila.findElement(By.xpath(".//button[normalize-space()='Delete']"));
        wait.until(ExpectedConditions.elementToBeClickable(botonDelete)).click();
        return wait.until(ExpectedConditions.visibilityOfElementLocated(MODAL_ACTIVE));
    }

    private void confirmarEliminacionUsuario(String email) {
        wait.until(ExpectedConditions.elementToBeClickable(CONFIRM_DELETE_YES)).click();
        wait.until(ExpectedConditions.invisibilityOfElementLocated(MODAL_DIMMER));
        wait.until(ExpectedConditions.numberOfElementsToBe(filaPorEmail(email), 0));
    }

    private void eliminarUsuarioSiExiste(String email) {
        if (driver.findElements(filaPorEmail(email)).isEmpty()) {
            return;
        }
        abrirModalEliminarUsuario(email);
        confirmarEliminacionUsuario(email);
    }

    private By filaPorEmail(String email) {
        return By.xpath("//table[contains(@class,'ui') and contains(@class,'table')]/tbody/tr[td[2][normalize-space()='"
                + email + "']]");
    }

    private String generarSufijoUnico() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }
}