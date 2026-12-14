# Contributing to StayOn

Use [GitHub Issues](https://github.com/oliverbenduhn/StayOn/issues/new/choose) for support, bugs, device compatibility and translations. English and German are welcome. Please discuss feature ideas before starting work. For a security concern follow [private reporting](SECURITY.md).

1. Read the [project rules](AGENTS.md) and [behavior and acceptance criteria](docs/specification.md). Preserve Android 13 support, offline operation and explicit activation.
2. Reproduce the problem with a focused test, then make the smallest change that fixes it. For translations include the original and suggested wording, context, plural forms and a screenshot with large text.
3. Run the [test suite](docs/testing.md) and `scripts/check-translations.py`. Include device models, Android versions, observed results and untested cases. Remove identifiers, notifications and personal content from screenshots and logs.
4. Open a pull request linking the issue. All required checks must pass. The project owner decides whether to merge.

Contribute original code, documentation and translations under [Apache 2.0](LICENSE). Record [third-party notices](THIRD_PARTY.md) and respect the separate [artwork terms](GRAPHICS.md).

## Maintenance

GitHub is the support channel. There is no guaranteed response time. Aim for two to three hours per month. Review weekly dependency findings, batch routine updates and run full regression monthly. Prioritize security reports promptly. Check compatibility when new Android versions become stable and release as needed.
