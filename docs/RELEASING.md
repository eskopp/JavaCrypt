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

1. **build:** builds the jar with JDK 17, 21, 25 and 27.
2. **release:** creates the GitHub release if it does not exist yet and attaches the four jars and `SHA256SUMS`. The checksums are made from the jars as they are published. A file that is already attached is **not replaced**, so the files users downloaded keep their checksum. A repeated run only adds what is missing.

Runs for the same tag wait for each other (`concurrency`), they do not run in parallel.

## Nix

The flake (`flake.nix`) needs no step for a release: it reads the version from `pom.xml`, and every tag can be used with `nix run github:eskopp/JavaCrypt/<tag>`. The CI builds it on Linux and macOS. `flake.lock` pins nixpkgs and is updated by hand with `nix flake update` in a pull request.

The workflow `.github/workflows/nix-install.yml` starts on the tag, installs it through the public flake URL on Linux and macOS and checks the version:

```bash
nix profile install "github:eskopp/JavaCrypt?ref=refs/tags/v<version>"
javacrypt --version
```

`scripts/nix-install-check.sh` makes sure that the release and not `main` is tested: the flake reference must resolve to exactly the commit of the tag (and on a tag push to the commit that started the run), and `javacrypt --version` must print `JavaCrypt <version>` of the tag. A tag that was made before the flake existed has no `flake.nix` and fails. The workflow starts on the tag and not on a published release, because a release made by the release workflow does not start a workflow on the release event. It is independent of the other jobs. To repeat it, start **Nix install** from the Actions tab with the tag, or run `gh workflow run nix-install.yml -f tag=v<version>`. For pull requests to `main` it installs the commit of the pull request and runs it.
