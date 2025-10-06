---

## 1️⃣ 회원가입 (Multi-step)

| 화면/기능 | 엔드포인트 | Method | 요청(Request) | 응답(Response) | 설명 |
| --- | --- | --- | --- | --- | --- |
| 학교 검색 | `/schools?query=hongik` | GET | query: 학교명 일부 | [{school_id, name}] | Drop-down용, 입력 시 필터링 |
| 캠퍼스 조회 | `/schools/{school_id}/campuses` | GET | - | [{campus_id, name}] | 선택한 학교의 캠퍼스 목록 |
| 이메일 인증번호 발송 | `/auth/email/send` | POST | {email, campus_id} | {success: true} | 인증번호 이메일 발송, 이미 가입된 이메일이면 에러 |
| 이메일 인증 확인 | `/auth/email/verify` | POST | {email, code} | {verified: true/false} | 코드 일치 여부 확인 |
| 프로필/비밀번호 설정 | `/auth/register/profile` | POST | {nickname, password, password_confirm, profile_image_url?} | {success: true} | 닉네임 UNIQUE 확인, 비밀번호 조건 확인 |
| 추가 정보 입력 | `/auth/register/info` | POST | {user_type, department_id, entrance_year, grade, enrollment_status} | {success: true, token, refresh_token} | 완료 시 로그인 상태, JWT 반환 |

---

## 2️⃣ 로그인/세션

| 기능 | 엔드포인트 | Method | 요청 | 응답 | 설명 |
| --- | --- | --- | --- | --- | --- |
| 로그인 | `/auth/login` | POST | {email, password} | {token, refresh_token, user_info} | JWT 발급 |
| 토큰 재발급 | `/auth/refresh` | POST | {refresh_token} | {token, refresh_token} | Refresh token 기반 재발급 |
| 로그아웃 | `/auth/logout` | POST | {refresh_token} | {success: true} | Refresh token 만료 처리 |

---

## 3️⃣ 홈 화면

| 기능 | 엔드포인트 | Method | 요청 | 응답 | 설명 |
| --- | --- | --- | --- | --- | --- |
| 홈 데이터 조회 | `/home` | GET | JWT Header | {school, campus, nickname, profile_image, mascot_image, ai_greeting, boards:[{board_id, name, latest_post}], notices:[{notice_id, title, created_at}]} | 로그인 시 홈 화면 데이터 |
| 공지사항 최신 5개 | `/notices/latest?limit=5` | GET | JWT Header | [{notice_id, title, created_at}] | 홈 화면용 |

---

## 4️⃣ 유저 페이지

| 기능 | 엔드포인트 | Method | 요청 | 응답 | 설명 |
| --- | --- | --- | --- | --- | --- |
| 유저 조회 | `/users/me` | GET | JWT Header | {nickname, profile_image_url, email, user_type, department, entrance_year, grade, enrollment_status} | 유저 상세 정보 |
| 유저 정보 수정 | `/users/me` | PATCH | {nickname?, profile_image_url?, user_type?, department_id?, entrance_year?, grade?, enrollment_status?} | {success: true} | 이메일/학교명 제외 수정 가능 |
| 계정 탈퇴 | `/users/me` | DELETE | JWT Header | {success: true} | 논리 삭제 + 탈퇴 처리 |

---

## 5️⃣ AI 화면

| 기능 | 엔드포인트 | Method | 요청 | 응답 | 설명 |
| --- | --- | --- | --- | --- | --- |
| AI 질문 | `/ai/ask` | POST | {question} | {answer, ai_history_id, created_at} | 질문에 대한 AI 답변 |
| AI 히스토리 조회 | `/ai/history` | GET | JWT Header | [{ai_history_id, question, answer, created_at}] | 최근 대화 기록, 스크롤 가능 |
| AI 답변 신고 | `/reports` | POST | {target_type: 'AI_RESPONSE', target_id: ai_history_id, reason_id, description?} | {success: true} | 신고 |

---

## 6️⃣ 커뮤니티

| 기능 | 엔드포인트 | Method | 요청 | 응답 | 설명 |
| --- | --- | --- | --- | --- | --- |
| 게시판 목록 | `/boards` | GET | JWT Header | [{board_id, name, latest_post}] | 홈/커뮤니티용 |
| 게시판 글 목록 | `/boards/{board_id}/posts` | GET | {search?, sort?, page?, limit?} | [{post_id, title, content, like_count, comment_count, is_anonymous, created_at, user_info}] | 최신순 기본 |
| 글 작성 | `/boards/{board_id}/posts` | POST | {title, content, is_anonymous} | {post_id, success: true} | 작성 완료 후 post_id 반환 |
| 글 상세 조회 | `/posts/{post_id}` | GET | - | {post_id, title, content, like_count, comment_count, is_anonymous, is_edited, created_at, updated_at, user_info, comments[]} | 댓글 포함 |
| 글 수정/삭제 | `/posts/{post_id}` | PATCH | {title?, content?, is_anonymous?, is_deleted?} | {success: true} | 작성자만 가능 |
| 글 좋아요 | `/posts/{post_id}/like` | POST | - | {success: true, like_count} | 좋아요 추가/제거 |
| 댓글 작성 | `/posts/{post_id}/comments` | POST | {content, is_anonymous} | {comment_id, success: true} |  |
| 댓글 삭제 | `/comments/{comment_id}` | PATCH | {is_deleted?} | {success: true} | 작성자만 가능 |
| 댓글 좋아요 | `/comments/{comment_id}/like` | POST | - | {success: true, like_count} | 좋아요 추가/제거 |
| 댓글 신고 | `/reports` | POST | {target_type:'COMMENT', target_id: comment_id, reason_id, description?} | {success:true} |  |

---

## 7️⃣ 공지사항

| 기능 | 엔드포인트 | Method | 요청 | 응답 | 설명 |
| --- | --- | --- | --- | --- | --- |
| 공지 목록 | `/notices` | GET | {search?, page?, limit?} | [{notice_id, title, content_preview, created_at}] | 최신순 |
| 공지 상세 | `/notices/{notice_id}` | GET | - | {title, content, created_at} |  |

---

## 8️⃣ 신고/신고사유

| 기능 | 엔드포인트 | Method | 요청 | 응답 | 설명 |
| --- | --- | --- | --- | --- | --- |
| 신고사유 목록 | `/report-reasons?target_type=POST` | GET | target_type | [{reason_id, reason_name, description}] | Drop-down용 |
| 신고 등록 | `/reports` | POST | {target_type, target_id, reason_id, description?} | {success: true} | 글, 댓글, AI 답변, 유저 신고 |

---

이 설계는 **화면 흐름, 다단계 회원가입, JWT 기반 인증, AI/커뮤니티/공지사항, 신고 처리**까지 모두 포함했습니다.

원하시면 제가 **Mermaid 기반의 API Flow Diagram**으로 시각화해서 **화면 → 엔드포인트 흐름**까지 바로 볼 수 있게 만들어 드릴 수도 있습니다.

혹시 그거까지 해드릴까요?
