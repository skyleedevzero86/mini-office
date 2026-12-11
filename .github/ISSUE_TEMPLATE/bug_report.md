---
name: Bug report
about: Report something that does not work as expected
title: '[Bug] '
labels: 'bug'
assignees: ''
---

## Summary

Describe the problem in one or two sentences.

## Affected area

- [ ] content-meta backend, migration, catalog, TMDB
- [ ] Backoffice service: auth, governance, operation, mcp, agent, gateway
- [ ] Frontend: content-meta screens
- [ ] Frontend: backoffice screens under /bo
- [ ] Database, Flyway migration, stored procedure
- [ ] CI or deployment

## Steps to reproduce

1.
2.
3.

## Expected behavior

What should have happened?

## Actual behavior

What happened instead? Include the HTTP status and error code if there is one.

## Environment

| Item | Value |
| :--- | :--- |
| Branch or commit |  |
| OS |  |
| JDK |  |
| Node and pnpm |  |
| Browser |  |
| Run mode | local, Docker Compose, EKS |
| Read source | LEGACY or NEW |

## Logs and screenshots

Paste the relevant log lines or attach screenshots.

## Checklist

- [ ] I searched existing issues and did not find the same problem.
- [ ] I removed secrets from logs and screenshots, such as `ADMIN_TOKEN`, `TMDB_API_KEY`, database passwords, and JWT tokens.
