package com.devfelipemilhomes.security.adminBootstrap;

import com.devfelipemilhomes.appUser.UserService;
import com.devfelipemilhomes.professional.ProfessionalService;
import com.devfelipemilhomes.role.RoleService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(
        prefix = "app.bootstrap.admin",
        name = "enabled",
        havingValue = "true"
)
public class AdminBootstrap implements ApplicationRunner {

    private final ProfessionalService professionalService;
    private final RoleService roleService;
    private final AdminBootstrapProperties properties;
    private final UserService userService;

    public AdminBootstrap(
            AdminBootstrapProperties properties,
            UserService userService,
            ProfessionalService professionalService,
            RoleService roleService
    ) {
        this.properties = properties;
        this.userService = userService;
        this.professionalService = professionalService;
        this.roleService = roleService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {

        if (roleService.existsRoleGerente()) {
            return;
        }

        roleService.createInitialRoles();
        Long professionalId = professionalService.createProfessionalAdminBootstrap(
                properties.getName(),
                properties.getCpf(),
                properties.getPhone(),
                properties.getEmail()
        );
        userService.createAdminBootstrap(properties.getUsername(), properties.getPassword(), professionalId);
    }
}


