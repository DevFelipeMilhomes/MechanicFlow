package com.devfelipemilhomes.security.adminBootstrap;

import com.devfelipemilhomes.appUser.UserService;
import com.devfelipemilhomes.professional.ProfessionalService;
import com.devfelipemilhomes.role.RoleService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationArguments;

import static org.mockito.Mockito.*;

class AdminBootstrapTest {
    private final RoleService roles = mock(RoleService.class);
    private final ProfessionalService professionals = mock(ProfessionalService.class);
    private final UserService users = mock(UserService.class);
    private final AdminBootstrapProperties properties = new AdminBootstrapProperties();
    private final AdminBootstrap bootstrap = new AdminBootstrap(properties, users, professionals, roles);

    @Test
    void existingManagerSkipsBootstrap() {
        when(roles.existsRoleGerente()).thenReturn(true);

        bootstrap.run(mock(ApplicationArguments.class));

        verify(roles, never()).createInitialRoles();
        verifyNoInteractions(professionals, users);
    }

    @Test
    void newlyCreatedProfessionalIsLinkedToAdminAccount() {
        properties.setName("Administrador");
        properties.setCpf("00000000191");
        properties.setPhone("11900000000");
        properties.setEmail("admin@example.invalid");
        properties.setUsername("admin");
        properties.setPassword("synthetic-password");
        when(professionals.createProfessionalAdminBootstrap("Administrador", "00000000191",
                "11900000000", "admin@example.invalid")).thenReturn(42L);

        bootstrap.run(mock(ApplicationArguments.class));

        var ordered = inOrder(roles, professionals, users);
        ordered.verify(roles).createInitialRoles();
        ordered.verify(professionals).createProfessionalAdminBootstrap("Administrador", "00000000191",
                "11900000000", "admin@example.invalid");
        ordered.verify(users).createAdminBootstrap("admin", "synthetic-password", 42L);
    }
}
