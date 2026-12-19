package ru.university.procurement;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.security.crypto.password.PasswordEncoder;

import lombok.RequiredArgsConstructor;
import ru.university.procurement.model.Permission;
import ru.university.procurement.model.Role;
import ru.university.procurement.model.Supplier;
import ru.university.procurement.model.User;
import ru.university.procurement.repository.PermissionRepository;
import ru.university.procurement.repository.RoleRepository;
import ru.university.procurement.repository.SupplierRepository;
import ru.university.procurement.repository.UserRepository;

@EnableCaching
@SpringBootApplication
@RequiredArgsConstructor
public class ProcurementApplication implements ApplicationRunner {

    public static void main(String[] args) {
        SpringApplication.run(ProcurementApplication.class, args);
    }

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final PermissionRepository permissionRepository;
    private final SupplierRepository supplierRepository;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        createPermissionsIfNotExists();
        createRolesIfNotExists();
        createUsersIfNotExists();
        createSuppliersIfNotExists();
    }

    private void createPermissionsIfNotExists() {
        if (permissionRepository.count() == 0) {
            permissionRepository.saveAll(List.of(
                    Permission.builder().permission("request").operation("read").build(),
                    Permission.builder().permission("request").operation("write").build(),
                    Permission.builder().permission("order").operation("write").build(),
                    Permission.builder().permission("supplier").operation("read").build(),
                    Permission.builder().permission("supplier").operation("write").build(),
                    Permission.builder().permission("report").operation("read").build()));
        }
    }

    private void createRolesIfNotExists() {
        if (roleRepository.count() == 0) {
            Role userRole = Role.builder().title("USER").build();
            Role managerRole = Role.builder().title("MANAGER").build();
            Role adminRole = Role.builder().title("ADMIN").build();

            roleRepository.save(userRole);
            roleRepository.save(managerRole);
            roleRepository.save(adminRole);

            Permission requestRead = permissionRepository.findByPermissionAndOperation("request", "read").orElseThrow();
            Permission requestWrite = permissionRepository.findByPermissionAndOperation("request", "write").orElseThrow();
            Permission orderWrite = permissionRepository.findByPermissionAndOperation("order", "write").orElseThrow();
            Permission supplierRead = permissionRepository.findByPermissionAndOperation("supplier", "read").orElseThrow();
            Permission supplierWrite = permissionRepository.findByPermissionAndOperation("supplier", "write").orElseThrow();
            Permission reportRead = permissionRepository.findByPermissionAndOperation("report", "read").orElseThrow();

            // USER - сотрудник: создаёт заявки на закупку, смотрит заявки и поставщиков
            userRole.setPermissions(new HashSet<>(Set.of(requestRead, requestWrite, supplierRead)));
            // MANAGER и ADMIN - закупщик: предложения, заказы, приёмка, поставщики, отчёты
            managerRole.setPermissions(new HashSet<>(Set.of(requestRead, requestWrite, orderWrite,
                    supplierRead, supplierWrite, reportRead)));
            adminRole.setPermissions(new HashSet<>(Set.of(requestRead, requestWrite, orderWrite,
                    supplierRead, supplierWrite, reportRead)));

            roleRepository.save(userRole);
            roleRepository.save(managerRole);
            roleRepository.save(adminRole);
        }
    }

    public void createUsersIfNotExists() {
        if (!userRepository.findAll().isEmpty())
            return;

        Role roleAdmin = roleRepository.findByTitle("ADMIN").orElseThrow();
        Role roleUser = roleRepository.findByTitle("USER").orElseThrow();
        Role roleManager = roleRepository.findByTitle("MANAGER").orElseThrow();

        userRepository.save(User.builder()
                .username("admin")
                .password(passwordEncoder.encode("admin"))
                .roles(Set.of(roleAdmin))
                .build());
        userRepository.save(User.builder()
                .username("user")
                .password(passwordEncoder.encode("user"))
                .roles(Set.of(roleUser))
                .build());
        userRepository.save(User.builder()
                .username("manager")
                .password(passwordEncoder.encode("manager"))
                .roles(Set.of(roleManager))
                .build());
    }

    // 6 постоянных поставщиков сырья (как в описании заказчика)
    private void createSuppliersIfNotExists() {
        if (supplierRepository.count() > 0)
            return;

        supplierRepository.saveAll(List.of(
                Supplier.builder().name("Северсырьё").contactInfo("sever@example.com").build(),
                Supplier.builder().name("Волга-Трейд").contactInfo("volga@example.com").build(),
                Supplier.builder().name("Уралметалл").contactInfo("ural@example.com").build(),
                Supplier.builder().name("АгроПоставка").contactInfo("agro@example.com").build(),
                Supplier.builder().name("ТехноСнаб").contactInfo("techno@example.com").build(),
                Supplier.builder().name("Балтик Компонент").contactInfo("baltic@example.com").build()));
    }
}
