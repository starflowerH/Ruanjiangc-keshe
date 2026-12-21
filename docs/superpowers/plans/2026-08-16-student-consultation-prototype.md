# Student Consultation Prototype Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a standalone, interactive HTML prototype for the student consultation journey.

**Architecture:** One self-contained HTML file holds semantic page markup, responsive CSS, local mock data, and small event handlers. It reads existing university logo files from the repository and remains separate from the UniApp application.

**Tech Stack:** HTML, CSS, vanilla JavaScript.

---

### Task 1: Create the interactive consultation prototype

**Files:**
- Create: `prototype/index.html`

- [ ] **Step 1: Define the desired static contract**

The page must include the student-facing title, four tab destinations, consultation actions, an accessible dialog, and a submission status element.

- [ ] **Step 2: Implement the responsive page shell**

Create a 390px mobile application surface that expands naturally on narrow viewports and uses the current project's blue campus palette.

- [ ] **Step 3: Implement interactions**

Use event listeners to switch views, filter recommended students, open/close the consultation dialog, populate the recipient, and acknowledge submitted questions.

- [ ] **Step 4: Verify in a browser**

Open the page at a mobile viewport, exercise navigation and question submission, and inspect the captured screen for clipped text or overlap.
