# Volunteer Identity Entry Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Drive the personal-center identity entry from the backend volunteer application status, showing application before approval and verified identity information after approval.

**Architecture:** Reuse the existing volunteer application APIs and expose their status through the existing profile response. The shared volunteer UI derives its label, detail type, and submit behavior from `profileData.volunteerStatus`, while retaining the verified volunteer profile view after approval.

**Tech Stack:** Vue 3 / uni-app, existing request wrapper, Spring Boot, MyBatis-Plus.

---

### Task 1: Confirm the existing application contract

**Files:**
- Inspect: `src/api/enrollment.js`
- Inspect: `backend/src/main/java/com/demo/miniprogram/controller/VolunteerController.java`
- Inspect: `backend/src/main/java/com/demo/miniprogram/service/VolunteerService.java`

- [x] Verify the existing `POST /api/volunteer/apply` and `GET /api/volunteer/my-apply` response fields and statuses.
- [x] Reuse those endpoints instead of adding a duplicate endpoint.

### Task 2: Normalize profile status data

**Files:**
- Modify: `backend/src/main/java/com/demo/miniprogram/service/ProfileService.java`
- Test: `backend/src/test/java/com/demo/miniprogram/service/ProfileServiceContractTest.java`

- [x] Ensure `/api/profile/my` always returns `volunteerStatus` as `APPROVED`, `PENDING`, `REJECTED`, `CANCELLED`, or `NONE` for the current user.
- [x] Preserve existing university, target high school, and verified profile fields.

### Task 3: Connect the personal-center entry

**Files:**
- Modify: `src/components/VolunteerCommunityPrototype.vue`
- Modify: `src/api/enrollment.js`
- Test: `tests/volunteer-ui-contract.test.cjs`

- [x] Compute whether the latest status is approved.
- [x] Render `志愿者报名` before approval and `报名与身份信息` after approval.
- [x] Open the existing application form before approval and the existing verified-information view after approval.
- [x] Submit application fields through the existing registration page and refresh profile status through `getMyEnrollment`.

### Task 4: Verify the integration

**Files:**
- Verify: `src/components/VolunteerCommunityPrototype.vue`
- Verify: `dist/build/mp-weixin`

- [x] Run `node tests/volunteer-ui-contract.test.cjs`.
- [x] Run `npm.cmd run build:mp-weixin` and confirm `DONE  Build complete.`.
