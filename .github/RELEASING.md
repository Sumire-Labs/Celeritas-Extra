# Publishing releases

Releases use the workflows of the MDK Collection `1.12.2/forge` template.

1. Add a `## [<tag>]` section to `CHANGELOG.md`, for example `## [0.12.0-beta] - 2026-12-20`.
   Its contents become the release notes on GitHub, CurseForge and Modrinth. Without a
   matching section, git-cliff writes the notes from the commits since the previous tag and
   adds that section to `CHANGELOG.md` on the default branch.
2. Push a version tag such as `0.12.0-beta` from `main`. **Release** builds the tag, runs the
   jar checks in `verifyModJar`, and creates the GitHub Release with the jars from
   `build/libs`. Only alpha versions are marked as pre-releases.
3. When **Release** succeeds, **Publish** uploads the Release's runtime jar to CurseForge
   (`1451214`) and Modrinth (`LXQekDcE`). Alpha versions use the alpha channel, beta and rc
   versions the beta channel, and other versions the release channel.

**Publish** only runs from the workflow file on the default branch. To upload an existing
Release again, for example after a failed upload, run **Publish** from the Actions tab and
enter its tag. It uploads the jar attached to that Release rather than a new build.

Set these repository Actions secrets:

| Secret | Value |
| --- | --- |
| `CURSEFORGE_TOKEN` | Upload token for an account with access to Celeritas Extra |
| `MODRINTH_TOKEN` | Personal access token with `CREATE_VERSION` and `VERSION_WRITE`, for an account with access to Celeritas Extra |

Maven publishing stays off (`publish_to_maven = false`).

Validate without uploading:

```text
./gradlew build
```

Check the version a tag produces with `./gradlew -q printVersion`.
