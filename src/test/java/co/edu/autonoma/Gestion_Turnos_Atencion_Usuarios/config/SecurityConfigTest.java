package co.edu.autonoma.Gestion_Turnos_Atencion_Usuarios.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

class SecurityConfigTest {

    private final SecurityConfig config = new SecurityConfig();
    private final PasswordEncoder encoder = config.passwordEncoder();

    @Test
    void passwordEncoder_conUnaClave_generaHashBcryptConCosto10() {
        // Act
        String hash = encoder.encode("ana123");

        // Assert
        assertThat(hash).startsWith("$2a$10$");
        assertThat(encoder.matches("ana123", hash)).isTrue();
        assertThat(encoder.matches("ana999", hash)).isFalse();
    }

    @Test
    void passwordEncoder_mismaClaveDosVeces_generaHashesDistintosPorLaSal() {
        // Act
        String primero = encoder.encode("ana123");
        String segundo = encoder.encode("ana123");

        // Assert
        assertThat(primero).isNotEqualTo(segundo);
        assertThat(encoder.matches("ana123", primero)).isTrue();
        assertThat(encoder.matches("ana123", segundo)).isTrue();
    }

    @Test
    void usuarios_ana_tieneRolUsuarioYGuardaSuClaveComoHash() {
        // Arrange
        UserDetailsService usuarios = config.usuarios(encoder);

        // Act
        UserDetails ana = usuarios.loadUserByUsername("ana");

        // Assert
        assertThat(ana.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_USUARIO");
        assertThat(ana.getPassword()).isNotEqualTo("ana123");
        assertThat(encoder.matches("ana123", ana.getPassword())).isTrue();
    }

    @Test
    void usuarios_admin_tieneRolAdminYGuardaSuClaveComoHash() {
        // Arrange
        UserDetailsService usuarios = config.usuarios(encoder);

        // Act
        UserDetails admin = usuarios.loadUserByUsername("admin");

        // Assert
        assertThat(admin.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN");
        assertThat(encoder.matches("admin123", admin.getPassword())).isTrue();
    }
}
