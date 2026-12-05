# API 목록

컨트롤러 코드에서 뽑은 엔드포인트 목록이다. 요청·응답 형식은 서버를 띄운 뒤 Swagger UI(`/swagger-ui/index.html`)에서 본다.

- 인증이 필요한 API는 `Authorization: Bearer <accessToken>` 헤더를 쓴다.
- `/v2/campuses/{campusId}/...`는 로그인 없이 볼 수 있는 공개용이다. 상세 조회처럼 "비활성화"로 표시된 것은 정책상 막아 두었다.
- `[관리자]`, `[학생회]`가 붙은 API는 해당 권한이 있어야 한다.

## 인증

| Method | Path | 설명 |
|---|---|---|
| POST | `/auth/social/login` | 소셜 로그인 (구글, 카카오, 애플) |
| POST | `/auth/email/send` | 회원가입 1단계: 학교 이메일 인증번호 발송 |
| POST | `/auth/email/verify` | 회원가입 2단계: 이메일 인증번호 확인 |
| POST | `/auth/register/profile` | 회원가입 3단계: 프로필 설정 |
| POST | `/auth/register/info` | 회원가입 4단계: 추가 정보 입력 (최종) |
| POST | `/auth/login` | 일반 이메일 로그인 |
| POST | `/auth/logout` | 로그아웃 |
| POST | `/auth/refresh` | 토큰 재발급 |
| POST | `/auth/password/send-code` | 비밀번호 찾기 1단계: 인증번호 발송 |
| POST | `/auth/password/verify-code` | 비밀번호 찾기 2단계: 인증번호 확인 |
| POST | `/auth/password/reset` | 비밀번호 찾기 3단계: 새 비밀번호 재설정 |

## 학교, 캠퍼스, 학과

| Method | Path | 설명 |
|---|---|---|
| GET | `/schools` | 학교 이름 검색 |
| GET | `/schools/{schoolId}/campuses` | 캠퍼스 목록 조회 |
| GET | `/campuses/{campusId}/departments` | 학과 목록 조회 |

## 약관

| Method | Path | 설명 |
|---|---|---|
| GET | `/terms` | 활성화된 약관 목록 조회 (카테고리별) |

## 내 정보

| Method | Path | 설명 |
|---|---|---|
| GET | `/users/me` | 내 정보 조회 (마이페이지) |
| PATCH | `/users/me` | 내 정보 수정 |
| DELETE | `/users/me` | 회원 탈퇴 (논리 삭제) |
| GET | `/users/me/posts` | 내가 쓴 게시글 목록 조회 |
| GET | `/users/me/comments` | 내가 쓴 댓글 목록 조회 |
| GET | `/users/me/liked-posts` | 내가 좋아요 한 게시글 목록 |
| GET | `/users/me/liked-comments` | 내가 좋아요 한 댓글 목록 |
| PATCH | `/users/me/profile-image` | 프로필 이미지 업로드/변경 |
| PATCH | `/users/me/student-id` | 내 학생증 이미지 등록/수정 |
| PATCH | `/users/me/password` | 비밀번호 변경 |
| GET | `/users/me/scrapped-notices` | 내가 스크랩한 공지사항 목록 |
| GET | `/users/me/scrapped-posts` | 내가 스크랩한 게시글 목록 |
| GET | `/users/me/petitions` | 내가 작성한 청원 목록 |
| GET | `/users/me/signed-petitions` | 내가 동의한 청원 목록 |
| PATCH | `/users/me/character` | 내 메인 캐릭터 변경 |
| PATCH | `/users/me/terms/{termId}` | 선택 약관 동의/철회 토글 |
| GET | `/users/me/terms` | 내 약관 동의 상태 조회 |

## 학업 정보

| Method | Path | 설명 |
|---|---|---|
| GET | `/users/me/academics` | 학기 및 성적/스펙 전체 조회 |
| POST | `/users/me/academics/semesters/{semesterId}/courses` | 과목 추가 (성적 입력) |
| PATCH | `/users/me/academics/courses/{courseId}` | 과목 수정 |
| DELETE | `/users/me/academics/courses/{courseId}` | 과목 삭제 |
| POST | `/users/me/academics/specs` | 스펙 추가 |
| DELETE | `/users/me/academics/specs/{specId}` | 스펙 삭제 |
| DELETE | `/users/me/academics/semesters/{semesterId}/reset` | 학기별 수업 정보 초기화 |
| PATCH | `/users/me/academics/requirements` | 졸업 요구 학점 수정 |

## AI 채팅

| Method | Path | 설명 |
|---|---|---|
| GET | `/ai/chat-rooms` | 내 채팅방 목록 조회 |
| GET | `/ai/chat-rooms/source` | 연결된 채팅방 존재 여부 확인 |
| POST | `/ai/v2/chat/stream` | AI에게 질문 (SSE 스트리밍). 이벤트 형식은 [docs/ai-response-spec](docs/ai-response-spec/README.md) 참고 |
| GET | `/ai/chat-rooms/{roomId}/messages` | 채팅 내역 조회 |
| POST | `/ai/messages/{messageId}/evaluations` | AI 답변 평가 |
| DELETE | `/ai/messages/{messageId}/evaluations` | AI 답변 평가 취소 |
| POST | `/ai/messages/{messageId}/interactions` | AI 인터랙션 로깅 (출처 클릭 등) |
| GET | `/ai/random-greeting` | 랜덤 인사말/캐릭터 조회 |
| GET | `/ai/chat-rooms/{roomId}` | 채팅방 상세 정보 조회 (헤더용) |
| PATCH | `/ai/chat-rooms/{roomId}/pin` | 채팅방 핀 토글 |
| PATCH | `/ai/chat-rooms/{roomId}/title` | 채팅방 제목 수정 |
| GET | `/ai/top-questions` | 캠퍼스별 AI 추천 질문 TOP 3 조회 |

## 캐릭터

| Method | Path | 설명 |
|---|---|---|
| GET | `/characters/campus/{campusId}` | 캠퍼스별 캐릭터 목록 조회 |

## 게시판

| Method | Path | 설명 |
|---|---|---|
| GET | `/boards` | 게시판 목록 조회 및 필터링 |
| GET | `/boards/{boardId}` | 게시판 상세 조회 (글쓰기 양식 조회) |
| POST | `/boards/{boardId}/pin` | 게시판 핀(고정) 토글 |

## 게시글

| Method | Path | 설명 |
|---|---|---|
| GET | `/boards/{boardId}/posts` | 게시판별 게시글 목록 조회 |
| GET | `/posts` | 전체 게시글 목록 조회 (통합 검색) |
| GET | `/posts/{postId}` | 게시글 상세 조회 |
| POST | `/boards/{boardId}/posts` | 게시글 작성 (이미지 포함) |
| PATCH | `/posts/{postId}` | 게시글 수정 |
| DELETE | `/posts/{postId}` | 게시글 삭제 |
| GET | `/posts/hot` | 인기글 목록 조회 |
| POST | `/posts/{postId}/scrap` | 게시글 스크랩 토글 |

## 댓글

| Method | Path | 설명 |
|---|---|---|
| POST | `/posts/{postId}/comments` | 댓글/대댓글 작성 |
| PATCH | `/comments/{commentId}` | 댓글/대댓글 수정 |
| DELETE | `/comments/{commentId}` | 댓글/대댓글 삭제 (논리 삭제) |

## 좋아요

| Method | Path | 설명 |
|---|---|---|
| POST | `/posts/{postId}/like` | 게시글 좋아요 토글 |
| POST | `/comments/{commentId}/like` | 댓글 좋아요 토글 |

## 공지

| Method | Path | 설명 |
|---|---|---|
| GET | `/notices/departments` | 공지사항 학과 필터 목록 조회 |
| GET | `/notices/categories` | 공지사항 카테고리 목록 조회 |
| GET | `/notices` | 공지사항 목록 조회 (다중 카테고리 필터링) |
| GET | `/notices/{noticeId}` | 공지사항 상세 조회 |
| POST | `/notices/{noticeId}/scrap` | 공지사항 스크랩 토글 |

## 청원

| Method | Path | 설명 |
|---|---|---|
| POST | `/petitions` | 청원 생성 (이미지 포함) |
| GET | `/petitions` | 청원 목록 조회 및 검색 |
| GET | `/petitions/{petitionId}` | 청원 상세 조회 |
| POST | `/petitions/{petitionId}/signatures` | 청원 동의 (서명) |
| GET | `/petitions/{petitionId}/signatures` | 청원 서명 목록 조회 (페이징) |
| POST | `/petitions/{petitionId}/answer` | [관리자/학생회] 청원 공식 답변 등록 |
| PATCH | `/petitions/{petitionId}/answer` | [관리자/학생회] 청원 공식 답변 수정 |
| PATCH | `/petitions/{petitionId}/status` | [관리자] 청원 상태 변경 |
| POST | `/petitions/{petitionId}/export` | [관리자/학생회] 청원 데이터 리포트 추출 (비동기) |
| GET | `/petitions/exports/{exportId}/reissue` | [관리자] 과거 청원 추출(Export) 내역 비밀번호 및 링크 재발급 |

## 신고

| Method | Path | 설명 |
|---|---|---|
| GET | `/reports/reasons` | 신고 사유 목록 조회 |
| POST | `/reports` | 신고 접수 |

## V2 게시판

| Method | Path | 설명 |
|---|---|---|
| GET | `/v2/campuses/{campusId}/boards` | 게시판 목록 조회 및 필터링 |
| GET | `/v2/campuses/{campusId}/boards/{boardId}` | 게시판 상세 조회 (비활성화) |

## V2 게시글

| Method | Path | 설명 |
|---|---|---|
| GET | `/v2/campuses/{campusId}/boards/{boardId}/posts` | 게시판별 게시글 목록 조회 |
| GET | `/v2/campuses/{campusId}/posts` | 전체 게시글 목록 조회 (통합 검색) |
| GET | `/v2/campuses/{campusId}/posts/hot` | 인기글 목록 조회 |
| GET | `/v2/campuses/{campusId}/posts/{postId}` | 게시글 상세 조회 (비활성화) |

## V2 공지

| Method | Path | 설명 |
|---|---|---|
| GET | `/v2/campuses/{campusId}/notices/departments` | 공지사항 학과 필터 목록 조회 |
| GET | `/v2/campuses/{campusId}/notices/categories` | 공지사항 카테고리 목록 조회 |
| GET | `/v2/campuses/{campusId}/notices` | 공지사항 목록 조회 (다중 카테고리 필터링) |
| GET | `/v2/campuses/{campusId}/notices/{noticeId}` | 공지사항 상세 조회 |

## V2 청원

| Method | Path | 설명 |
|---|---|---|
| GET | `/v2/campuses/{campusId}/petitions` | 청원 목록 조회 및 검색 |
| GET | `/v2/campuses/{campusId}/petitions/{petitionId}` | 청원 상세 조회 (비활성화) |
| GET | `/v2/campuses/{campusId}/petitions/{petitionId}/signatures` | 청원 서명 목록 조회 (비활성화) |
