package com.campusya.repository.petition;

import com.campusya.domain.petition.Petition;
import com.campusya.domain.petition.Signature;
import com.campusya.domain.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SignatureRepository extends JpaRepository<Signature, Long> {

    boolean existsByPetitionAndUser(Petition petition, User user);

    long countByPetition(Petition petition);

    @Query("SELECT s.petition FROM Signature s WHERE s.user = :user ORDER BY s.createdAt DESC")
    Page<Petition> findPetitionsSignedByUser(@Param("user") User user, Pageable pageable);

    Page<Signature> findByPetitionOrderByCreatedAtDesc(Petition petition, Pageable pageable);

    // 엑셀 추출용 전체 동의자 목록 (N+1 방지를 위해 User, Department 페치 조인)
    // List 타입 컬렉션(departments)을 Fetch Join 하므로 중복 제거(DISTINCT) 필수
    @Query("SELECT DISTINCT s FROM Signature s " +
           "JOIN FETCH s.user u " +
           "LEFT JOIN FETCH u.departments ud " +
           "LEFT JOIN FETCH ud.department " +
           "WHERE s.petition = :petition " +
           "ORDER BY s.createdAt ASC")
    List<Signature> findAllByPetitionForExport(@Param("petition") Petition petition);

    // 요약 보고서용 통계 쿼리
    // 1. 의견 텍스트별 중복 카운트 집계 (AI 요약 입력용)
    @Query("SELECT s.message, COUNT(s) FROM Signature s " +
           "WHERE s.petition = :petition " +
           "GROUP BY s.message " +
           "ORDER BY COUNT(s) DESC")
    List<Object[]> countMessagesByPetition(@Param("petition") Petition petition);

    // 2. 재학 상태 분포 집계 (원그래프용)
    @Query("SELECT s.user.enrollmentStatus, COUNT(s) FROM Signature s " +
           "WHERE s.petition = :petition " +
           "GROUP BY s.user.enrollmentStatus")
    List<Object[]> countEnrollmentStatusByPetition(@Param("petition") Petition petition);

    // 3. 학년 분포 집계 (원그래프용)
    @Query("SELECT s.user.grade, COUNT(s) FROM Signature s " +
           "WHERE s.petition = :petition AND s.user.grade IS NOT NULL " +
           "GROUP BY s.user.grade")
    List<Object[]> countGradeByPetition(@Param("petition") Petition petition);

    // 4. 주전공(PRIMARY) 학과별 분포 집계 (원그래프용)
    @Query("SELECT d.name, COUNT(DISTINCT s.id) FROM Signature s " +
           "JOIN s.user u " +
           "JOIN u.departments ud " +
           "JOIN ud.department d " +
           "WHERE s.petition = :petition AND ud.id.majorType = 'PRIMARY' " +
           "GROUP BY d.name")
    List<Object[]> countPrimaryDepartmentByPetition(@Param("petition") Petition petition);
}