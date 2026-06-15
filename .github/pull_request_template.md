## Summary
- [ ] Describe the user-facing or operational change.
- [ ] Note any deployment or rollback considerations.

## Verification
- [ ] Build / tests pass (`./gradlew test` once the app scaffold lands; pre-scaffold PRs may be docs-only).
- [ ] Policy check passed via the pinned `paulsha-conventions` policy engine (`python3 -m policy_check --repo .`).

## Policy checklist
- [ ] `CHANGELOG.md [Unreleased]` has a matching entry, or this PR has `skip-changelog` with a reason.
- [ ] `VERSION` matches the release intent.
- [ ] Required agent convention files are present and aligned.
