# How to Use the TaskFlow Postman Collection

This directory contains the `TaskFlow_API.postman_collection.json` file, which is a comprehensive test suite for the TaskFlow backend. It covers all endpoints, business logic constraints, and edge cases defined in the OpenAPI specification.

## 🚀 Setup & Import

1.  **Open Postman:** Use the desktop app or the web version.
2.  **Import:** Click the **Import** button and drag the `TaskFlow_API.postman_collection.json` file into Postman.
3.  **Variable Configuration:**
    *   Click on the collection name ("TaskFlow API") in the sidebar.
    *   Navigate to the **Variables** tab.
    *   The `baseUrl` is set to `http://localhost:8080/api/v1` by default. Update this if your server is running on a different port or host.

## 🛠️ Collection Variables (Automatic)

The collection uses internal variables to manage state and authorization. **You do not need to set these manually.**
*   `ownerToken`, `assigneeToken`, `outsiderToken`: Automatically updated during login/registration.
*   `ownerId`, `assigneeId`, `outsiderId`: Captured from registration responses.
*   `projectId`, `taskId`, etc.: Captured from creation responses to allow seamless testing of subsequent GET/PATCH/DELETE requests.

## 🧪 Recommended Execution Order

The requests are numbered and organized into folders to build application state progressively. For the best experience, run them in this order:

1.  **1. Auth:** Registration and Login.
    *   Run the "Register" requests first to create the three test users.
    *   Login requests will capture the JWT tokens for the Owner, Assignee, and Outsider.
2.  **2. Projects:** Creation and lifecycle management.
    *   Creates projects that the subsequent task tests will use.
3.  **3. Tasks — Setup:** Populates projects with tasks.
4.  **4. Tasks — Listing & Filtering:** Verifies visibility and need-to-know access controls.
5.  **5. Tasks — Updates (Permission Matrix):** Verifies the granular field-level permissions (e.g., Assignees only updating status).
6.  **6. Tasks — Delete:** Verifies ownership and creator-based deletion rules.
7.  **7. Stats (Bonus):** Verifies the aggregation logic and access.
8.  **8. Seed Data Smoke Test:** Verifies that the hardcoded credentials from `problem.md` work out of the box.

## 👥 Test Users Created

*   **Project Owner:** `owner@taskflow.dev` / `owner1234`
*   **Task Assignee:** `assignee@taskflow.dev` / `assign1234`
*   **Outsider:** `outsider@taskflow.dev` / `outsider1234` (Used for verifying 403 Forbidden responses)

## 🔍 Key Scenarios Covered

*   **Auth:** JWT generation, 401 Unauthorized for missing/bad tokens, 409 Conflict for duplicate emails.
*   **Need-to-Know Access:** Only Project Owners, Task Creators, or Task Assignees can view project/task details.
*   **Field-Level Permissions:** Assignees are blocked from changing titles, descriptions, priorities, or due dates.
*   **Validation:** 400 Bad Request for invalid enums, past due dates, or missing required fields.
*   **Cascading Deletes:** Deleting a project removes all associated tasks.
