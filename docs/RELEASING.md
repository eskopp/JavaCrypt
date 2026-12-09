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

4. **copr:** `.github/workflows/copr.yml` makes the source package `javacrypt-<version>-1.src.rpm` from the published `JavaCrypt-jdk17.jar` (`packaging/rpm/build.sh`). It checks the checksum of the jar against the one that GitHub states for the asset, installs, runs and removes the package on Fedora 44 and 45 (`scripts/tests/rpm-install.sh`), builds it in the Copr project `eskopp/javacrypt` for Fedora 44 and 45 on x86_64 and aarch64 and checks that every build succeeded (`scripts/copr-submit.sh`). Nothing waits for this job, so a failure leaves the release as it is.

Runs for the same tag wait for each other (`concurrency`), they do not run in parallel.

## Nix

The flake (`flake.nix`) needs no step for a release: it reads the version from `pom.xml`, and every tag can be used with `nix run github:eskopp/JavaCrypt/<tag>`. The CI builds it on Linux and macOS. `flake.lock` pins nixpkgs and is updated by hand with `nix flake update` in a pull request.

The workflow `.github/workflows/nix-install.yml` starts on the tag, installs it through the public flake URL on Linux and macOS and checks the version:

```bash
nix profile install "github:eskopp/JavaCrypt?ref=refs/tags/v<version>"
javacrypt --version
```

`scripts/nix-install-check.sh` makes sure that the release and not `main` is tested: the flake reference must resolve to exactly the commit of the tag (and on a tag push to the commit that started the run), and `javacrypt --version` must print `JavaCrypt <version>` of the tag. A tag that was made before the flake existed has no `flake.nix` and fails. The workflow starts on the tag and not on a published release, because a release made by the release workflow does not start a workflow on the release event. It is independent of the other jobs. To repeat it, start **Nix install** from the Actions tab with the tag, or run `gh workflow run nix-install.yml -f tag=v<version>`. For pull requests to `main` it installs the commit of the pull request and runs it.

## Windows packages

Besides the jars, the workflow builds a portable Windows package for x64 and arm64 with `jpackage` (`scripts/package-windows.ps1`): a zip with a native console launcher `JavaCrypt.exe` and its own Java runtime, so no Java has to be installed. It tests the package with no Java on the path (`scripts/test-windows-package.ps1`: `--version`, key generation, encrypting, decrypting, and refusing a changed file) and attaches the zip files to the release with the same rule as the jars: a file that is already attached is never replaced. The arm64 package is built on a Windows ARM runner and may fail without stopping anything else.

## Secret

`HOMEBREW_TAP_DEPLOY_KEY` is the private part of a deploy key with write access to `eskopp/homebrew-tap` only. The job fails if it is missing or if the key may only read. To replace it, create a new key pair, add the public part as a deploy key with write access in the tap, and store the private part as the secret in this repository and in latticrypt. Never commit it.

`COPR_CONFIG` is the configuration of `copr-cli` with the API token of the Copr user `eskopp`. The token is valid for 180 days, the current one until 2027-06-07. To renew it, copy the configuration from https://copr.fedorainfracloud.org/api/ and store it as the secret in this repository and in latticrypt (`gh secret set COPR_CONFIG --repo eskopp/JavaCrypt < copr-config`). The Copr projects have to exist, the workflow does not create them. They need the chroots `fedora-44` and `fedora-45` for `x86_64` and `aarch64`.

## Repeating a failed update of the tap

Start the workflow **Homebrew tap** from the Actions tab with the tag, for example `v3.0.1`, or run the same command:

```bash
gh workflow run homebrew.yml -f tag=v3.0.1
```

It is safe to repeat. If the formula is already in the tap, nothing changes.

## Repeating a failed Copr build

Start the workflow **Copr** from the Actions tab with the tag, or run:

```bash
gh workflow run copr.yml -f tag=v3.1.1
```

It builds the package of the published jar again. Copr accepts the same version more than once. A pull request that changes the packaging runs the same steps for the latest release up to the tests and does not submit anything.

## Changing the formula template

`scripts/homebrew-formula.sh` makes the formula. If the template changes, the formulae already in the tap differ from what the script would make now, and the job refuses to replace them. Change the formula in the tap by a pull request there, and let the next release use the new template.
