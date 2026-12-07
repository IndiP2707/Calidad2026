package com.fca.unitcrud.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.dbunit.DBTestCase;
import org.dbunit.PropertiesBasedJdbcDatabaseTester;
import org.dbunit.database.DatabaseConfig;
import org.dbunit.database.IDatabaseConnection;
import org.dbunit.dataset.IDataSet;
import org.dbunit.dataset.ITable;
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
        InputStream inputStream = getClass().getClassLoader().getResourceAsStream(DATASET_PATH);
        if (inputStream == null) {
            throw new IllegalStateException("No se encontró el dataset en classpath: " + DATASET_PATH);
        }
        return new FlatXmlDataSetBuilder()
                .setColumnSensing(true)
                .build(inputStream);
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

        IDatabaseConnection connection = getConnection();
        try {
            ITable tablaActual = connection.createDataSet().getTable(TABLA_USUARIO);
            assertThat(tablaActual.getRowCount()).isEqualTo(3);

            ITable consultaInsertado = connection.createQueryTable(
                    TABLA_USUARIO,
                    "SELECT id, nombre, email, password FROM Usuario WHERE email = 'marta@example.com'");
            assertThat(consultaInsertado.getRowCount()).isEqualTo(1);
            assertThat(((Number) consultaInsertado.getValue(0, "id")).intValue()).isEqualTo(creado.getId());
            assertThat(consultaInsertado.getValue(0, "nombre")).isEqualTo("Marta Ruiz");
            assertThat(consultaInsertado.getValue(0, "password")).isEqualTo("marta2026");
        } finally {
            closeConnection(connection);
        }
    }

    @Test
    void deleteUserDebeEliminarRegistroDeBaseDeDatosCuandoIdExiste() throws Exception {
        boolean eliminado = usuarioServicio.deleteUser(1);

        assertThat(eliminado).isTrue();

        IDatabaseConnection connection = getConnection();
        try {
            ITable tablaActual = connection.createDataSet().getTable(TABLA_USUARIO);
            assertThat(tablaActual.getRowCount()).isEqualTo(1);
            assertThat(((Number) tablaActual.getValue(0, "id")).intValue()).isEqualTo(2);
            assertThat(tablaActual.getValue(0, "email")).isEqualTo("luis@example.com");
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
    void findAllUsersDebeRetornarTodosLosUsuariosDeLaBaseDeDatos() throws Exception {
        List<Usuario> usuarios = usuarioServicio.findAllUsers();

        IDatabaseConnection connection = getConnection();
        try {
            ITable tablaReal = connection.createDataSet().getTable(TABLA_USUARIO);
            List<Usuario> usuariosTablaReal = new ArrayList<>();
            for (int i = 0; i < tablaReal.getRowCount(); i++) {
                usuariosTablaReal.add(new Usuario(
                        (String) tablaReal.getValue(i, "nombre"),
                        (String) tablaReal.getValue(i, "email"),
                        (String) tablaReal.getValue(i, "password"),
                        ((Number) tablaReal.getValue(i, "id")).intValue()));
            }

            assertThat(usuarios)
                    .hasSize(tablaReal.getRowCount())
                    .usingRecursiveFieldByFieldElementComparator()
                    .containsExactlyInAnyOrderElementsOf(usuariosTablaReal);
        } finally {
            closeConnection(connection);
        }
    }
}
