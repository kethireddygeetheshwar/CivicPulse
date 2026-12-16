# CivicPulse — Indigo Edition

A complete Java 21 / Spring Boot / MongoDB backend and a redesigned React website, packaged together.

**Start here: [RUN-IN-STS.md](RUN-IN-STS.md)** — prerequisites, STS import, MongoDB setup, React startup, first ward, report workflow, Compass database inspection, and troubleshooting.

Website: http://localhost:5173 · Backend: http://localhost:8080/api/health · MongoDB: mongodb://localhost:27017/civicpulse

The indigo, lavender, and warm peach palette replaces the previous green theme across the navigation, buttons, forms, status badges, illustration, cards, map markers, and footer. The design includes an original interactive neighborhood illustration, three color scenes, oversized editorial typography, section reveals, responsive issue cards, ward map, live ward metrics, FAQs, and accessible reduced-motion support. Visual direction was inspired by the public [Scrolltide KOMA preview](https://www.scrolltide.co/templates/koma); no premium template source or assets are included. The SVG artwork and interface are implemented locally and do not require external image or font downloads. OpenStreetMap tiles require internet access.

Choose an actor through X-User-Id / X-User-Role headers. A Ward administrator creates the first ward, then citizens report and verify issues, fixers submit repairs, and the assigned administrator reviews them. Bounties are recorded pledges, not payments.

See [backend/README.md](backend/README.md) for API contracts, business rules, metrics, and source inventory. Deployment templates are in deploy/. The ZIP intentionally excludes node_modules, generated builds, local database files and uploads. Install dependencies and run using the start guide.

