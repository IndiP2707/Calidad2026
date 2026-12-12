package com.fca.unitcrud.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.util.List;

import org.dbunit.Assertion;
import org.dbunit.DBTestCase;
import org.dbunit.PropertiesBasedJdbcDatabaseTester;
import org.dbunit.database.DatabaseConfig;
import org.dbunit.database.IDatabaseConnection;
import org.dbunit.dataset.DefaultTable;
import org.dbunit.dataset.IDataSet;
import org.dbunit.dataset.ITable;
import org.dbunit.dataset.SortedTable;
import org.dbunit.dataset.filter.DefaultColumnFilter;
import org.dbunit.dataset.xml.FlatXmlDataSetBuilder;
import org.dbunit.ext.mysql.MySqlDataTypeFactory;
import org.dbunit.ext.mysql.MySqlMetadataHandler;
import org.dbunit.operation.DatabaseOperation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fca.unitcrud.dao.DAOUsuarioMySQL;
import com.fca.unitcrud.dao.IDAOUsuario;
import com.fca.unitcrud.modelo.Usuario;

/**
 * Pruebas de integración para {@link UsuarioServicio} usando
 * {@link DAOUsuarioMySQL},
 * DBUnit y {@link DBTestCase}.
 */
public class UsuarioServicioIntegrationTest extends DBTestCase {

    private static final String DATASET_PATH = "dataset-usuarios.xml";
    private static final String DATASET_CREATE_EXPECTED_PATH = "dataset-usuarios-create-expected.xml";
    private static final String TABLA_USUARIO = "Usuario";

    private IDAOUsuario dao;
    private UsuarioServicio usuarioServicio;

    public UsuarioServicioIntegrationTest() {
        System.setProperty(PropertiesBasedJdbcDatabaseTester.DBUNIT_DRIVER_CLASS,
                "com.mysql.cj.jdbc.Driver");
        System.setProperty(PropertiesBasedJdbcDatabaseTester.DBUNIT_CONNECTION_URL,
                "jdbc:mysql://localhost:3307/calidadSoftware2026");
        System.setProperty(PropertiesBasedJdbcDatabaseTester.DBUNIT_USERNAME, "root");
        System.setProperty(PropertiesBasedJdbcDatabaseTester.DBUNIT_PASSWORD, "123456");
        System.setProperty(PropertiesBasedJdbcDatabaseTester.DBUNIT_SCHEMA,
                "calidadSoftware2026");
    }

    @Override
    protected void setUpDatabaseConfig(DatabaseConfig config) {
        config.setProperty(DatabaseConfig.PROPERTY_DATATYPE_FACTORY, new MySqlDataTypeFactory());
        config.setProperty(DatabaseConfig.PROPERTY_METADATA_HANDLER, new MySqlMetadataHandler());
    }

    @Override
    protected IDataSet getDataSet() throws Exception {
        return cargarDataSet(DATASET_PATH);
    }

    private IDataSet cargarDataSet(String path) throws Exception {
        try (InputStream inputStream = getClass().getClassLoader().getResourceAsStream(path)) {
            if (inputStream == null) {
                throw new IllegalStateException("No se encontró el dataset en classpath: " + path);
            }
            return new FlatXmlDataSetBuilder()
                    .setColumnSensing(true)
                    .build(inputStream);
        }
    }

    @Override
    protected DatabaseOperation getSetUpOperation() throws Exception {
        return DatabaseOperation.CLEAN_INSERT;
    }

    @Override
    protected DatabaseOperation getTearDownOperation() throws Exception {
        return DatabaseOperation.NONE;
    }

    @BeforeEach
    void inicializarServicio() throws Exception {
        super.setUp();
        dao = new DAOUsuarioMySQL();
        usuarioServicio = new UsuarioServicio(dao);
    }

    @AfterEach
    void finalizarDbUnit() throws Exception {
        super.tearDown();
    }

    @Test
    void createUserDebeInsertarEnBaseDeDatosYRetornarUsuarioConIdGenerado() throws Exception {
        Usuario creado = usuarioServicio.createUser("Marta Ruiz", "marta@example.com", "marta2026");

        assertThat(creado).isNotNull();
        assertThat(creado.getId()).isGreaterThan(0);
        assertThat(creado.getNombre()).isEqualTo("Marta Ruiz");
        assertThat(creado.getEmail()).isEqualTo("marta@example.com");
        assertThat(creado.getPassword()).isEqualTo("marta2026");

        IDataSet expectedDataSet = cargarDataSet(DATASET_CREATE_EXPECTED_PATH);
        IDatabaseConnection connection = getConnection();
        try {
            String[] ignoreCols = new String[] { "id" };
            String[] sortCols = new String[] { "email" };

            ITable expectedTable = DefaultColumnFilter.excludedColumnsTable(
                    expectedDataSet.getTable(TABLA_USUARIO), ignoreCols);
            ITable actualTable = DefaultColumnFilter.excludedColumnsTable(
                    connection.createDataSet().getTable(TABLA_USUARIO), ignoreCols);

            Assertion.assertEquals(
                    new SortedTable(expectedTable, sortCols),
                    new SortedTable(actualTable, sortCols));
        } finally {
            closeConnection(connection);
        }
    }

    @Test
    void deleteUserDebeEliminarRegistroDeBaseDeDatosCuandoIdExiste() throws Exception {
        IDatabaseConnection connection = getConnection();
        try {
            ITable tablaInicial = connection.createDataSet().getTable(TABLA_USUARIO);
            assertThat(tablaInicial.getRowCount()).isEqualTo(2);

            boolean eliminado = usuarioServicio.deleteUser(1);

            assertThat(eliminado).isTrue();

            ITable tablaActual = connection.createDataSet().getTable(TABLA_USUARIO);
            assertThat(tablaActual.getRowCount()).isEqualTo(1);

            ITable consultaEliminado = connection.createQueryTable(
                    TABLA_USUARIO,
                    "SELECT id, nombre, email, password FROM Usuario WHERE id = 1");
            assertThat(consultaEliminado.getRowCount()).isZero();

            ITable consultaRestante = connection.createQueryTable(
                    TABLA_USUARIO,
                    "SELECT id, nombre, email, password FROM Usuario WHERE id = 2");
            assertThat(consultaRestante.getRowCount()).isEqualTo(1);
            assertThat(((Number) consultaRestante.getValue(0, "id")).intValue()).isEqualTo(2);
            assertThat(consultaRestante.getValue(0, "nombre")).isEqualTo("Luis Pérez");
            assertThat(consultaRestante.getValue(0, "email")).isEqualTo("luis@example.com");
            assertThat(consultaRestante.getValue(0, "password")).isEqualTo("clave1234");
        } finally {
            closeConnection(connection);
        }
    }

    @Test
    void updateUserDebeActualizarNombreYPasswordEnBaseDeDatosCuandoUsuarioExiste() throws Exception {
        Usuario cambios = new Usuario("Ana María", "ana@example.com", "nuevaClave1", 1);

        Usuario actualizado = usuarioServicio.updateUser(cambios);

        assertThat(actualizado).isNotNull();
        assertThat(actualizado.getId()).isEqualTo(1);
        assertThat(actualizado.getNombre()).isEqualTo("Ana María");
        assertThat(actualizado.getEmail()).isEqualTo("ana@example.com");
        assertThat(actualizado.getPassword()).isEqualTo("nuevaClave1");

        IDatabaseConnection connection = getConnection();
        try {
            ITable consultaActualizado = connection.createQueryTable(
                    TABLA_USUARIO,
                    "SELECT id, nombre, email, password FROM Usuario WHERE id = 1");
            assertThat(consultaActualizado.getRowCount()).isEqualTo(1);
            assertThat(consultaActualizado.getValue(0, "nombre")).isEqualTo("Ana María");
            assertThat(consultaActualizado.getValue(0, "password")).isEqualTo("nuevaClave1");
        } finally {
            closeConnection(connection);
        }
    }

    @Test
    void updateUserDebeActualizarSoloPasswordDeAnaSinModificarSusOtrosDatos() throws Exception {
        String nuevaPassword = "claveNueva2026";
        assertThat(nuevaPassword).isNotNull();
        assertThat(nuevaPassword.length()).isBetween(8, 16);

        IDatabaseConnection connection = getConnection();
        try {
            ITable tablaInicial = connection.createDataSet().getTable(TABLA_USUARIO);
            int conteoInicial = tablaInicial.getRowCount();
            assertThat(conteoInicial).isEqualTo(2);

            Usuario cambios = new Usuario(null, "ana@example.com", nuevaPassword, 1);
            Usuario actualizado = usuarioServicio.updateUser(cambios);

            assertThat(actualizado).isNotNull();
            assertThat(actualizado.getId()).isEqualTo(1);
            assertThat(actualizado.getNombre()).isEqualTo("Ana López");
            assertThat(actualizado.getEmail()).isEqualTo("ana@example.com");
            assertThat(actualizado.getPassword()).isEqualTo(nuevaPassword);

            ITable tablaRealDespues = connection.createDataSet().getTable(TABLA_USUARIO);
            assertThat(tablaRealDespues.getRowCount()).isEqualTo(conteoInicial);

            ITable anaEnTabla = connection.createQueryTable(
                    TABLA_USUARIO,
                    "SELECT id, nombre, email, password FROM Usuario WHERE id = 1");
            assertThat(anaEnTabla.getRowCount()).isEqualTo(1);
            assertThat(((Number) anaEnTabla.getValue(0, "id")).intValue()).isEqualTo(1);
            assertThat(anaEnTabla.getValue(0, "nombre")).isEqualTo("Ana López");
            assertThat(anaEnTabla.getValue(0, "email")).isEqualTo("ana@example.com");
            assertThat(anaEnTabla.getValue(0, "password")).isEqualTo(nuevaPassword);

            ITable luisEnTabla = connection.createQueryTable(
                    TABLA_USUARIO,
                    "SELECT id, nombre, email, password FROM Usuario WHERE id = 2");
            assertThat(luisEnTabla.getRowCount()).isEqualTo(1);
            assertThat(((Number) luisEnTabla.getValue(0, "id")).intValue()).isEqualTo(2);
            assertThat(luisEnTabla.getValue(0, "nombre")).isEqualTo("Luis Pérez");
            assertThat(luisEnTabla.getValue(0, "email")).isEqualTo("luis@example.com");
            assertThat(luisEnTabla.getValue(0, "password")).isEqualTo("clave1234");
        } finally {
            closeConnection(connection);
        }
    }

    @Test
    void findAllUsersDebeRetornarTodosLosUsuariosDeLaBaseDeDatos() throws Exception {
        List<Usuario> usuarios = usuarioServicio.findAllUsers();

        IDatabaseConnection connection = getConnection();
        try {
            ITable tablaReal = connection.createDataSet().getTable(TABLA_USUARIO);
            assertThat(tablaReal.getRowCount()).isEqualTo(2);

            DefaultTable tablaResultado = new DefaultTable(tablaReal.getTableMetaData());
            for (int i = 0; i < usuarios.size(); i++) {
                Usuario u = usuarios.get(i);
                tablaResultado.addRow();
                tablaResultado.setValue(i, "id", u.getId());
                tablaResultado.setValue(i, "nombre", u.getNombre());
                tablaResultado.setValue(i, "email", u.getEmail());
                tablaResultado.setValue(i, "password", u.getPassword());
            }

            String[] sortCols = new String[] { "email" };
            Assertion.assertEquals(
                    new SortedTable(getDataSet().getTable(TABLA_USUARIO), sortCols),
                    new SortedTable(tablaReal, sortCols));
            Assertion.assertEquals(
                    new SortedTable(tablaReal, sortCols),
                    new SortedTable(tablaResultado, sortCols));
        } finally {
            closeConnection(connection);
        }
    }

    @Test
    void findUserByEmailDebeRetornarAnaLopezCuandoCorreoExisteEnBaseDeDatos() throws Exception {
        Usuario encontrado = usuarioServicio.findUserByEmail("ana@example.com");

        assertThat(encontrado).isNotNull();
        assertThat(encontrado.getId()).isEqualTo(1);
        assertThat(encontrado.getNombre()).isEqualTo("Ana López");
        assertThat(encontrado.getEmail()).isEqualTo("ana@example.com");

        IDatabaseConnection connection = getConnection();
        try {
            ITable tablaReal = connection.createQueryTable(
                    TABLA_USUARIO,
                    "SELECT id, nombre, email, password FROM Usuario WHERE email = 'ana@example.com'");
            assertThat(tablaReal.getRowCount()).isEqualTo(1);
            assertThat(encontrado.getId()).isEqualTo(((Number) tablaReal.getValue(0, "id")).intValue());
            assertThat(encontrado.getNombre()).isEqualTo(tablaReal.getValue(0, "nombre"));
            assertThat(encontrado.getEmail()).isEqualTo(tablaReal.getValue(0, "email"));
            assertThat(encontrado.getPassword()).isEqualTo(tablaReal.getValue(0, "password"));
        } finally {
            closeConnection(connection);
        }
    }
}