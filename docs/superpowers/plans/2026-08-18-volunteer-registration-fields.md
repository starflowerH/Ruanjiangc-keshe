# Volunteer Registration Fields Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Collect and persist complete volunteer registration data while allowing either a phone number or email address and an optional target high school.

**Architecture:** Extend the `volunteer` data contract through a non-destructive SQL migration, DTO/entity/service validation, and the existing Vue registration page. The backend remains authoritative for validation; the frontend gives immediate field-level guidance.

**Tech Stack:** Vue 3/uni-app, Spring Boot, MyBatis-Plus, MySQL, Node contract tests.

---

### Task 1: Define the registration contract

**Files:**
- Modify: `backend/src/main/java/com/demo/miniprogram/dto/VolunteerApplyDTO.java`
- Modify: `backend/src/main/java/com/demo/miniprogram/entity/Volunteer.java`
- Modify: `backend/src/main/resources/db/volunteer_registration_fields.sql`
- Test: `tests/volunteer-registration-fields.test.cjs`

- [ ] Add a failing contract test requiring `studentNo`, `gender`, `email`, nullable phone, and nullable target high school.
- [ ] Add DTO/entity properties and an idempotent migration that adds the three columns and makes `phone` nullable.
- [ ] Run the contract test until it passes.

### Task 2: Enforce server-side submission rules

**Files:**
- Modify: `backend/src/main/java/com/demo/miniprogram/service/VolunteerService.java`
- Test: `tests/volunteer-registration-fields.test.cjs`

- [ ] Add a failing contract test for server-side phone-or-email validation and optional-high-school persistence.
- [ ] Require name, university, student number, gender, grade, and major; require at least one valid contact method; write a high-school relation only when an ID exists.
- [ ] Run the contract test until it passes.

### Task 3: Replace the mini-program form fields

**Files:**
- Modify: `src/pages/volunteer/register.vue`
- Test: `tests/volunteer-registration-fields.test.cjs`

- [ ] Add a failing contract test for the exact required controls and submission fields.
- [ ] Replace nickname/WeChat collection with real name, student number, gender, phone, and email; make target high school optional; validate the same requirements before submitting.
- [ ] Run the contract test until it passes.

### Task 4: Verify the integrated change

**Files:**
- Test: `tests/volunteer-registration-fields.test.cjs`
- Test: `tests/volunteer-ui-contract.test.cjs`

- [ ] Run both contracts and build the WeChat mini-program package.
- [ ] Inspect the migration for destructive statements and confirm it contains only additive/altering operations.
