package com.campusya.service;

import com.campusya.dto.school.CampusResponseDto;
import com.campusya.dto.school.DepartmentResponseDto;
import com.campusya.dto.school.SchoolResponseDto;
import com.campusya.domain.enums.MajorType; // 👈 [수정] 이 import는 필요할 수 있으니 추가합니다.

import java.util.List;

public interface SchoolService {

    // 1. Controller가 `searchSchools(query)`를 호출하도록 수정합니다.
    List<SchoolResponseDto> searchSchools(String query);

    // 2. Controller가 `getCampuses(schoolId)`를 호출하도록 수정합니다.
    List<CampusResponseDto> getCampuses(Long schoolId);

    // 3. Controller가 `getDepartments(campusId, query)`를 호출하도록 수정합니다.
    List<DepartmentResponseDto> getDepartments(Long campusId, String query);

    // 4. [추가] 혹시 MajorType으로 필터링하는 로직을 나중에 추가할 수 있으니,
    //    SchoolServiceImpl과의 일관성을 위해 파라미터 이름을 명확히 합니다.
    //    (이 부분은 이미 사용자님이 주신 코드로도 충분합니다.)
}