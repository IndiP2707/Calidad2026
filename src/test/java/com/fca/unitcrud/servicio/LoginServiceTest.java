package com.fca.unitcrud.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fca.unitcrud.dao.IDAOUsuario;
import com.fca.unitcrud.modelo.Usuario;

@ExtendWith(MockitoExtension.class)
public class LoginServiceTest {

    @Mock
    private IDAOUsuario daoUsuario;

    private LoginService loginService;

    @BeforeEach
    void setUp() {
        loginService = new LoginService(daoUsuario);
    }

    @Test
    void loginDebeRetornarTrueCuandoCredencialesSonValidas() {
        String email = "ana@example.com";
        String password = "secreto123";
        Usuario usuario = new Usuario("Ana", email, password, 1);
        when(daoUsuario.findUserByEmail(email)).thenReturn(usuario);

        boolean resultado = loginService.login(email, password);

        assertThat(resultado).isTrue();
        verify(daoUsuario).findUserByEmail(email);
    }

    @Test
    void loginDebeRetornarFalseCuandoPasswordEsIncorrecto() {
        String email = "ana@example.com";
        Usuario usuario = new Usuario("Ana", email, "secreto123", 1);
        when(daoUsuario.findUserByEmail(email)).thenReturn(usuario);

        boolean resultado = loginService.login(email, "incorrecto");

        assertThat(resultado).isFalse();
        verify(daoUsuario).findUserByEmail(email);
    }

    @Test
    void loginDebeRetornarFalseCuandoUsuarioNoExiste() {
        String email = "noexiste@example.com";
        when(daoUsuario.findUserByEmail(email)).thenReturn(null);

        boolean resultado = loginService.login(email, "cualquiera");

        assertThat(resultado).isFalse();
        verify(daoUsuario).findUserByEmail(email);
    }

    @Test
    void loginDebeRetornarFalseCuandoPasswordIngresadoEsNull() {
        String email = "ana@example.com";
        Usuario usuario = new Usuario("Ana", email, "secreto123", 1);
        when(daoUsuario.findUserByEmail(email)).thenReturn(usuario);

        boolean resultado = loginService.login(email, null);

        assertThat(resultado).isFalse();
        verify(daoUsuario).findUserByEmail(email);
    }
}
