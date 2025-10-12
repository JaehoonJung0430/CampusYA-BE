package com.campusya.repository.school;

import com.campusya.domain.school.SchoolEmailDomain;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SchoolEmailDomainRepository extends JpaRepository<SchoolEmailDomain, Long> {
    boolean existsByCampusIdAndDomain(Long campusId, String domain);
    
}