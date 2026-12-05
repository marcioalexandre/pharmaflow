# Frontend design

## Product priority

The patient tracking page is the primary frontend experience. It is designed to answer, at a glance, the patient's ticket number, current workflow stage, and whether the medication is ready for collection. Staff pages use the same visual system, with denser layouts for operational tasks.

## Visual system

- Dark theme: page `#121212`, cards `#212121`, borders `#3D3D3D`.
- Primary text `#F5F5F5`; secondary text `#A3A3A3`.
- Green `#22C55E` indicates completed steps and successful collection states.
- Orange `#F97316` indicates an in-progress state.
- Neutral grey identifies future or pending steps.
- System font stack prefers Inter when available, with local platform fallbacks. No remote font request is made from the patient tracking page.
- Cards use restrained borders and 12–16px rounded corners. Motion is brief and disabled for users who request reduced motion.

## Patient tracking

`/track/{token}` obtains its patient-safe ticket and status from `GET /api/tracking/{token}`. It listens to `GET /api/tracking/{token}/events` using Server-Sent Events, rejects snapshots older than the most recently displayed version, and polls the authoritative endpoint every 15 seconds to recover from missed notifications. Connection, loading, and error states are shown explicitly. A reconnect is never presented as live.

The timeline maps backend states to four user-facing milestones:

| Backend state | Patient presentation |
| --- | --- |
| `RECEIVED` | Prescription received is in progress |
| `PENDING_APPROVAL` | Prescription received is complete; pharmacist approval is in progress |
| `APPROVED`, `PACKAGING` | Approval is complete; medication preparation is in progress |
| `READY_FOR_PICKUP` | First three milestones are complete; collection is ready |
| `CALLED` | All milestones are complete; proceed to the counter |
| `DELIVERED` | All milestones are complete; collection is confirmed |
| `REJECTED`, `OUT_OF_STOCK` | Show a clear instruction to speak with a pharmacist; do not imply normal progress |

Progress is represented by completed workflow stages, not time estimates or speculative percentages. “Medication reserved” is shown only once the prescription has reached a state that confirms successful stock reservation. Ticket values come from the backend and are formatted for legibility; no synthetic patient or order data is displayed.

The UI deliberately shows no patient identity, medication names, clinical details, or internal identifiers. The tracking token is obtained from the private URL and is not sent to analytics or a remote font service. The HTML document uses a `no-referrer` policy.

## Accessibility and responsive behavior

- Mobile-first card layout adapts to narrow screens and desktop widths.
- Semantic headings, ordered timeline, form labels on staff screens, keyboard focus rings, and live status announcements are retained.
- Status is conveyed with text and icons as well as color.
- `prefers-reduced-motion` disables pulsing and transitions.
- Empty, loading, and failure states remain understandable without color cues.

## Staff and waiting-room views

Staff registration and task queues share the dark card surfaces, muted secondary text, accessible focus indicators, and consistent controls. The public waiting-room view continues to display called ticket numbers only, as required by the API privacy contract.

## Implementation boundaries

`PatientTrackingPage` owns the patient tracking presentation and its SSE/reconciliation lifecycle. It consumes the existing HTTP API and does not change backend contracts, status transitions, or business rules. The visual design is implemented with the project's existing React, TypeScript, and Tailwind CSS setup plus a small set of CSS tokens and semantic component classes; no icon or state-management dependency was added.

The `/track` entry page accepts a private tracking token or link. On local interview hosts (`localhost` and `127.0.0.1`) it also shows a five-second-refreshed overview of tickets with open approval, packaging, or delivery tasks. This demo overview displays only ticket number and status; it is hidden on non-local hosts. Individual patient tracking still requires the private token. The staff task APIs are currently unauthenticated for the challenge and must not be treated as production-secure.

The live SSE fan-out is an in-process MVP mechanism. The page reconciles with the authoritative API on connection and periodically, so a dropped notification cannot keep the displayed state stale indefinitely while the API is reachable.
