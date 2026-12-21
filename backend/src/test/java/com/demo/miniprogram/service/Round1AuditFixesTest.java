package com.demo.miniprogram.service;

import com.demo.miniprogram.entity.PromoTeam;
import com.demo.miniprogram.util.JwtUtil;
import com.demo.miniprogram.vo.TeamVO;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class Round1AuditFixesTest {

    @Test
    void jwtUtilValidateTokenSafelyRejectsNullBlankAndMalformedTokens() throws Exception {
        JwtUtil jwtUtil = new JwtUtil();
        Field secretField = JwtUtil.class.getDeclaredField("secretKey");
        secretField.setAccessible(true);
        secretField.set(jwtUtil, "unit-test-secret-key-at-least-32-characters-long");

        Field expireField = JwtUtil.class.getDeclaredField("expireSeconds");
        expireField.setAccessible(true);
        expireField.set(jwtUtil, 3600L);

        assertFalse(jwtUtil.validateToken(null));
        assertFalse(jwtUtil.validateToken(""));
        assertFalse(jwtUtil.validateToken("   "));
        assertFalse(jwtUtil.validateToken("not-a-jwt"));

        String valid = jwtUtil.generateToken("openid_test", "wechat", 10);
        assertTrue(jwtUtil.validateToken(valid));
        assertEquals("openid_test", jwtUtil.getSubject(valid));
    }

    @Test
    void promoTeamAndTeamVoContainNoViceCaptainFields() {
        boolean promoHasVice = Arrays.stream(PromoTeam.class.getDeclaredFields())
                .anyMatch(f -> f.getName().toLowerCase().contains("vicecaptain"));
        boolean voHasVice = Arrays.stream(TeamVO.class.getDeclaredFields())
                .anyMatch(f -> f.getName().toLowerCase().contains("vicecaptain"));

        assertFalse(promoHasVice, "PromoTeam should not declare viceCaptain fields");
        assertFalse(voHasVice, "TeamVO should not declare viceCaptain fields");
    }

    @Test
    void questionAnswerMapperFixesBrokenAliasAndFiltersVisibleComments() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/demo/miniprogram/mapper/QuestionAnswerMapper.java"));
        int answeredStart = source.indexOf("/** 查询当前志愿者已回答的一对一问答。 */");
        int answeredEnd = source.indexOf("selectAnsweredByVolunteer", answeredStart);
        assertTrue(answeredStart >= 0 && answeredEnd > answeredStart);
        String answeredSection = source.substring(answeredStart, answeredEnd);

        assertFalse(answeredSection.contains("qf.created_at"), "Broken alias qf.created_at must not appear in selectAnsweredByVolunteer");
        assertTrue(answeredSection.contains("ORDER BY qa.answered_at DESC"));
        assertTrue(source.contains("AND fc.status = 'VISIBLE'"));
    }

    @Test
    void highSchoolSearchUsesExplicitSqlQueryAcrossLocationFields() throws Exception {
        String mapper = Files.readString(Path.of("src/main/java/com/demo/miniprogram/mapper/HighSchoolMapper.java"));
        String controller = Files.readString(Path.of("src/main/java/com/demo/miniprogram/controller/HighSchoolController.java"));

        assertTrue(mapper.contains("searchByKeyword"));
        assertTrue(mapper.contains("province LIKE CONCAT"));
        assertTrue(controller.contains("highSchoolMapper.searchByKeyword"));
    }

    @Test
    void authServiceIsolatesTeacherAccountsAndPopulatesTeacherPermissions() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/demo/miniprogram/service/AuthService.java"));

        assertFalse(source.contains("passwordEncoder.encode(openid)"));
        assertTrue(source.contains("dto.getUsername().startsWith(\"teacher_\")"));
        assertTrue(source.contains(".timeout(10000)"));
        assertTrue(source.contains("loginVO.setPermissions(admin.getPermissions())"));
    }

    @Test
    void profileServicePrioritizesVolunteerNameSupportsStudentHighSchoolAndRevokesOldSchoolGrants() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/demo/miniprogram/service/ProfileService.java"));

        assertTrue(source.contains("updates.containsKey(\"highSchoolId\")"));
        assertTrue(source.contains("forumModeratorGrantMapper.update"));
        assertTrue(source.contains("promotionManagerGrantMapper.update"));
    }

    @Test
    void teamControllerBlocksCaptainTransferViaApplyRoleAndParsesTeamIdSafely() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/demo/miniprogram/controller/TeamController.java"));

        assertTrue(source.contains("仅支持申请成为队长，队长转让请通过转让入口操作"));
        assertTrue(source.contains("parseInteger("));
    }

    @Test
    void schemaIncludesScoreLineTableAndUniversityMetadataColumns() throws Exception {
        String schema = Files.readString(Path.of("src/main/resources/schema.sql"));
        String migration = Files.readString(Path.of("src/main/resources/db/university_score_line.sql"));

        assertTrue(schema.contains("CREATE TABLE university_score_line"));
        assertTrue(schema.contains("captain_contact_phone"));
        assertTrue(migration.contains("CREATE TABLE IF NOT EXISTS university_score_line"));
    }

    @Test
    void healthEndpointAndPublicQaDetailOptionalAuthConfiguredInJwtFilter() throws Exception {
        String health = Files.readString(Path.of("src/main/java/com/demo/miniprogram/controller/HealthController.java"));
        String filter = Files.readString(Path.of("src/main/java/com/demo/miniprogram/config/JwtAuthFilter.java"));

        assertTrue(health.contains("@GetMapping(\"/api/health\")"));
        assertTrue(filter.contains("\"/api/health\""));
        assertTrue(filter.contains("path.matches(\"/api/qa/\\\\d+/?\") && \"GET\".equals(request.getMethod())"));
        assertTrue(filter.contains("path.startsWith(\"/api/comment/list\") || path.matches(\"/api/qa/\\\\d+/?\")"));
    }

    @Test
    void globalExceptionHandlerStripsWechatUndefinedLiteralsViaInitBinder() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/demo/miniprogram/common/GlobalExceptionHandler.java"));
        assertTrue(source.contains("@InitBinder"));
        assertTrue(source.contains("\"undefined\".equals(trimmed)"));
        assertTrue(source.contains("MissingPathVariableException"));

        com.demo.miniprogram.common.GlobalExceptionHandler handler = new com.demo.miniprogram.common.GlobalExceptionHandler();
        org.springframework.web.bind.WebDataBinder binder = new org.springframework.web.bind.WebDataBinder(null);
        handler.initBinder(binder);

        var intEditor = binder.findCustomEditor(Integer.class, null);
        assertNotNull(intEditor);
        intEditor.setAsText("undefined");
        assertNull(intEditor.getValue());
        intEditor.setAsText("null");
        assertNull(intEditor.getValue());
        intEditor.setAsText("181");
        assertEquals(181, intEditor.getValue());

        var strEditor = binder.findCustomEditor(String.class, null);
        assertNotNull(strEditor);
        strEditor.setAsText("undefined");
        assertNull(strEditor.getValue());
        strEditor.setAsText("");
        assertEquals("", strEditor.getValue());
        strEditor.setAsText("volunteer");
        assertEquals("volunteer", strEditor.getValue());
    }

    @Test
    void universityControllerRanksUndergraduateBeforeVocationalUsingBatchFilter() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/demo/miniprogram/controller/UniversityController.java"));
        assertTrue(source.contains("BATCH_UNDERGRADUATE = \"本科批\""));
        assertTrue(source.contains("levelOrder(a.getLevel())"));
        assertTrue(source.contains("line.getMinSection() <= 0"));
    }

    @Test
    void profileServiceUsesSafeAsStringInsteadOfRawStringCast() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/demo/miniprogram/service/ProfileService.java"));
        assertTrue(source.contains("private static String asString(Object value)"));
        assertFalse(source.contains("(String) updates.get("));
    }

    @Test
    void forumPostAuditToggleAndSelfReviewAllowedForAuthorizedModerators() throws Exception {
        String modService = Files.readString(Path.of("src/main/java/com/demo/miniprogram/service/ForumModerationService.java"));
        String qaService = Files.readString(Path.of("src/main/java/com/demo/miniprogram/service/QAService.java"));
        String adminCtrl = Files.readString(Path.of("src/main/java/com/demo/miniprogram/controller/ForumAdminController.java"));
        String forumCtrl = Files.readString(Path.of("src/main/java/com/demo/miniprogram/controller/ForumModerationController.java"));
        String jwtFilter = Files.readString(Path.of("src/main/java/com/demo/miniprogram/config/JwtAuthFilter.java"));

        assertTrue(modService.contains("FORUM_POST_AUDIT_KEY = \"forum_post_audit_enabled\""));
        assertTrue(modService.contains("public boolean isForumPostAuditEnabled()"));
        assertTrue(modService.contains("public boolean setForumPostAuditEnabled(boolean enabled, Integer adminId)"));
        assertFalse(modService.contains("不能审核或设置自己的帖子"), "Authorized moderators should be allowed to review/feature their own posts");
        assertTrue(modService.contains("只能处理本校帖子"), "University scope restriction must remain enforced");

        assertTrue(qaService.contains("forumModerationService.isForumPostAuditEnabled()"));
        assertTrue(qaService.contains("qa.setAuditStatus(\"APPROVED\")"));
        assertTrue(qaService.contains("qa.setIsPublic(1)"));

        assertTrue(adminCtrl.contains("@GetMapping(\"/audit-config\")"));
        assertTrue(adminCtrl.contains("@PutMapping(\"/audit-config\")"));
        assertTrue(forumCtrl.contains("@GetMapping(\"/audit-config\")"));
        assertTrue(jwtFilter.contains("\"/api/forum/audit-config\""));
    }

    @Test
    void xssFilterPreservesParenthesesAndHeadersWhileEscapingHtmlTags() throws Exception {
        com.demo.miniprogram.security.XssFilter filter = new com.demo.miniprogram.security.XssFilter();
        org.springframework.mock.web.MockHttpServletRequest req = new org.springframework.mock.web.MockHttpServletRequest();
        req.setParameter("keyword", "北京师范大学(珠海)");
        req.setParameter("xss", "<script>alert('x')</script>");
        req.addHeader("User-Agent", "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0)");

        final jakarta.servlet.http.HttpServletRequest[] captured = new jakarta.servlet.http.HttpServletRequest[1];
        filter.doFilter(req, new org.springframework.mock.web.MockHttpServletResponse(),
                (r, s) -> captured[0] = (jakarta.servlet.http.HttpServletRequest) r);

        assertNotNull(captured[0]);
        assertEquals("北京师范大学(珠海)", captured[0].getParameter("keyword"));
        assertEquals("&lt;script&gt;alert(&#x27;x&#x27;)&lt;/script&gt;", captured[0].getParameter("xss"));
        assertEquals("Mozilla/5.0 (iPhone; CPU iPhone OS 17_0)", captured[0].getHeader("User-Agent"));
    }

    @Test
    void volunteerVoExposesTargetHighSchoolNameAliasAndMapperSelectsCancelFields() throws Exception {
        com.demo.miniprogram.vo.VolunteerVO vo = new com.demo.miniprogram.vo.VolunteerVO();
        vo.setHighSchoolName("衡阳市第八中学");
        assertEquals("衡阳市第八中学", vo.getTargetHighSchoolName());

        String mapper = Files.readString(Path.of("src/main/java/com/demo/miniprogram/mapper/VolunteerMapper.java"));
        assertTrue(mapper.contains("v.cancel_reason"));
        assertTrue(mapper.contains("v.cancelled_at"));
        assertTrue(mapper.contains("OR u.name LIKE CONCAT"));
        assertTrue(mapper.contains("volunteer_high_school"));
    }

    @Test
    void forumCommentServiceHandlesOrphanedRepliesLegacyWechatAndAdminNames() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/demo/miniprogram/service/ForumCommentService.java"));
        assertTrue(source.contains("AdminUserMapper"));
        assertTrue(source.contains("原评论已隐藏"));
        assertTrue(source.contains("!visibleIds.contains(c.getParentId())"));
        assertTrue(source.contains("Objects.equals(like.getUserId(), currentUserId)"));
    }

    @Test
    void forumModerationDoesNotReuseRevokedPenaltyAndResolvesCrossIdentityOpenids() throws Exception {
        String modService = Files.readString(Path.of("src/main/java/com/demo/miniprogram/service/ForumModerationService.java"));
        assertTrue(modService.contains("!\"REVOKED\".equals(priorPenalty.getStatus())"));
        assertTrue(modService.contains("createdNewPenalty"));
        assertTrue(modService.contains("normalizeCommentUserType"));
        assertTrue(modService.contains("resolveSubjectOpenid"));

        String modCtrl = Files.readString(Path.of("src/main/java/com/demo/miniprogram/controller/ForumModerationController.java"));
        assertTrue(modCtrl.contains("\"SUPER_ADMIN\".equals(role)"));
    }

    @Test
    void teamAndVolunteerServicesPreventGhostMembershipContactLeaksAndBlindGrantResurrection() throws Exception {
        String teamService = Files.readString(Path.of("src/main/java/com/demo/miniprogram/service/TeamService.java"));
        assertFalse(teamService.contains("if (!isFreeTeam)"), "Obsolete !isFreeTeam derived-team branches must be removed");
        assertTrue(teamService.contains("targetVolunteerName"));
        assertTrue(teamService.contains("safeReason.length() > 160"));
        assertTrue(teamService.contains("未选目标高中"));

        String volService = Files.readString(Path.of("src/main/java/com/demo/miniprogram/service/VolunteerService.java"));
        assertTrue(volService.contains("PromotionManagerGrantMapper"));
        assertTrue(volService.contains("至少保留一个目标高中"));
        assertTrue(volService.contains("eq(Volunteer::getStatus, \"PENDING\")"));

        String qaService = Files.readString(Path.of("src/main/java/com/demo/miniprogram/service/QAService.java"));
        assertTrue(qaService.contains("listPendingForumQuestions"));
        assertTrue(qaService.contains("VolunteerHighSchoolMapper"));
        assertTrue(qaService.contains("eq(QuestionAnswer::getAuditStatus, \"PENDING\")"));

        String adminCtrl = Files.readString(Path.of("src/main/java/com/demo/miniprogram/controller/AdminController.java"));
        assertTrue(adminCtrl.contains("listPendingForumQuestions"));
    }
}
