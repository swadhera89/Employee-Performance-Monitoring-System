# NATIONAL INDUSTRIES — Web Admin Panel

Standalone browser-based Admin Console for **NI Performance Tracker**, connected directly to the shared Cloud Firestore database (`ai-studio-android-niperfor-22c3111b-4d45-4940-bbca-4c291adc8d9c`) in Firebase project `gen-lang-client-0117011860`.

## Features

- **Google Sign-In & Role Enforcement**: Restricted to verified `SUPER_ADMIN` (`it.helpdesk@nationalindustries.in`, `hrm-u3@nationalindustries.in`) and `DEPARTMENT_ADMIN` accounts under `firestore.rules`.
- **Departments Management**: Create, edit, activate/deactivate, and delete departments.
- **Employees Master Record**: Create, edit, assign roles (`SUPER_ADMIN`, `DEPARTMENT_ADMIN`, `EMPLOYEE`), update account status, download a CSV template, bulk import employees from CSV with live validation preview, and automatically sync linked `users/{uid}` profiles.
- **Tasks & Deadlines**: Assign tasks, edit start dates and deadline dates, monitor overdue items, and update statuses/progress.
- **Target Dates & Targets**: Manage Sales Targets, Production Targets, a unified **Target Dates Schedule** timeline, and employee Change Requests.
- **Company Live vs DEMO DATA**: Switch between live production data and the isolated demo dataset.

## Setup & Running Locally

1. Open [Firebase Console](https://console.firebase.google.com/) for project `gen-lang-client-0117011860`.
2. Under **Project Settings → Your Apps**, register a **Web App** (if not already registered) and copy its `apiKey` and `appId`.
3. Under **Authentication → Settings → Authorized domains**, ensure your hosting domain (or `localhost`) is listed.
4. Serve the `web-admin/` folder over HTTP (for example: `npx serve web-admin` or `python3 -m http.server 8080 --directory web-admin`) or deploy it to **Firebase Hosting**.
5. Click **Configure Firebase Web App Connection** on the login screen, paste your Web `apiKey` and `appId`, and sign in with Google.
