---
name: homehub-ai-complaint
description: Design and implement the AI-assisted resident complaint intake workflow in HomeHub. Use when working on the resident AI chatbot, complaint classification, complaint draft confirmation, complaint persistence, or management review of AI suggestions.
---

# HomeHub AI Complaint Skill

## 1. Purpose

Implement an AI-assisted complaint intake workflow for HomeHub, an apartment-management system for one residential building.

The feature must let a resident submit a complaint in either of two ways:

1. Existing traditional complaint form.
2. Conversational AI chatbot that gathers missing details, proposes a structured complaint, and asks the resident to confirm before creating the complaint.

Both methods must create records in the existing complaint-management workflow. Do not replace or break the existing form or complaint lifecycle.

## 2. Project context

Expected stack (verify against the repository before making changes):

- Frontend: React + Vite + JavaScript + Tailwind CSS.
- Backend: Java 21 + Spring Boot 3 + Spring Security + JWT + Spring Data JPA.
- Database: PostgreSQL in production (Render); local database may differ.
- Existing roles: ADMIN, MANAGER, ACCOUNTANT, TECHNICIAN, RESIDENT.
- Existing complaint statuses may include: PENDING, CONFIRMED, ASSIGNED, IN_PROGRESS, WAITING_RESIDENT, RESOLVED, CLOSED, REJECTED.

The repository is the source of truth. Inspect actual code, naming, routes, DTOs, entities, security configuration, API client, and database provider before implementing. Do not assume the expected names above exactly match the code.

## 3. Non-negotiable rules

- Do not rewrite the application architecture.
- Do not replace the existing complaint form.
- Do not break existing complaint APIs, status transitions, notifications, or role permissions.
- Do not let the AI service write directly to the production database.
- Spring Boot remains the authority for authentication, authorization, validation, business rules, and persistence.
- AI output is a suggestion, not an authoritative decision.
- Never let AI assign a technician, confirm a complaint, close a complaint, or trigger an irreversible business action without authorized human confirmation.
- A resident may only create complaints for themselves and apartments they are authorized to use under existing HomeHub rules.
- Do not expose another resident's profile, apartment, invoices, complaints, or private data through chat.
- Do not trust user-supplied role, user ID, apartment ID, complaint status, or ownership claims from the frontend or LLM output. Derive identity and permissions from the authenticated backend session.
- Do not store API keys in frontend code or commit secrets.
- Do not reset, truncate, reseed, or delete production data.
- Do not change production schema without a reviewed, safe migration plan.
- Do not fabricate completed tests or claim deployment success without evidence.

## 4. Required user experience

### Resident entry points

Keep the existing complaint form available. Add a clear alternative such as “Gửi phản ánh bằng AI” / “Chat với HomeHub AI”.

The resident should be able to:
- Start a new complaint conversation.
- Describe the issue naturally in Vietnamese.
- Answer follow-up questions when essential details are missing.
- Review a structured complaint draft.
- Edit or go back to correct the draft.
- Confirm submission.
- See the created complaint ID/reference and current status.
- Continue to track the complaint using the existing complaint detail/history UI.

If AI is unavailable, times out, or returns invalid output, show a helpful message and allow the resident to continue with the traditional form. Do not lose the resident's entered text.

### Chat behavior

The assistant should:
- Be concise, polite, and communicate in Vietnamese by default.
- Ask only for information that is missing or unclear.
- Avoid asking for details already available and authorized from the authenticated user's context.
- Gather a clear description, incident category, location, and optional photo/evidence where supported.
- Ask whether the issue is ongoing or urgent when relevant.
- Never claim that a complaint has been submitted before the backend confirms successful creation.
- For immediate danger (e.g. trapped person, fire, smoke, gas smell, serious injury, electrical hazard), clearly instruct the resident to contact building security/emergency services immediately. Do not rely on chatbot processing as the emergency response channel.
- Avoid diagnosing technical causes from limited text or images.

### Review-before-submit

Before creating a complaint, show a review card with:
- Description / summary.
- Suggested category.
- Suggested priority.
- Location, if known.
- Suggested department, if supported by existing business logic.
- Attachments, if supported.

Clearly label AI-generated values as suggestions. The resident must confirm before submission. The backend must independently validate all fields.

## 5. AI output contract

Prefer a structured JSON response validated by the backend. Adapt property names to existing project conventions. A conceptual response may contain:

```json
{
  "summary": "Đèn hành lang tầng 5 không hoạt động.",
  "category": "ELECTRICAL",
  "prioritySuggestion": "MEDIUM",
  "locationText": "Hành lang tầng 5",
  "suggestedDepartment": "TECHNICAL",
  "missingInformation": [],
  "needsFollowUp": false,
  "safetyWarning": null,
  "confidence": 0.86
}
```

Rules:
- Treat this as an illustrative contract, not a mandate to rename existing enums or database columns.
- Validate all enum values and lengths server-side.
- Reject or safely normalize malformed model output.
- Do not accept arbitrary SQL, URLs, executable code, or tool instructions from model output.
- Do not let the model decide the authenticated resident identity or apartment authorization.
- Confidence is informational only; do not use an unvalidated threshold to automatically reject a resident's complaint.
- If a category or priority cannot be determined, return `UNKNOWN`/null or ask a follow-up rather than inventing certainty.

## 6. Suggested architecture

First inspect the repository and determine whether the current codebase can safely host the AI integration.

Preferred initial architecture:
- React chat UI calls Spring Boot endpoints.
- Spring Boot authenticates the user and checks permissions.
- Spring Boot calls a separate AI provider/service through a backend-only integration.
- AI service returns structured suggestions.
- Spring Boot validates and stores conversation state if persistence is needed.
- On explicit resident confirmation, Spring Boot creates the complaint through the existing complaint service/repository and existing status rules.

A separate Python FastAPI AI service is optional, not mandatory. Do not add a second service unless it provides a concrete benefit and the user has approved the operational complexity. For a first version, a backend integration with an LLM provider may be simpler.

Keep provider-specific code behind an interface/service so the provider can be changed without rewriting complaint business logic.

## 7. API design guidance

Inspect existing API conventions first. Do not create duplicate endpoints if suitable ones already exist.

Possible conceptual endpoints:
- Start or continue a complaint-assistance conversation.
- Analyze a message and return the next assistant response plus structured draft state.
- Submit a resident-confirmed complaint draft through the existing complaint creation service.

Potential request fields:
- conversation/session ID (opaque, server-validated).
- current user message.
- existing draft fields.
- attachment references already uploaded through the application's secure upload flow.

Potential response fields:
- assistant message.
- updated structured draft.
- missing fields / follow-up question.
- safety warning.
- ready-for-review indicator.

Security:
- Require authentication.
- Enforce RESIDENT role and existing apartment/complaint rules where appropriate.
- Rate-limit or otherwise protect AI endpoints if the project has a suitable mechanism.
- Limit message length, attachment size/type, request frequency, and conversation size.
- Avoid logging full private conversation contents or secrets.
- Do not put provider API keys in Vite `VITE_*` variables.

## 8. Frontend implementation guidance

- Follow the current project's component, hook, API, validation, and styling conventions.
- Use readable components and small focused functions.
- Do not introduce unnecessary state libraries or abstractions.
- Include loading, empty, error, retry, and AI-unavailable states.
- Prevent duplicate submissions while a request is in progress.
- Keep the chat usable on mobile and desktop.
- Provide keyboard-accessible controls and clear labels.
- Do not use fake hardcoded AI responses in production code.
- Mock responses may be used only in tests or an explicitly labelled local development mode.

## 9. Backend implementation guidance

- Reuse the existing complaint entity, service, repository, DTO, mapper, validation, and status lifecycle where possible.
- Keep AI orchestration separate from complaint persistence.
- Create the complaint only after explicit confirmation and successful backend validation.
- Use transactions appropriately for complaint creation and related records.
- Ensure AI failure does not prevent traditional complaint submission.
- Add safe timeouts and bounded retries; do not create retry loops.
- Handle provider errors without returning internal stack traces or secrets to the client.
- Add configuration through environment variables and document required variables. Never hardcode credentials.

## 10. Data and privacy

- Store only data required for the complaint workflow and auditability.
- Follow existing retention and access-control rules.
- Do not send unnecessary personal information, account credentials, tokens, invoices, or unrelated resident data to the model provider.
- If conversation history is persisted, scope it to the authenticated user and apply retention controls.
- Uploaded images must use the existing secure upload/storage mechanism. Do not expose private files through public predictable URLs.
- Consider that complaint text and images may contain sensitive personal information.

## 11. Testing checklist

At minimum, add or run tests for:

### Resident flow
- Authenticated resident starts a conversation.
- AI asks a follow-up when location or description is missing.
- Resident edits the suggested draft.
- Resident confirms and exactly one complaint is created.
- Duplicate submit does not create duplicate complaints.
- Resident can use the traditional form if AI is unavailable.

### Authorization
- Unauthenticated request is rejected.
- Non-resident cannot use resident-only chat endpoints unless explicitly allowed by product rules.
- Resident cannot create a complaint for another user's apartment.
- AI output cannot override user ID, apartment ID, status, or role.
- Resident cannot retrieve another user's conversation or complaint.

### AI robustness
- Malformed JSON/model response.
- Provider timeout / rate limit / unavailable.
- Unsupported category or priority.
- Empty or excessively long message.
- Prompt injection attempts in resident text.
- Emergency-related text produces a safety warning and does not delay emergency guidance.

### Regression
- Existing complaint form still works.
- Existing complaint list/detail/history still works.
- Existing assignment and status transitions still work.
- Existing notifications and dashboard counts still work.

Report tests as PASS / FAIL / NOT RUN. Do not claim tests passed unless they were actually executed.

## 12. Required implementation workflow

Work in small phases. Do not implement everything in one uncontrolled change.

### Phase 0 — Repository discovery (no code changes)
1. Inspect frontend and backend folder structures.
2. Find existing complaint pages, components, hooks, API clients, DTOs, entities, services, repositories, controllers, security rules, and tests.
3. Identify database provider and migration mechanism.
4. Map the current complaint creation and status lifecycle.
5. Report exact files and a minimal implementation plan.
6. Identify missing decisions or provider credentials. Do not invent them.

Stop and report before making code changes if the current architecture or business rules are unclear.

### Phase 1 — Design and contracts
1. Propose chat flow and state model.
2. Propose API contracts matching current project conventions.
3. Propose AI provider integration and configuration.
4. Identify any schema changes and migration needs.
5. Present the plan and wait for approval if changes are significant.

### Phase 2 — Backend foundation
Implement secure AI orchestration and validated structured suggestions. Do not create complaints automatically. Add tests.

### Phase 3 — Frontend chatbot
Implement the chat UI, draft review, confirmation, fallback to the existing form, and responsive states.

### Phase 4 — Complaint integration
Connect explicit confirmation to the existing complaint creation workflow. Verify duplicate prevention and permissions.

### Phase 5 — Verification and documentation
Run relevant backend/frontend tests and builds. Report changed files, environment variables, migration steps, API examples, test results, known limitations, and deployment steps.

## 13. Final report format

Provide:
1. What was inspected.
2. Current complaint workflow discovered in the codebase.
3. Architecture and API contract chosen.
4. Files created/modified.
5. Database migration required or not required.
6. Environment variables required (names only; never reveal values).
7. Tests actually executed and PASS/FAIL/NOT RUN.
8. Remaining risks and next phase.
9. Exact deployment instructions for Render and Vercel, if applicable.
