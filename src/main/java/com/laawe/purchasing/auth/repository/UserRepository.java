package com.laawe.purchasing.auth.repository;

import com.laawe.purchasing.auth.dto.AllUsersDTO;
import com.laawe.purchasing.auth.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    @EntityGraph(attributePaths = {"role"})
    Optional<User> findByUsername(String username);

    Optional<User> findByIdf(UUID idf);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByPhoneNumber(String phoneNumber);

    @EntityGraph(attributePaths = {"role"})
    @Query("SELECT u FROM User u WHERE u.username = :identifier OR u.email = :identifier OR u.phoneNumber = :identifier")
    Optional<User> findByIdentifier(@Param("identifier") String identifier);

    @Query(value = "SELECT nextval('employee_id_seq')", nativeQuery = true)
    Long getNextEmployeeSequence();

    @Query("SELECT u.isAdmin FROM User u WHERE u.idf = :idf")
    Boolean isUserAdmin(@Param("idf") UUID idf);

    @Query("SELECT u.role.name FROM User u WHERE u.idf = :idf and u.role.name = 'SUPERUSER'")
    String isSuperUser(@Param("idf") UUID idf);

    @Query("""
                SELECT new com.laawe.purchasing.auth.dto.AllUsersDTO(
                    u.idf, u.fullName, u.email, u.phoneNumber, r.name,
                    u.employeeId, u.username, u.status, u.isAdmin, u.createdAt,
                    ud.userDetailDepartmentName, ud.userOfficeLocation
                )
                FROM User u
                LEFT JOIN u.role r
                LEFT JOIN UserDetail ud ON ud.user = u
                WHERE r.name <> 'SUPERUSER'
            """)
    Page<AllUsersDTO> findAllIsSuperUsers(Pageable pageable);
}
