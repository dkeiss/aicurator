package de.dkeiss.taxishare.config;

import de.dkeiss.taxishare.persistence.RoleRepository;
import de.dkeiss.taxishare.persistence.model.Role;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InitRoles {

    private final RoleRepository roleRepository;

    public InitRoles(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @PostConstruct
    public void init() {
        if (!roleRepository.existsByName("user")) {
            roleRepository.save(new Role(null, "user"));
        }
        if (!roleRepository.existsByName("admin")) {
            roleRepository.save(new Role(null, "admin"));
        }
    }

}
