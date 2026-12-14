package com.fca.unitcrud.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fca.unitcrud.dao.IDAOUsuario;
import com.fca.unitcrud.modelo.Usuario;

@ExtendWith(MockitoExtension.class)
public class UsuarioServicioTest {

    @Mock
    private IDAOUsuario dao;

    private UsuarioServicio usuarioServicio;
    private HashMap<Integer, Usuario> baseDatos;
    private int siguienteId;

    @BeforeEach
    void setUp() {
        baseDatos = new HashMap<>();
        siguienteId = 1;
        usuarioServicio = new UsuarioServicio(dao);
    }

    private void simularFindUserByEmail() {
        when(dao.findUserByEmail(anyString())).thenAnswer(invocation -> {
            String emailBuscado = invocation.getArgument(0);
            for (Usuario u : baseDatos.values()) {
                if (emailBuscado.equals(u.getEmail())) {
                    return u;
                }
            }
            return null;
        });
    }

    private void simularFindById() {
        when(dao.findById(anyInt())).thenAnswer(invocation -> {
            int idBuscado = invocation.getArgument(0);
            Usuario encontrado = baseDatos.get(idBuscado);
            if (encontrado == null) {
                return null;
            }
            return new Usuario(
                    encontrado.getNombre(),
                    encontrado.getEmail(),
                    encontrado.getPassword(),
                    encontrado.getId());
        });
    }

    // CREATE USER - camino Feliz
    @Test
    void createUserDebeCrearYRetornarUsuarioCuandoDatosSonValidos() {
        simularFindUserByEmail();

        when(dao.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario usuario = invocation.getArgument(0);
            int idGenerado = siguienteId++;
            Usuario guardado = new Usuario(
                    usuario.getNombre(),
                    usuario.getEmail(),
                    usuario.getPassword(),
                    idGenerado);
            baseDatos.put(idGenerado, guardado);
            return idGenerado;
        });

        Usuario resultado = usuarioServicio.createUser("Ana López", "ana@example.com", "secreto123");

        assertThat(resultado).isNotNull();
        assertThat(resultado.getId()).isEqualTo(1);
        assertThat(resultado.getNombre()).isEqualTo("Ana López");
        assertThat(resultado.getEmail()).isEqualTo("ana@example.com");
        assertThat(resultado.getPassword()).isEqualTo("secreto123");
        assertThat(baseDatos).hasSize(1).containsKey(1);
        assertThat(baseDatos.get(1).getEmail()).isEqualTo("ana@example.com");

        verify(dao).findUserByEmail("ana@example.com");
        verify(dao).save(any(Usuario.class));
    }

    // CREATE USER -camino No feliz (caso donde el email ya existe)
    /**
     * 
     */
    @Test
    void createUserDebeRetornarUsuarioExistenteSinDuplicarCuandoEmailYaExiste() {
        Usuario existente = new Usuario("Ana López", "ana@example.com", "secreto123", 1);
        baseDatos.put(1, existente);
        simularFindUserByEmail();

        // DELETE – Camino feliz
        Usuario resultado = usuarioServicio.createUser("Ana Nueva", "ana@example.com", "otraClave123");

        assertThat(resultado).isNotNull();
        assertThat(resultado.getId()).isEqualTo(1);
        assertThat(resultado.getNombre()).isEqualTo("Ana López");
        assertThat(resultado.getEmail()).isEqualTo("ana@example.com");
        assertThat(resultado.getPassword()).isEqualTo("secreto123");
    }

    @Test
    void deleteUserDebeEliminarUsuarioYReducirTamanoDeBaseDatosCuandoExiste() {
        baseDatos.put(1, new Usuario("Ana López", "ana@example.com", "secreto123", 1));
        baseDatos.put(2, new Usuario("Luis Pérez", "luis@example.com", "clave1234", 2));
        assertThat(baseDatos).hasSize(2);

        simularFindById();

        when(dao.deleteById(anyInt())).thenAnswer(invocation -> {
            int idAEliminar = invocation.getArgument(0);
            return baseDatos.remove(idAEliminar) != null;
        });

        boolean eliminado = usuarioServicio.deleteUser(1);

        assertThat(eliminado).isTrue();
        assertThat(baseDatos).hasSize(1).doesNotContainKey(1).containsKey(2);

        verify(dao).findById(1);
        verify(dao).deleteById(1);
    }

    // DELETE – Camino no feliz
    @Test
    void deleteUserDebeRetornarFalseSinLlamarDeleteByIdCuandoIdNoExiste() {
        baseDatos.put(1, new Usuario("Ana López", "ana@example.com", "secreto123", 1));
        baseDatos.put(2, new Usuario("Luis Pérez", "luis@example.com", "clave1234", 2));
        assertThat(baseDatos).hasSize(2);

        simularFindById();

        boolean eliminado = usuarioServicio.deleteUser(99);

        assertThat(eliminado).isFalse();
        assertThat(baseDatos).hasSize(2).containsKeys(1, 2);

        verify(dao).findById(99);
        verify(dao, never()).deleteById(anyInt());
    }

    // UPDATE USER - Camino Feliz
    @Test
    void updateUserDebeActualizarNombreYPasswordCuandoUsuarioExisteYSonValidos() {
        baseDatos.put(1, new Usuario("Ana López", "ana@example.com", "secreto123", 1));
        assertThat(baseDatos).hasSize(1);

        simularFindById();

        when(dao.update(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario usuarioActualizado = invocation.getArgument(0);
            Usuario guardado = new Usuario(
                    usuarioActualizado.getNombre(),
                    usuarioActualizado.getEmail(),
                    usuarioActualizado.getPassword(),
                    usuarioActualizado.getId());
            baseDatos.put(guardado.getId(), guardado);
            return guardado;
        });

        Usuario cambios = new Usuario("Ana María", "ana@example.com", "nuevaClave1", 1);
        Usuario resultado = usuarioServicio.updateUser(cambios);

        assertThat(resultado).isNotNull();
        assertThat(resultado.getId()).isEqualTo(1);
        assertThat(resultado.getNombre()).isEqualTo("Ana María");
        assertThat(resultado.getEmail()).isEqualTo("ana@example.com");
        assertThat(resultado.getPassword()).isEqualTo("nuevaClave1");
        assertThat(baseDatos).hasSize(1).containsKey(1);
        assertThat(baseDatos.get(1).getNombre()).isEqualTo("Ana María");
        assertThat(baseDatos.get(1).getPassword()).isEqualTo("nuevaClave1");

        verify(dao).findById(1);
        verify(dao).update(any(Usuario.class));
    }

    // UPDATE USER - Camino No Feliz
    @Test
    void updateUserDebeLanzarIllegalArgumentExceptionCuandoIdNoExiste() {
        baseDatos.put(1, new Usuario("Ana López", "ana@example.com", "secreto123", 1));
        assertThat(baseDatos).hasSize(1);

        simularFindById();

        Usuario cambios = new Usuario("Ana María", "ana@example.com", "nuevaClave1", 99);

        assertThatThrownBy(() -> usuarioServicio.updateUser(cambios))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No existe un usuario con id: 99");

        assertThat(baseDatos).hasSize(1).containsKey(1);
        assertThat(baseDatos.get(1).getNombre()).isEqualTo("Ana López");
        assertThat(baseDatos.get(1).getEmail()).isEqualTo("ana@example.com");
        assertThat(baseDatos.get(1).getPassword()).isEqualTo("secreto123");

        verify(dao).findById(99);
        verify(dao, never()).update(any(Usuario.class));
    }

    // FINDS – findUserByEmail
    @Test
    void findAllUsersDebeRetornarListaConTodosLosUsuariosCuandoExistenRegistros() {
        baseDatos.put(1, new Usuario("Ana López", "ana@example.com", "secreto123", 1));
        baseDatos.put(2, new Usuario("Luis Pérez", "luis@example.com", "clave1234", 2));
        baseDatos.put(3, new Usuario("Marta Ruiz", "marta@example.com", "marta2026", 3));

        when(dao.findAll()).thenAnswer(invocation -> new ArrayList<>(baseDatos.values()));

        List<Usuario> resultado = usuarioServicio.findAllUsers();

        assertThat(resultado).isNotNull().hasSize(baseDatos.size());
        assertThat(resultado)
                .extracting(Usuario::getId)
                .containsExactlyInAnyOrder(1, 2, 3);
        assertThat(resultado)
                .extracting(Usuario::getEmail)
                .containsExactlyInAnyOrder("ana@example.com", "luis@example.com", "marta@example.com");

        verify(dao).findAll();
    }

    // FINDS – findUserByEmail
    @Test
    void findUserByEmailDebeRetornarUsuarioCorrectoCuandoExiste() {
        Usuario ana = new Usuario("Ana López", "ana@example.com", "secreto123", 1);
        Usuario luis = new Usuario("Luis Pérez", "luis@example.com", "clave1234", 2);
        baseDatos.put(1, ana);
        baseDatos.put(2, luis);

        simularFindUserByEmail();

        Usuario resultado = usuarioServicio.findUserByEmail("luis@example.com");

        assertThat(resultado).isNotNull();
        assertThat(resultado.getId()).isEqualTo(luis.getId());
        assertThat(resultado.getNombre()).isEqualTo(luis.getNombre());
        assertThat(resultado.getEmail()).isEqualTo(luis.getEmail());
        assertThat(resultado.getPassword()).isEqualTo(luis.getPassword());

        verify(dao).findUserByEmail("luis@example.com");
    }

    // FINDS – findUserById
    @Test
    void findUserByIdDebeRetornarUsuarioCorrectoCuandoExiste() {
        Usuario ana = new Usuario("Ana López", "ana@example.com", "secreto123", 1);
        Usuario luis = new Usuario("Luis Pérez", "luis@example.com", "clave1234", 2);
        baseDatos.put(1, ana);
        baseDatos.put(2, luis);

        simularFindById();

        Usuario resultado = usuarioServicio.findUserById(2);

        assertThat(resultado).isNotNull();
        assertThat(resultado.getId()).isEqualTo(luis.getId());
        assertThat(resultado.getNombre()).isEqualTo(luis.getNombre());
        assertThat(resultado.getEmail()).isEqualTo(luis.getEmail());
        assertThat(resultado.getPassword()).isEqualTo(luis.getPassword());

        verify(dao).findById(2);
    }
}
