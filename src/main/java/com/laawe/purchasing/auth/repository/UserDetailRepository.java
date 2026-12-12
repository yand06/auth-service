package com.laawe.purchasing.auth.repository;

import com.laawe.purchasing.auth.dto.UserProfileDTO;
import com.laawe.purchasing.auth.entity.UserDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserDetailRepository extends JpaRepository<UserDetail, Long> {

    @Query("""
        SELECT new com.laawe.purchasing.auth.dto.UserProfileDTO(
            ud.userDetailDepartmentName, ud.userAvatar, ud.userOfficeLocation,
            u.idf, u.fullName, u.email, u.employeeId, u.username, u.phoneNumber, u.status, u.isAdmin, u.createdAt,
            r.name)
        FROM UserDetail ud
        JOIN ud.user u
        JOIN u.role r
        WHERE u.idf = :userIdf
    """)
    Optional<UserProfileDTO> findProfileByUserIdf(@Param("userIdf") UUID userIdf);

}
