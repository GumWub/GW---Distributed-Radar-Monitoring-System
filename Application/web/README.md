# Radar Monitor Web UI

Responsive React + Vite web front end, kept separate from the Android application under
`Application/frontend/`.

## Run locally

```powershell
npm.cmd install
npm.cmd test
npm.cmd run dev
```

Open the Vite URL printed in the terminal. The app uses mock data by default.

## Demo accounts

| Role | ID | Password |
| --- | --- | --- |
| Administrator | `admin` | `radar-admin` |
| Viewer | `viewer` | `radar-viewer` |

Both users can list and monitor all mock radars. Only the administrator receives the Admin settings
button and dialog. Settings updates are authorized in the API service; viewer updates fail with HTTP
403 semantics.

## Structure

```text
Application/web/
├── index.html
├── package.json
├── vite.config.js
└── src/
    ├── App.jsx
    ├── main.jsx
    ├── components/
    │   ├── AdminSettingsDialog.jsx
    │   ├── ScanResults.jsx
    │   └── Sidebar.jsx
    ├── pages/
    │   ├── LoginPage.jsx
    │   └── RadarPage.jsx
    ├── services/
    │   ├── api.js
    │   └── api.test.js
    └── styles.css
```

## API contract

All service operations are centralized in `src/services/api.js`. The current implementation is a
local mock so the UI can be exercised without changing the existing mobile/backend setup.

| Method | Route | Request / response |
| --- | --- | --- |
| `POST` | `/api/auth/login` | `{username, password}` → `{accessToken, tokenType, user: {id, username, role}}` |
| `GET` | `/api/radars` | Authenticated → all radars visible to the user |
| `GET` | `/api/radars/{id}/reading` | Authenticated → `{distanceCm, angleDegrees, detected, quality, scannedAt}` |
| `GET` | `/api/radars/{id}/settings` | Authenticated → `{coveragePercent, accuracySamples, scansPerSweep}` |
| `PUT` | `/api/radars/{id}/settings` | Admin only; body uses the settings shape above; viewer receives `403` |

The scan-rate values are powers of two from `1` through `2048`. Accuracy sample counts are validated
from `1` through `256` in the mock.

## Integration boundary

The current Spring Boot API has JWT login and per-owner radar access, but does not return an admin role.
Its settings are `robotCoverage`, `motorSweepDegrees`, and `sensitivityCm`; it also permits an owner to
update that radar's settings. Therefore this mock UI contract is **not yet compatible with the real
Spring API**, and mock checks are not a security boundary. Production use requires the server to provide
roles, list radars according to the agreed access policy, and reject settings mutations for non-admins.
The client also must not use a client-supplied role as authorization.
