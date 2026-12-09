# Releasing

A release is made by pushing a version tag, or by creating a release with a new tag on the GitHub page. The workflow `.github/workflows/release-assets.yml` does the rest.

## Steps

1. Open a pull request that sets the version in `pom.xml` and renames the `[Unreleased]` section of `CHANGELOG.md` to `[<version>] - <date>`. Merge it.
2. Tag the merge commit on `main` and push the tag:

   ```bash
   git checkout main && git pull
   git tag -s v<version> -m "v<version>"
   git push origin v<version>
   ```

## What the workflow does

1. **build:** builds the jar with JDK 17, 21 and 25.
2. **release:** creates the GitHub release if it does not exist yet and attaches the three jars. A jar that is already attached is **not replaced**, so the files users downloaded keep their checksum. A repeated run only adds what is missing.
3. **homebrew:** `.github/workflows/homebrew.yml` makes the formula from the published `JavaCrypt-jdk17.jar` and writes it to [eskopp/homebrew-tap](https://github.com/eskopp/homebrew-tap) with `scripts/update-formula.sh` of the tap. The tap keeps the newer version if a run for an older tag is repeated, and a prerelease does not replace a stable version. If the version is already in the tap with different content, the job fails.

Runs for the same tag wait for each other (`concurrency`), they do not run in parallel.

## Secret

`HOMEBREW_TAP_DEPLOY_KEY` is the private part of a deploy key with write access to `eskopp/homebrew-tap` only. The job fails if it is missing or if the key may only read. To replace it, create a new key pair, add the public part as a deploy key with write access in the tap, and store the private part as the secret in this repository and in latticrypt. Never commit it.

## Repeating a failed update of the tap

Start the workflow **Homebrew tap** from the Actions tab with the tag, for example `v3.0.1`, or run the same command:

```bash
gh workflow run homebrew.yml -f tag=v3.0.1
```

It is safe to repeat. If the formula is already in the tap, nothing changes.

## Changing the formula template

`scripts/homebrew-formula.sh` makes the formula. If the template changes, the formulae already in the tap differ from what the script would make now, and the job refuses to replace them. Change the formula in the tap by a pull request there, and let the next release use the new template.
