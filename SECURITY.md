# Security Policy

## Supported versions

Security fixes should target the latest maintained version of PresenceForge. The project is preparing for its intended v1.0 release; do not assume that an official production release is available until it appears on the GitHub Releases page.

## Reporting a vulnerability

Please report suspected security vulnerabilities privately to the repository maintainer through the maintainer's GitHub profile:

https://github.com/Phaindcrd

If GitHub private vulnerability reporting is enabled for this repository, you may use that feature. Otherwise, contact the maintainer privately before disclosing technical details publicly.

When reporting an issue, include:
- A concise description of the vulnerability and its potential impact.
- The affected version, device, and Android version, where relevant.
- Minimal reproduction steps and sanitized logs, if available.

Do not include real passwords, Discord user tokens, access tokens, signing keys, or private user data. Do not publish exploit details before coordinating with the maintainer.

## Scope and response

Reports involving PresenceForge code, its build workflow, dependency handling, or distribution process are relevant. Issues exclusively affecting third-party services should be reported to their respective maintainers as well.

The maintainer will review reports on a best-effort basis. No response or remediation deadline is guaranteed. Please allow time for investigation and coordinated disclosure.

## Protecting project secrets

- Never commit the Discord Social SDK AAR to the public repository.
- Keep CI access tokens and other credentials in appropriately scoped GitHub Actions secrets.
- Never commit release keystores, signing passwords, private keys, or credential files.
- Review diffs and build artifacts before publishing them.
