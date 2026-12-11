# Security Policy

## Supported versions

Security fixes are made on the `master` branch and the latest release only. Please check that the problem still exists on `master` before reporting it.

| Version | Supported |
| --- | --- |
| `master` and the latest release | Yes |
| Older releases and other branches | No |

## Reporting a vulnerability

Please report suspected vulnerabilities through [GitHub Private Vulnerability Reporting](https://github.com/skyleedevzero86/mini-office/security/advisories/new).

**Do not disclose vulnerability details in a public issue, discussion, pull request, or any other public channel before a fix is available.**

Please include as much of the following as you can:

- Affected branch or commit and run mode: local, Docker Compose, or EKS
- Vulnerability type and the affected service, endpoint, or screen
- Required role, permission, or token, such as `X-Admin-Token`, a backoffice JWT, or an operator token
- Steps to reproduce or a minimal proof of concept
- Security impact and possible attack scenarios
- Suggested fix, if you have one

Never include real secrets in a report. Replace values such as `ADMIN_TOKEN`, `TMDB_API_KEY`, database passwords, and JWT tokens with placeholders.

## Areas of particular interest

- Admin token checks on `/api/admin/**` and the public read paths
- Gateway permission checks and blocked paths
- Approval bypass for WRITE_HIGH MCP tools
- Audit log tampering
- Writes to legacy tables or fingerprint columns from outside the stored procedures

## Disclosure process

Maintainers review each report privately and may ask for more information. If the report is confirmed, we will fix it and agree on public disclosure with the reporter. Please allow reasonable time for investigation and a fix before any public disclosure.

Thank you for helping keep this project and its users safe.
