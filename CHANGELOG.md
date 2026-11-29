# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [1.0.0] - 2026-11-29

### Added
- Cross-repo team view — group repos into teams, see pass/fail/running status at a glance.
- Release groups — tag workflow runs into named groups (sprints, milestones), drag to reorder.
- Run history — last 100 runs per workflow, filterable by branch.
- Stage view — inspect individual jobs and their durations.
- Admin panel — manage teams, repos, users, and release groups through the UI.
- GitHub API proxy — all GitHub API calls go through the backend; PAT never reaches the browser.
- JWT authentication with login rate limiting (10 failures / 5 min → 15 min lockout).
- Docker Compose for single-command local startup.
- One-click deployment via Render blueprint (`render.yaml`) + Vercel (`vercel.json`).
- GitHub Actions CI — backend build + test, frontend lint + build.
- Dependabot for automated dependency updates.
- `CODE_OF_CONDUCT.md` based on the Contributor Covenant v2.1.
- Pull request template (`.github/pull_request_template.md`).
- Issue templates for bug reports and feature requests.
- `CONTRIBUTING.md`, `SECURITY.md`, user manual, and API reference.

[Unreleased]: https://github.com/Sameer0322/Lynceus/compare/v1.0.0...HEAD
[1.0.0]: https://github.com/Sameer0322/Lynceus/releases/tag/v1.0.0
